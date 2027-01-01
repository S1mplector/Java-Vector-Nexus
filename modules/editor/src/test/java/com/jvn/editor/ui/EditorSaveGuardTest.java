package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorSaveGuardTest {
  @TempDir Path root;

  @Test void detectsSameSizeExternalEditEvenWhenTimestampMatches() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "one");
    var time = Files.getLastModifiedTime(file);
    Files.writeString(file, "two");
    Files.setLastModifiedTime(file, time);
    assertFalse(EditorSaveGuard.write(file, "one", "ours", null));
    assertEquals("two", Files.readString(file));
  }

  @Test void cancelledOverwriteLeavesBothVersionsAlone() throws Exception {
    var f = Files.writeString(root.resolve("chapter.vns"), "editor B");
    assertFalse(EditorSaveGuard.write(f, "original", "editor A", (p, exists) -> false));
    assertEquals("editor B", Files.readString(f));
  }

  @Test void confirmedOverwriteKeepsExactPreviousText() throws Exception {
    Path file = Files.writeString(root.resolve("story.vns"), "Été\r\n");
    Path drafts = root.resolve("drafts");
    assertTrue(EditorSaveGuard.write(file, "summer", "yaz", (path, exists) -> exists, drafts));
    assertEquals("yaz", Files.readString(file));
    try (var paths = Files.walk(drafts)) {
      var saved = paths.filter(Files::isRegularFile).toList();
      assertEquals(1, saved.size());
      assertEquals("Été\r\n", Files.readString(saved.getFirst()));
    }
  }

  @Test void replacementFailsClosedIfBackupCannotBeMade() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "theirs");
    Path blocked = Files.writeString(root.resolve("drafts"), "a file");
    assertThrows(IOException.class, () -> EditorSaveGuard.write(file, "base", "ours", (p, e) -> true, blocked));
    assertEquals("theirs", Files.readString(file));
  }

  @Test void staleConfirmationCannotReplaceANewerEdit() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "other edit");
    assertThrows(IOException.class, () -> EditorSaveGuard.write(file, "base", "ours", (path, exists) -> {
      try {
        Files.writeString(file, "even newer");
      } catch (IOException error) {
        throw new AssertionError(error);
      }
      return true;
    }, root.resolve("drafts")));
    assertEquals("even newer", Files.readString(file));
  }

  @Test void deletedFileNeedsConsentAndCannotClobberConcurrentRecreation() throws Exception {
    Path file = root.resolve("gone.vns");
    assertFalse(EditorSaveGuard.write(file, "base", "ours", null));
    assertFalse(Files.exists(file));
    assertTrue(EditorSaveGuard.write(file, "base", "ours", (path, exists) -> !exists));
    assertEquals("ours", Files.readString(file));
    Files.delete(file);
    assertThrows(IOException.class, () -> EditorSaveGuard.write(file, "base", "ours", (path, exists) -> {
      try {
        Files.writeString(path, "recreated");
      } catch (IOException error) {
        throw new AssertionError(error);
      }
      return true;
    }));
    assertEquals("recreated", Files.readString(file));
  }

  @Test void saveAsCanCreateANewFileButCannotBlindlyReplaceOne() throws Exception {
    Path copy = root.resolve("copy.vns");
    assertTrue(EditorSaveGuard.write(copy, null, "draft", null));
    assertFalse(EditorSaveGuard.write(copy, null, "other", null));
    assertTrue(EditorSaveGuard.write(copy, "draft", "saved", null));
    assertTrue(EditorSaveGuard.write(copy, "draft", "saved", null));
    assertEquals("saved", Files.readString(copy));
  }

  @Test void invalidUtf8NeverGetsReplacedByTheEditor() throws Exception {
    Path file = Files.write(root.resolve("a.vns"), new byte[] {(byte) 0xff});
    assertThrows(IOException.class, () -> EditorSaveGuard.write(file, "base", "ours", (path, exists) -> true));
    assertEquals(255, Files.readAllBytes(file)[0] & 255);
  }
}
