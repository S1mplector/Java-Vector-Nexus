package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class FileEditorTabUnreadableFileFxTest {
  @TempDir Path folder;

  @Test
  void savingDoesNotReplaceAFileThatCouldNotBeRead() throws Exception {
    // Text in another encoding is not valid UTF-8, so the editor cannot read it.
    byte[] story = "@label start\nAda: Café\n".getBytes(StandardCharsets.ISO_8859_1);
    Path script = Files.write(folder.resolve("intro.vns"), story);
    List<String> messages = new ArrayList<>();
    FxToolkit.runFx(() -> {
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        assertTrue(tab.getLoadProblem().contains("intro.vns"));
        tab.setOnStatus(messages::add);
        tab.getVnsEditor().setText("@label start\n");
        tab.saveTo(script.toFile());
        assertTrue(tab.isDirty());

        tab.saveTo(folder.resolve("copy.vns").toFile());
      } finally {
        tab.dispose();
      }
      return null;
    });
    assertArrayEquals(story, Files.readAllBytes(script));
    assertEquals("@label start\n", Files.readString(folder.resolve("copy.vns")));
    assertTrue(messages.get(0).startsWith("Save failed"), messages.toString());
  }

  @Test
  void savingWorksOnceTheFileCanBeRead() throws Exception {
    Path script = Files.write(folder.resolve("intro.vns"), new byte[] {(byte) 0xE9});
    FxToolkit.runFx(() -> {
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        Files.writeString(script, "@label start\n");
        tab.reloadFromDisk();
        tab.getVnsEditor().setText("@label begin\n");
        tab.saveTo(script.toFile());
      } finally {
        tab.dispose();
      }
      return null;
    });
    assertEquals("@label begin\n", Files.readString(script));
  }

  @Test
  void failedReloadCannotOverwriteNewDiskContentsWithStaleText() throws Exception {
    Path script = Files.writeString(folder.resolve("intro.vns"), "@label start\nAda: Hello\n");
    byte[] updated = "Ada: Café".getBytes(StandardCharsets.ISO_8859_1);
    FxToolkit.runFx(() -> {
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        Files.write(script, updated);
        tab.reloadFromDisk();
        tab.saveTo(script.toFile());
      } finally {
        tab.dispose();
      }
      return null;
    });
    assertArrayEquals(updated, Files.readAllBytes(script));
  }

  @Test
  void alternatePathCannotOverwriteAnUnreadableFile() throws Exception {
    byte[] original = {(byte) 0xe9};
    Path script = Files.write(folder.resolve("intro.vns"), original);
    FxToolkit.runFx(() -> {
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        tab.saveTo(folder.resolve(".").resolve("intro.vns").toFile());
      } finally {
        tab.dispose();
      }
      return null;
    });
    assertArrayEquals(original, Files.readAllBytes(script));
  }
}
