package com.jvn.editor.ui;

import com.jvn.core.io.AtomicFiles;
import com.jvn.core.io.PropertiesFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Saves project files and settings without risking the previous contents. */
public final class EditorFiles {
  private EditorFiles() {}

  /**
   * Replaces a text file in one step, so an interrupted save keeps the previous contents. A
   * symbolic link stays a link, and the file it points to is replaced.
   */
  public static void write(Path file, String text) throws IOException {
    AtomicFiles.write(resolveLink(file), text.getBytes(StandardCharsets.UTF_8));
  }

  /** Replaces a properties file in the same way as {@link #write}. */
  public static void storeProperties(Path file, Properties properties, String comment) throws IOException {
    PropertiesFiles.store(resolveLink(file), properties, comment);
  }

  /** Returns the file that a symbolic link points to, or the same file if it is none. */
  private static Path resolveLink(Path file) throws IOException {
    return Files.isSymbolicLink(file) ? file.toRealPath() : file;
  }
}
