package com.jvn.editor.ui.build;

import com.jvn.editor.ui.ByteSizes;
import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Finds the finished packages of a game and describes them. {@link com.jvn.editor.ui.GameBuildPublisherView}
 * shows them.
 */
public class BuildArtifactService {

  /**
   * A finished package.
   *
   * @param name file name
   * @param bytes size in bytes
   * @param lastModifiedMillis time of the last change in milliseconds since 1970
   * @param checksumAvailable whether there is a {@code .sha256} file beside it
   */
  public record ArtifactSummary(String name, long bytes, long lastModifiedMillis, boolean checksumAvailable) {
    /** Creates the description of a package without a checksum. */
    public ArtifactSummary(String name, long bytes, long lastModifiedMillis) {
      this(name, bytes, lastModifiedMillis, false);
    }
  }

  /**
   * Returns the packages in a folder, latest first. Subfolders, hidden files and files of other kinds are left
   * out.
   *
   * @param outDir the folder; {@code null} or a missing one gives an empty list
   */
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

  /** Returns whether a file is a package, by its ending. */
  private static boolean isGamePackage(String name) {
    int dot = name.lastIndexOf('.');
    if (dot == -1) return false;
    return switch (name.substring(dot + 1).toLowerCase(Locale.ROOT)) {
      case "zip", "exe", "msi", "deb", "rpm", "dmg", "pkg" -> true;
      default -> false;
    };
  }

  /** Returns a text with the number and total size of the packages and one line for each of the first six. */
  public static String formatArtifactInventory(List<ArtifactSummary> artifacts) {
    if (artifacts == null || artifacts.isEmpty()) return "none yet";
    long totalBytes = 0;
    for (ArtifactSummary a : artifacts) totalBytes += a.bytes();
    StringBuilder out = new StringBuilder();
    out.append(artifacts.size()).append(artifacts.size() == 1 ? " artifact" : " artifacts")
        .append("  ").append(ByteSizes.rounded(totalBytes)).append(" total\n");
    int shown = Math.min(artifacts.size(), 6);
    for (int i = 0; i < shown; i++) {
      ArtifactSummary artifact = artifacts.get(i);
      out.append(artifact.name())
          .append("  ")
          .append(ByteSizes.rounded(artifact.bytes()))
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

  /** Returns a time in the computer's time zone, or a general text for 0 and less. */
  private static String formatTimestamp(long millis) {
    if (millis <= 0L) return "unknown time";
    return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis));
  }

  /**
   * Packs all files of a folder as a ZIP file with paths relative to the folder. Symbolic links are left out.
   * If it fails, an incomplete file may remain.
   *
   * @param sourceDir the folder
   * @param zipFile file to write, which is replaced if it exists
   * @throws java.io.IOException if the file would be in the folder itself, or if reading or writing fails
   */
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
