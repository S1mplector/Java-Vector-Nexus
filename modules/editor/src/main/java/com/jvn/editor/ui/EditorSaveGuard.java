package com.jvn.editor.ui;

import com.jvn.core.io.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.BiPredicate;

/** Compares the actual UTF-8 file, including line endings, with the last version read by this tab. */
final class EditorSaveGuard {
  private EditorSaveGuard() {}

  /**
   * A null original means the destination is new to this tab, including Save As.
   * The confirmation receives the path and whether it would replace an existing file.
   */
  static boolean write(Path target, String original, String text, BiPredicate<Path, Boolean> confirm)
      throws IOException {
    return write(target, original, text, confirm, EditorDrafts.directory());
  }

  static boolean write(Path target, String original, String text, BiPredicate<Path, Boolean> confirm,
                       Path drafts) throws IOException {
    Path path = target.toAbsolutePath().normalize();
    boolean exists = !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
    // Resolve a link before comparing or writing. Never replace a dangling link with a new file.
    Path destination = exists ? path.toRealPath() : path;
    String current = exists ? Files.readString(destination) : null;
    if (text.equals(current)) return true;
    if (!Objects.equals(original, current)) {
      if (confirm == null || !confirm.test(path, exists)) return false;
      if (exists) {
        // Never replace an external edit unless the author can recover the exact text.
        new EditorDrafts(drafts, path).preserve(current);
        if (!path.toRealPath().equals(destination)) {
          throw new IOException("File changed again during confirmation. Review it and save again.");
        }
      }
    }
    if (exists) {
      AtomicFiles.write(destination, text.getBytes(StandardCharsets.UTF_8), current.getBytes(StandardCharsets.UTF_8));
    } else {
      // Create via a completed sibling. If another program recreates the file, do not replace it.
      Files.createDirectories(destination.getParent());
      Path temporary = Files.createTempFile(destination.getParent(), ".jvn-save-", ".tmp");
      try {
        Files.writeString(temporary, text);
        Files.move(temporary, destination);
      } finally {
        Files.deleteIfExists(temporary);
      }
    }
    return true;
  }
}
