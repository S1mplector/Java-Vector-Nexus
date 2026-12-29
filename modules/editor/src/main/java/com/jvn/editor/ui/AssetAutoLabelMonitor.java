package com.jvn.editor.ui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Watches the assets of the open project and reports when something has changed. It compares the sizes and
 * times of the files every 4 seconds, which also works in network folders, where the system doesn't report
 * changes.
 *
 * <p>All work is done on one background thread. It never changes the project;
 * {@link AssetAutoLabelService#preview} does the scan. The owner must call {@link #close} when the window
 * closes.
 */
public final class AssetAutoLabelMonitor implements AutoCloseable {
  private final AssetAutoLabelService service = new AssetAutoLabelService();
  private final Consumer<AssetAutoLabelService.ScanResult> onScan;
  private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(task -> {
    Thread thread = new Thread(task, "jvn-new-asset-monitor");
    thread.setDaemon(true);
    return thread;
  });
  /** Folder of the open project, or {@code null}. Set by the user interface and read by the background thread. */
  private volatile Path root;
  /** Increased with each change of project, so that a scan that is still running for the old one is dropped. */
  private final java.util.concurrent.atomic.AtomicLong generation = new java.util.concurrent.atomic.AtomicLong();
  private long lastGeneration = -1;
  private Path lastRoot;
  /**
   * Files at the time of the last reported scan. This field and the two before it are only used by the
   * background thread.
   */
  private Map<Path, Stamp> lastStamp;

  /**
   * Starts the background thread. Nothing is scanned until a project is set.
   *
   * @param onScan receives each result on the background thread, so it must switch to the JavaFX thread itself
   *     before it changes controls
   */
  public AssetAutoLabelMonitor(Consumer<AssetAutoLabelService.ScanResult> onScan) {
    this.onScan = Objects.requireNonNull(onScan);
    executor.scheduleWithFixedDelay(this::poll, 0, 4, TimeUnit.SECONDS);
  }

  /**
   * Sets the project to watch and scans it soon, even if none of its files change.
   *
   * @param project folder of the project, or {@code null} to pause
   */
  public void setProjectRoot(File project) {
    Path next = project == null ? null : project.toPath().toAbsolutePath().normalize();
    if (Objects.equals(root, next)) return;
    root = next;
    generation.incrementAndGet();
    executor.execute(this::poll);
  }

  /**
   * Scans the project if its files have changed since the last scan, and reports the result unless the project
   * was changed in the meantime. After a failure, such as a file that is still being copied, the next round
   * tries again.
   */
  private void poll() {
    long revision = generation.get();
    Path project = root;
    if (project == null || !Files.isDirectory(project)) return;
    try {
      Map<Path, Stamp> stamp = fingerprint(project);
      if (revision == lastGeneration && project.equals(lastRoot) && stamp.equals(lastStamp)) return;
      AssetAutoLabelService.ScanResult result = service.preview(project);
      if (revision != generation.get() || !project.equals(root)) return;
      lastGeneration = revision;
      lastRoot = project;
      lastStamp = stamp;
      onScan.accept(result);
    } catch (IOException | RuntimeException ignored) {
      // A partially copied/locked file is retried on the next poll; no UI thread I/O or modal errors.
    }
  }

  /**
   * Returns size and time of every file that can affect a scan: assets, scripts, configuration files, the
   * project's manifest and the saved labels. Folders are searched 16 levels deep.
   *
   * @param project folder of the project
   * @throws IOException if a folder or file can't be read, for example because it was just deleted
   */
  static Map<Path, Stamp> fingerprint(Path project) throws IOException {
    Map<Path, Stamp> result = new LinkedHashMap<>();
    var folders = new java.util.ArrayList<>(AssetPathHeuristics.ASSET_ROOTS);
    folders.addAll(java.util.List.of("scripts", "game/scripts", "config", "game/config"));
    for (String directory : folders) {
      Path base = project.resolve(directory);
      if (!Files.isDirectory(base)) continue;
      try (var paths = Files.walk(base, 16)) {
        for (Path file : paths.filter(Files::isRegularFile).toList()) {
          if (AssetAutoLabelService.isSupportedAsset(file) || file.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".vns") || AssetUsageIndex.isConfiguration(file)) {
            addStamp(result, file);
          }
        }
      }
    }
    addStamp(result, project.resolve("jvn.project"));
    addStamp(result, project.resolve(AssetAutoLabelService.REGISTRY_PATH));
    return Map.copyOf(result);
  }

  /** Adds size and time of a file, if it exists. */
  private static void addStamp(Map<Path, Stamp> result, Path file) throws IOException {
    if (!Files.isRegularFile(file)) return;
    BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
    result.put(file, new Stamp(attributes.size(), attributes.lastModifiedTime()));
  }

  /**
   * What is compared to notice that a file has changed.
   *
   * @param size size in bytes
   * @param modified time of the last change
   */
  record Stamp(long size, java.nio.file.attribute.FileTime modified) {}

  /** Stops the background thread. The monitor can't be used again. */
  @Override public void close() {
    root = null;
    executor.shutdownNow();
  }
}
