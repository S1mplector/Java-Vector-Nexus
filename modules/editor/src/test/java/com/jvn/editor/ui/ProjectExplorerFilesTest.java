package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectExplorerFilesTest {
  @Test
  void deletingFolderDoesNotFollowItsLinks(@TempDir Path temp) throws Exception {
    Path outside = Files.createDirectory(temp.resolve("outside"));
    Path target = Files.writeString(outside.resolve("important.txt"), "keep");
    Path folder = Files.createDirectory(temp.resolve("folder"));
    try {
      Files.createSymbolicLink(folder.resolve("link"), outside);
    } catch (UnsupportedOperationException | java.nio.file.FileSystemException unavailable) {
      org.junit.jupiter.api.Assumptions.abort("Directory links are unavailable");
    }
    ProjectExplorerView.deleteRecursive(folder);
    assertFalse(Files.exists(folder));
    assertEquals("keep", Files.readString(target));
  }
}
