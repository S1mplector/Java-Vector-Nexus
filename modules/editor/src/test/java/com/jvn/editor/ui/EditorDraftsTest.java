package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorDraftsTest {
  @Test void independentDraftsNeverOverwriteSource(@TempDir Path root) throws Exception {
    Path source = Files.writeString(root.resolve("chapter.vns"), "original");
    EditorDrafts first = new EditorDrafts(root, source);
    EditorDrafts second = new EditorDrafts(root, source);
    assertNotEquals(first.path(), second.path());
    first.snapshot("İyi geceler");
    for (int i = 0; i < 200 && !Files.exists(first.path()); i++) Thread.sleep(10);
    assertEquals("İyi geceler", Files.readString(first.path()));
    first.snapshot(null);
    for (int i = 0; i < 200 && Files.exists(first.path()); i++) Thread.sleep(10);
    assertFalse(Files.exists(first.path()));
    assertEquals("original", Files.readString(source));
  }
}
