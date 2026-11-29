package com.jvn.editor.ui.build;

import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BuildArtifactService {

  public record ArtifactSummary(String name, long bytes, long lastModifiedMillis, boolean checksumAvailable) {
    public ArtifactSummary(String name, long bytes, long lastModifiedMillis) {
      this(name, bytes, lastModifiedMillis, false);
    }
  }

  public static List<ArtifactSummary> summarizeArtifacts(File outDir) {
    if (outDir == null || !outDir.isDirectory()) return List.of();
    File[] files = outDir.listFiles(file -> file.isFile()
        && !file.isHidden()
        && isGamePackage(file.getName()));
    if (files == null || files.length == 0) return List.of();
    List<ArtifactSummary> summaries = new ArrayList<>();
    for (File file : files) {
      summaries.add(new ArtifactSummary(
          file.getName(),
          file.length(),
          file.lastModified(),
          new File(file.getParentFile(), file.getName() + ".sha256").isFile()));
    }
    summaries.sort((a, b) -> Long.compare(b.lastModifiedMillis(), a.lastModifiedMillis()));
    return List.copyOf(summaries);
  }

  private static boolean isGamePackage(String name) {
    int dot = name.lastIndexOf('.');
    if (dot == -1) return false;
    return switch (name.substring(dot + 1).toLowerCase(Locale.ROOT)) {
      case "zip", "exe", "msi", "deb", "rpm", "dmg", "pkg" -> true;
      default -> false;
    };
  }

  public static String formatArtifactInventory(List<ArtifactSummary> artifacts) {
    if (artifacts == null || artifacts.isEmpty()) return "none yet";
    long totalBytes = 0;
    for (ArtifactSummary a : artifacts) totalBytes += a.bytes();
    StringBuilder out = new StringBuilder();
    out.append(artifacts.size()).append(artifacts.size() == 1 ? " artifact" : " artifacts")
        .append("  ").append(formatBytes(totalBytes)).append(" total\n");
    int shown = Math.min(artifacts.size(), 6);
    for (int i = 0; i < shown; i++) {
      ArtifactSummary artifact = artifacts.get(i);
      out.append(artifact.name())
          .append("  ")
          .append(formatBytes(artifact.bytes()))
          .append("  ")
          .append(formatTimestamp(artifact.lastModifiedMillis()));
      if (artifact.checksumAvailable()) {
        out.append("  sha256");
      }
      if (i < shown - 1 || artifacts.size() > shown) out.append('\n');
    }
    if (artifacts.size() > shown) {
      out.append("+").append(artifacts.size() - shown).append(" more");
    }
    return out.toString();
  }

  public static String formatBytes(long bytes) {
    if (bytes < 1024L) return bytes + " B";
    double value = bytes;
    String[] units = {"KB", "MB", "GB"};
    int unitIndex = -1;
    do {
      value /= 1024.0;
      unitIndex++;
    } while (value >= 1024.0 && unitIndex < units.length - 1);
    return String.format(Locale.ROOT, value >= 10.0 ? "%.0f %s" : "%.1f %s", value, units[unitIndex]);
  }

  private static String formatTimestamp(long millis) {
    if (millis <= 0L) return "unknown time";
    return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis));
  }

  public static void zipDirectory(File sourceDir, File zipFile) throws java.io.IOException {
    var root = sourceDir.toPath().toRealPath();
    if (zipFile.getCanonicalFile().toPath().startsWith(root)) {
      throw new java.io.IOException("Choose an archive destination outside the output folder.");
    }
    try (var paths = java.nio.file.Files.walk(root);
         var zip = new java.util.zip.ZipOutputStream(
             new java.io.BufferedOutputStream(new java.io.FileOutputStream(zipFile)))) {
      var files = paths.filter(path -> java.nio.file.Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)).iterator();
      while (files.hasNext()) {
        var file = files.next();
        var name = root.relativize(file).toString().replace(File.separatorChar, '/');
        zip.putNextEntry(new java.util.zip.ZipEntry(name));
        java.nio.file.Files.copy(file, zip);
        zip.closeEntry();
      }
    }
  }
}
