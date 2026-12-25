package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorFilesTest {
  @TempDir Path root;

  @Test
  void replacesTheFileAndLeavesNoTemporaryFiles() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "a much longer old text");
    EditorFiles.write(file, "caf\u00e9");
    assertEquals("caf\u00e9", Files.readString(file));
    try (var files = Files.list(root)) {
      assertEquals(1, files.count());
    }
  }

  @Test
  void keepsASymbolicLinkAndReplacesItsTarget() throws Exception {
    Path target = Files.writeString(root.resolve("target.vns"), "old");
    Path link = root.resolve("link.vns");
    boolean linked = true;
    try {
      Files.createSymbolicLink(link, target);
    } catch (IOException | UnsupportedOperationException e) {
      linked = false; // Windows needs extra rights to create links.
    }
    assumeTrue(linked);
    EditorFiles.write(link, "new");
    assertTrue(Files.isSymbolicLink(link));
    assertEquals("new", Files.readString(target));
  }

  @Test
  void tilemapRowsKeepEmptyTilesBlank() {
    assertEquals("1,,3\n,0,\n", TilemapEditorView.toCsv(new int[][] {{1, -1, 3}, {-1, 0, -1}}));
  }
}
