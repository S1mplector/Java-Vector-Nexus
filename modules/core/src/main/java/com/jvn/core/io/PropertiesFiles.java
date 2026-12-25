package com.jvn.core.io;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Reads and writes {@code .properties} files without losing their contents when something fails. */
public final class PropertiesFiles {
  private static final Logger log = LoggerFactory.getLogger(PropertiesFiles.class);

  private PropertiesFiles() {}

  /**
   * Reads a whole file. Malformed text, such as an incomplete unicode escape in a Windows path, is
   * reported as an {@link IOException} so callers cannot mistake part of a file for all of it.
   */
  public static Properties load(Path file) throws IOException {
    Properties properties = new Properties();
    try (InputStream in = Files.newInputStream(file)) {
      properties.load(in);
    } catch (IllegalArgumentException e) {
      throw new IOException("Malformed properties file " + file + ": " + e.getMessage(), e);
    }
    return properties;
  }

  /** Writes a file in one step, so a failed write leaves the previous contents in place. */
  public static void store(Path file, Properties properties, String comment) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    properties.store(out, comment);
    AtomicFiles.write(file, out.toByteArray());
  }

  /**
   * Copies a file that could not be read to {@code <file>.corrupt}, so it can be repaired after the
   * original is overwritten. An identical copy is not made twice.
   *
   * @return whether a copy exists, so it is safe to overwrite the original
   */
  public static boolean keepUnreadableCopy(Path file) {
    try {
      Path copy = file.resolveSibling(file.getFileName() + ".corrupt");
      for (int i = 2; Files.exists(copy); i++) {
        if (Files.isRegularFile(copy) && Files.mismatch(file, copy) == -1) return true;
        copy = file.resolveSibling(file.getFileName() + ".corrupt-" + i);
      }
      Files.copy(file, copy);
      log.warn("Kept a copy of unreadable file {} as {}", file, copy.getFileName());
      return true;
    } catch (IOException e) {
      log.warn("Could not keep a copy of unreadable file {}: {}", file, e.toString());
      return false;
    }
  }
}
