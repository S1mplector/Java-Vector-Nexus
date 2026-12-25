package com.jvn.editor.ui;

import com.jvn.core.io.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saves files the user edits. */
public final class EditorFiles {
  private EditorFiles() {}

  /**
   * Replaces a text file in one step, so an interrupted save keeps the previous contents. A
   * symbolic link stays a link, and the file it points to is replaced.
   */
  public static void write(Path file, String text) throws IOException {
    Path target = Files.isSymbolicLink(file) ? file.toRealPath() : file;
    AtomicFiles.write(target, text.getBytes(StandardCharsets.UTF_8));
  }
}
