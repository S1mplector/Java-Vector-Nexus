package com.jvn.fx;

import com.jvn.core.diagnostics.RunTelemetry;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Writes a report of the images that a running story keeps in memory, and of the project images that it
 * doesn't.
 *
 * <p>{@link FxLauncher} asks for it during a telemetry session. The report helps to find images that are held
 * although nothing shows them, and images that are loaded only when they are needed. It reads folder listings
 * but never the images themselves.
 */
final class VnCacheInventory {
  /** File extensions that count as images. */
  private static final Set<String> FORMATS = Set.of("png", "jpg", "jpeg", "gif", "bmp", "webp");
  private VnCacheInventory() {}

  /**
   * Writes the report into the folder of a telemetry session, replacing an earlier one.
   *
   * <p>Only the caches named {@code Sprite / UI} and {@code Background} use paths of project files as keys. The
   * other caches are listed too, but a project image that is only in one of them still counts as not loaded.
   *
   * @param session folder to write to
   * @param project root folder of the project, or {@code null} to list only the caches
   * @param resident keys held by each cache, by cache name
   * @throws IOException if the report can't be written or a project folder can't be read
   */
  static void write(Path session, Path project, Map<String, List<String>> resident) throws IOException {
    var report = new StringBuilder();
    var sources = new HashSet<Path>();
    var assets = new com.jvn.core.assets.FilesystemAssetManager(project);
    for (var cache : resident.entrySet()) {
      report.append(cache.getKey()).append(" (").append(cache.getValue().size()).append(" resident)\n");
      for (String key : cache.getValue()) {
        report.append("  ").append(key).append('\n');
        if (project != null && (cache.getKey().equals("Sprite / UI") || cache.getKey().equals("Background"))) {
          var url = assets.url(com.jvn.core.assets.AssetType.IMAGE, key);
          if (url != null) {
            try { sources.add(Path.of(url.toURI()).toAbsolutePath().normalize()); }
            catch (java.net.URISyntaxException ex) { throw new IOException("Invalid asset URL", ex); }
          }
        }
      }
      report.append('\n');
    }
    report.append("Project images outside the VN source caches\n");
    if (project != null) {
      for (String dir : List.of("assets", "images", "game/assets", "game/images")) {
        Path root = project.resolve(dir);
        if (!Files.isDirectory(root)) continue;
        try (var paths = Files.walk(root)) {
          paths.filter(Files::isRegularFile).filter(p -> !sources.contains(p.toAbsolutePath().normalize()))
              .filter(p -> {
                String name = p.getFileName().toString();
                return FORMATS.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
              }).sorted().forEach(p -> report.append("  ").append(project.relativize(p)).append('\n'));
        }
      }
    }
    Files.writeString(session.resolve(RunTelemetry.INVENTORY_REPORT), report);
  }
}
