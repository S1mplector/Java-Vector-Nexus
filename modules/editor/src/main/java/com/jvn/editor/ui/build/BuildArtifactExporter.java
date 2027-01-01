package com.jvn.editor.ui.build;

import com.jvn.editor.ui.build.BuildArtifactService.ArtifactSummary;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;

/** Exports just one selected JVN package and its SHA-256 file, independently of the full output archive. */
public final class BuildArtifactExporter {
  private BuildArtifactExporter() {}

  /** Run on a worker thread. The destination must be a new or empty folder outside the build output. */
  public static Path export(Path output, ArtifactSummary selected, Path destination) throws IOException {
    Path root = output.toRealPath();
    // Only accept a current inventory entry, never a relative path or an arbitrary file from the output.
    if (!BuildArtifactService.summarizeArtifacts(root.toFile()).contains(selected)) {
      throw new IOException("The package changed. Refresh Artifacts and select it again.");
    }
    String name = selected.name();
    Path source = root.resolve(name);
    Path checksum = root.resolve(name + ".sha256");
    if (selected.bytes() <= 0 || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)
        || !Files.isRegularFile(checksum, LinkOption.NOFOLLOW_LINKS)) {
      throw new IOException("Rebuild " + name + " to create a complete package and checksum without symbolic links.");
    }
    byte[] sidecar = readChecksum(checksum);
    String line = new String(sidecar, StandardCharsets.UTF_8);
    if (line.endsWith("\n")) line = line.substring(0, line.length() - 1);
    if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
    if (line.length() < 66 || !line.substring(64).equals("  " + name)
        || !line.substring(0, 64).matches("[a-fA-F0-9]{64}") || name.contains("\n") || name.contains("\r")) {
      throw new IOException("Invalid checksum for " + name + ". Rebuild this package and try again.");
    }

    Path folder = destination.toAbsolutePath().normalize();
    if (Files.isSymbolicLink(folder) || folder.toFile().getCanonicalFile().toPath().startsWith(root)) {
      throw new IOException("Choose an empty folder outside the build output.");
    }
    Files.createDirectories(folder);
    folder = folder.toRealPath();
    requireEmpty(folder, null);
    Path pending = Files.createTempFile(folder, ".jvn-export-", ".part");
    Path target = folder.resolve(name);
    Path exportedChecksum = folder.resolve(checksum.getFileName());
    try {
      try (var in = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS);
           var out = Files.newOutputStream(pending)) {
        in.transferTo(out);
      }
      if (!sha256(pending).equalsIgnoreCase(line.substring(0, 64))) {
        throw new IOException("SHA-256 mismatch for " + name + ". Rebuild the package before sharing it.");
      }
      if (Files.size(pending) != selected.bytes()
          || !BuildArtifactService.summarizeArtifacts(root.toFile()).contains(selected)
          || !Arrays.equals(sidecar, readChecksum(checksum))) {
        throw new IOException("The build changed during export. Refresh Artifacts and try again.");
      }
      requireEmpty(folder, pending);
      // Publish the verified package last. Never request replacement of a file that appeared meanwhile.
      var checksumOut = Files.newOutputStream(exportedChecksum, StandardOpenOption.CREATE_NEW);
      try {
        try (checksumOut) {
          checksumOut.write(sidecar);
        }
        return Files.move(pending, target);
      } catch (IOException failed) {
        Files.deleteIfExists(exportedChecksum);
        throw failed;
      }
    } finally {
      Files.deleteIfExists(pending);
    }
  }

  private static void requireEmpty(Path folder, Path pending) throws IOException {
    try (var entries = Files.list(folder)) {
      if (entries.anyMatch(entry -> !entry.equals(pending))) {
        throw new IOException("Choose a new or empty folder. Existing files will be left in place.");
      }
    }
  }

  private static byte[] readChecksum(Path file) throws IOException {
    try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
      byte[] data = in.readNBytes(4097);
      if (data.length > 4096) throw new IOException("Unexpected checksum size. Rebuild this package.");
      return data;
    }
  }

  private static String sha256(Path file) throws IOException {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (var in = new DigestInputStream(Files.newInputStream(file), digest)) {
        in.transferTo(OutputStream.nullOutputStream());
      }
      return HexFormat.of().formatHex(digest.digest());
    } catch (NoSuchAlgorithmException unavailable) {
      throw new IOException("This Java runtime cannot verify SHA-256 checksums.", unavailable);
    }
  }
}
