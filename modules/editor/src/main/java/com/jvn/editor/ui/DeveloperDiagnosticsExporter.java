package com.jvn.editor.ui;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

/**
 * Exports developer-mode logs and runtime diagnostics into a user-selected folder.
 */
public final class DeveloperDiagnosticsExporter {
  /** Time in the names of the folder and archive. */
  private static final DateTimeFormatter BUNDLE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  /** Larger files, such as big memory dumps, are left out. */
  private static final long MAX_SINGLE_FILE_BYTES = 128L * 1024L * 1024L;

  private DeveloperDiagnosticsExporter() {}

  /**
   * Lets the user choose a folder, writes the logs there in the background and shows the result. Can be called
   * from any thread.
   *
   * @param owner window to which the dialogs belong, or {@code null}
   * @param appName name of the program, for the report
   * @param contextRootsSupplier gives the folders of the workspace and project to search. It is called on the
   *     background thread and may be {@code null}.
   */
  public static void chooseAndExport(Window owner,
                                     String appName,
                                     Supplier<List<Path>> contextRootsSupplier) {
    if (!Platform.isFxApplicationThread()) {
      Platform.runLater(() -> chooseAndExport(owner, appName, contextRootsSupplier));
      return;
    }

    DirectoryChooser chooser = new DirectoryChooser();
    chooser.setTitle("Save JVN Developer Diagnostics");
    Path initial = desktopDirectory();
    if (Files.isDirectory(initial)) chooser.setInitialDirectory(initial.toFile());
    File destination = chooser.showDialog(owner);
    if (destination == null) return;

    Task<ExportResult> task = new Task<>() {
      @Override
      protected ExportResult call() throws Exception {
        return export(destination.toPath(), appName, safeRoots(contextRootsSupplier));
      }
    };
    task.setOnSucceeded(e -> {
      ExportResult result = task.getValue();
      EditorDialogs.showTextBlock(
          owner,
          "Developer Diagnostics Saved",
          "Saved JVN developer diagnostics.",
          result.summary(),
          "Close");
      EditorPathExplorer.show(owner, result.zipFile().toFile());
    });
    task.setOnFailed(e -> EditorDialogs.error(
        owner,
        "Developer Diagnostics",
        "Could not save the developer diagnostics bundle.",
        task.getException()));
    Thread thread = new Thread(task, "jvn-developer-diagnostics-export");
    thread.setDaemon(true);
    thread.start();
  }

  /**
   * Writes the logs and a description of the running program to a new folder and packs that folder as a ZIP
   * file beside it. The folder stays. Files that can't be read are listed as skipped and don't stop the export.
   *
   * @param destinationRoot folder chosen by the user, created if necessary
   * @param appName name of the program; a blank one becomes {@code JVN}
   * @param contextRoots folders of the workspace and project to search; may be {@code null}
   * @return the places and numbers of files
   * @throws IOException if the folder or archive can't be written
   */
  static ExportResult export(Path destinationRoot, String appName, List<Path> contextRoots) throws IOException {
    Path destination = destinationRoot.toAbsolutePath().normalize();
    Files.createDirectories(destination);

    String stamp = BUNDLE_TIME.format(LocalDateTime.now());
    Path bundleDir = destination.resolve("jvn-diagnostics-" + stamp);
    Files.createDirectories(bundleDir);

    List<SourceDir> sources = candidateSources(contextRoots);
    List<CandidateFile> files = discoverFiles(sources);
    List<String> manifest = new ArrayList<>();
    manifest.add("JVN Developer Diagnostics Bundle");
    manifest.add("Created: " + LocalDateTime.now());
    manifest.add("App: " + safeAppName(appName));
    manifest.add("");
    manifest.add("Context roots:");
    if (contextRoots == null || contextRoots.isEmpty()) {
      manifest.add("- (none)");
    } else {
      for (Path root : contextRoots) manifest.add("- " + root.toAbsolutePath().normalize());
    }
    manifest.add("");
    manifest.add("Sources:");
    for (SourceDir source : sources) {
      manifest.add("- " + source.label() + ": " + source.dir());
    }
    manifest.add("");
    manifest.add("Copied files:");

    int copied = 0;
    int skipped = 0;
    Set<Path> copiedPaths = new LinkedHashSet<>();
    Path logsRoot = bundleDir.resolve("logs");
    for (CandidateFile file : files) {
      Path source = file.path().toAbsolutePath().normalize();
      if (!copiedPaths.add(source)) continue;
      long size;
      try {
        size = Files.size(source);
      } catch (IOException ex) {
        skipped++;
        manifest.add("- SKIP unreadable: " + source + " (" + ex.getMessage() + ")");
        continue;
      }
      if (size > MAX_SINGLE_FILE_BYTES) {
        skipped++;
        manifest.add("- SKIP too large: " + source + " (" + ByteSizes.precise(size) + ")");
        continue;
      }
      Path target = logsRoot.resolve(file.sourceLabel()).resolve(file.relativePath()).normalize();
      if (!target.startsWith(logsRoot)) {
        skipped++;
        manifest.add("- SKIP unsafe relative path: " + source);
        continue;
      }
      try {
        Files.createDirectories(target.getParent());
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        copied++;
        manifest.add("- " + source + " -> logs/" + file.sourceLabel() + "/" + normalizeZipPath(file.relativePath()));
      } catch (IOException ex) {
        skipped++;
        manifest.add("- SKIP copy failed: " + source + " (" + ex.getMessage() + ")");
      }
    }

    Files.writeString(bundleDir.resolve("runtime-info.txt"), runtimeInfo(appName, contextRoots), StandardCharsets.UTF_8);
    Files.writeString(bundleDir.resolve("diagnostics-manifest.txt"), String.join(System.lineSeparator(), manifest), StandardCharsets.UTF_8);

    Path zip = destination.resolve(bundleDir.getFileName().toString() + ".zip");
    zipDirectory(bundleDir, zip);
    return new ExportResult(bundleDir, zip, copied, skipped, files.size());
  }

  /** Returns the folders from a supplier, or none if there is no supplier or it fails. */
  private static List<Path> safeRoots(Supplier<List<Path>> supplier) {
    if (supplier == null) return List.of();
    try {
      List<Path> roots = supplier.get();
      return roots == null ? List.of() : roots;
    } catch (Exception ignored) {
      return List.of();
    }
  }

  /**
   * Returns the folders that may contain logs: those of the user, of Engine Hub and of Gradle, and those in the
   * current folder and the given ones.
   */
  private static List<SourceDir> candidateSources(List<Path> contextRoots) {
    Map<Path, SourceDir> sources = new LinkedHashMap<>();
    addSource(sources, "user-jvn-logs", defaultUserLogDirectory(), 5);
    addSource(sources, "engine-hub-launcher-logs", engineHubLauncherLogDirectory(), 3);
    addSource(sources, "gradle-daemon-logs", userGradleDaemonDirectory(), 5);
    addContextSources(sources, Path.of(System.getProperty("user.dir", ".")), "process");
    if (contextRoots != null) {
      int index = 1;
      for (Path root : contextRoots) {
        addContextSources(sources, root, "context-" + index);
        index++;
      }
    }
    return new ArrayList<>(sources.values());
  }

  /**
   * Adds the usual log folders within a workspace or project.
   *
   * @param sources folders found so far, to which these are added
   * @param root the workspace or project; may be {@code null}
   * @param labelPrefix start of the names under which the files are stored
   */
  private static void addContextSources(Map<Path, SourceDir> sources, Path root, String labelPrefix) {
    if (root == null) return;
    Path normalized = root.toAbsolutePath().normalize();
    addSource(sources, labelPrefix + "-jvn", normalized.resolve(".jvn"), 3);
    addSource(sources, labelPrefix + "-jvn-logs", normalized.resolve(".jvn").resolve("logs"), 5);
    addSource(sources, labelPrefix + "-logs", normalized.resolve("logs"), 5);
    addSource(sources, labelPrefix + "-build-tmp", normalized.resolve("build").resolve("tmp"), 5);
    addSource(sources, labelPrefix + "-gradle-daemon", normalized.resolve(".jvn-gradle-user-home").resolve("daemon"), 5);
  }

  /**
   * Adds a folder if it exists and isn't in the list.
   *
   * @param label name of the folder in the export
   * @param depth how many levels of folders are searched
   */
  private static void addSource(Map<Path, SourceDir> sources, String label, Path dir, int depth) {
    if (dir == null) return;
    Path normalized = dir.toAbsolutePath().normalize();
    if (!Files.isDirectory(normalized) || sources.containsKey(normalized)) return;
    sources.put(normalized, new SourceDir(safePathName(label), normalized, Math.max(1, depth)));
  }

  /** Finds the logs in the folders, sorted by path. Folders that can't be read are ignored. */
  private static List<CandidateFile> discoverFiles(List<SourceDir> sources) {
    List<CandidateFile> files = new ArrayList<>();
    for (SourceDir source : sources) {
      try (var stream = Files.find(source.dir(), source.depth(),
          (path, attrs) -> attrs.isRegularFile() && isDiagnosticFile(path),
          FileVisitOption.FOLLOW_LINKS)) {
        stream.forEach(path -> files.add(new CandidateFile(
            path.toAbsolutePath().normalize(),
            source.label(),
            safeRelative(source.dir(), path))));
      } catch (Exception ignored) {
        // Best-effort diagnostics: inaccessible log folders should not block export.
      }
    }
    files.sort(Comparator.comparing(file -> file.path().toString()));
    return files;
  }

  /** Returns whether a file may help to find a problem, by the end of its name or words such as {@code crash}. */
  private static boolean isDiagnosticFile(Path path) {
    if (path == null || path.getFileName() == null) return false;
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".log")
        || name.endsWith(".out")
        || name.endsWith(".err")
        || name.endsWith(".txt")
        || name.endsWith(".json")
        || name.endsWith(".md")
        || name.endsWith(".hprof")
        || name.contains("crash")
        || name.contains("audit")
        || name.contains("diagnostic");
  }

  /** Returns the path of a file within a folder in a form that is valid as a path everywhere. */
  private static Path safeRelative(Path root, Path path) {
    try {
      Path relative = root.toAbsolutePath().normalize().relativize(path.toAbsolutePath().normalize());
      return Path.of(safePathName(relative.toString()));
    } catch (Exception ignored) {
      return Path.of(safePathName(path.getFileName() == null ? "log" : path.getFileName().toString()));
    }
  }

  /** Packs the files of a folder as a ZIP file with paths relative to it. */
  private static void zipDirectory(Path dir, Path zip) throws IOException {
    try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
      try (var stream = Files.walk(dir)) {
        for (Path path : stream.filter(Files::isRegularFile).toList()) {
          String entryName = normalizeZipPath(dir.relativize(path));
          ZipEntry entry = new ZipEntry(entryName);
          out.putNextEntry(entry);
          Files.copy(path, out);
          out.closeEntry();
        }
      }
    }
  }

  /** Returns the versions, memory use and settings of the running program as text. */
  private static String runtimeInfo(String appName, List<Path> contextRoots) {
    Runtime runtime = Runtime.getRuntime();
    MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
    MemoryUsage heap = memoryBean.getHeapMemoryUsage();
    MemoryUsage nonHeap = memoryBean.getNonHeapMemoryUsage();
    List<String> lines = new ArrayList<>();
    lines.add("App: " + safeAppName(appName));
    lines.add("Created: " + LocalDateTime.now());
    lines.add("Java: " + System.getProperty("java.version", "unknown"));
    lines.add("Java vendor: " + System.getProperty("java.vendor", "unknown"));
    lines.add("Java home: " + System.getProperty("java.home", "unknown"));
    lines.add("OS: " + System.getProperty("os.name", "unknown") + " "
        + System.getProperty("os.version", "") + " " + System.getProperty("os.arch", ""));
    lines.add("User dir: " + System.getProperty("user.dir", ""));
    lines.add("User home: " + System.getProperty("user.home", ""));
    lines.add("Developer mode editor: " + System.getProperty("jvn.editor.developerMode", "false"));
    lines.add("Developer mode launcher: " + System.getProperty("jvn.launcher.developerMode", "false"));
    lines.add("Heap used/committed/max: " + ByteSizes.megabytes(heap.getUsed()) + " / " + ByteSizes.megabytes(heap.getCommitted()) + " / " + ByteSizes.megabytes(heap.getMax()));
    lines.add("Non-heap used/committed/max: " + ByteSizes.megabytes(nonHeap.getUsed()) + " / " + ByteSizes.megabytes(nonHeap.getCommitted()) + " / " + ByteSizes.megabytes(nonHeap.getMax()));
    lines.add("Runtime free/total/max: " + ByteSizes.megabytes(runtime.freeMemory()) + " / " + ByteSizes.megabytes(runtime.totalMemory()) + " / " + ByteSizes.megabytes(runtime.maxMemory()));
    lines.add("Processors: " + runtime.availableProcessors());
    lines.add("Input args: " + ManagementFactory.getRuntimeMXBean().getInputArguments());
    lines.add("");
    lines.add("Context roots:");
    if (contextRoots == null || contextRoots.isEmpty()) {
      lines.add("- (none)");
    } else {
      for (Path root : contextRoots) lines.add("- " + root.toAbsolutePath().normalize());
    }
    return String.join(System.lineSeparator(), lines) + System.lineSeparator();
  }

  /** Returns the folder in which the editor writes logs and crash reports. It doesn't have to exist. */
  static Path defaultUserLogDirectory() {
    String home = System.getProperty("user.home", "").trim();
    if (home.isEmpty()) return Path.of(".jvn", "logs");
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("mac")) return Path.of(home, "Library", "Logs", "JVN");
    return Path.of(home, ".jvn", "logs");
  }

  /** Returns the folder in which Engine Hub writes its logs on this system. */
  private static Path engineHubLauncherLogDirectory() {
    String home = System.getProperty("user.home", "").trim();
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("win")) {
      String localAppData = System.getenv("LOCALAPPDATA");
      if (localAppData != null && !localAppData.isBlank()) {
        return Path.of(localAppData, "JVN Engine Hub", "Logs");
      }
      return Path.of(home, "AppData", "Local", "JVN Engine Hub", "Logs");
    }
    if (os.contains("mac")) return Path.of(home, "Library", "Logs", "JVN Engine Hub");
    return Path.of(home, ".local", "state", "jvn-engine-hub");
  }

  /**
   * Returns the folder with the logs of Gradle, taking the environment variable {@code GRADLE_USER_HOME} into
   * account.
   */
  private static Path userGradleDaemonDirectory() {
    String gradleUserHome = System.getenv("GRADLE_USER_HOME");
    if (gradleUserHome != null && !gradleUserHome.isBlank()) {
      return Path.of(gradleUserHome, "daemon");
    }
    return Path.of(System.getProperty("user.home", "."), ".gradle", "daemon");
  }

  /** Returns the desktop, or the home folder if there is none. */
  private static Path desktopDirectory() {
    Path desktop = Path.of(System.getProperty("user.home", "."), "Desktop");
    return Files.isDirectory(desktop) ? desktop : Path.of(System.getProperty("user.home", "."));
  }

  /** Returns the name of the program, or {@code JVN} for a blank one. */
  private static String safeAppName(String appName) {
    return appName == null || appName.isBlank() ? "JVN" : appName.trim();
  }

  /** Replaces all characters in a path other than letters, digits, dots, hyphens, underscores and slashes. */
  private static String safePathName(String name) {
    String value = name == null || name.isBlank() ? "log" : name.trim();
    return value.replace('\\', '/')
        .replaceAll("^/+", "")
        .replaceAll("[^A-Za-z0-9._/-]+", "_");
  }

  private static String normalizeZipPath(Path path) {
    return path.toString().replace('\\', '/');
  }

  /**
   * The result of an export.
   *
   * @param bundleDir the new folder
   * @param zipFile the archive of that folder
   * @param copiedFiles number of logs in it
   * @param skippedFiles number of logs that were too large or couldn't be read
   * @param discoveredFiles number of logs that were found. A file that was found by two ways counts twice.
   */
  public record ExportResult(Path bundleDir, Path zipFile, int copiedFiles, int skippedFiles, int discoveredFiles) {
    /** Returns the result as text for the user. */
    String summary() {
      return "Folder: " + bundleDir.toAbsolutePath() + System.lineSeparator()
          + "Zip: " + zipFile.toAbsolutePath() + System.lineSeparator()
          + "Discovered files: " + discoveredFiles + System.lineSeparator()
          + "Copied files: " + copiedFiles + System.lineSeparator()
          + "Skipped files: " + skippedFiles + System.lineSeparator()
          + System.lineSeparator()
          + "Send the .zip file when reporting freezes, memory growth, launch failures, or long-session slowdowns.";
    }
  }

  /**
   * A folder to search.
   *
   * @param label name of the folder in the export
   * @param dir the folder
   * @param depth how many levels are searched
   */
  private record SourceDir(String label, Path dir, int depth) {}
  /**
   * A log that was found.
   *
   * @param path the file
   * @param sourceLabel name of the searched folder in the export
   * @param relativePath path within that folder
   */
  private record CandidateFile(Path path, String sourceLabel, Path relativePath) {}
}
