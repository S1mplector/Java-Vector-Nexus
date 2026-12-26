package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeveloperToolsSettingsTest {
  private static final String UNREADABLE = "editor.jvm.maxHeapMb=4096\nlogs=C:\\users\n";

  @TempDir Path folder;

  @Test
  void changingOneOptionKeepsTheOthers() throws Exception {
    Path file = Files.writeString(folder.resolve("devtools.properties"), "a=1\nb=2\n");
    DeveloperToolsSettings settings = new DeveloperToolsSettings(file);

    settings.set("a", "3");
    settings.set("b", null);

    assertEquals("3", settings.get("a", ""));
    assertEquals("none", settings.get("b", "none"));
  }

  @Test
  void anUnreadableFileGivesTheDefaults() throws Exception {
    Path file = Files.writeString(folder.resolve("devtools.properties"), UNREADABLE);

    assertEquals("true", new DeveloperToolsSettings(file).get("launcher.captureEditorOutput", "true"));
  }

  @Test
  void changingAnOptionKeepsACopyOfAnUnreadableFile() throws Exception {
    Path file = Files.writeString(folder.resolve("devtools.properties"), UNREADABLE);
    DeveloperToolsSettings settings = new DeveloperToolsSettings(file);

    settings.set("launcher.captureEditorOutput", "false");

    assertEquals("false", settings.get("launcher.captureEditorOutput", "true"));
    assertEquals(UNREADABLE, Files.readString(folder.resolve("devtools.properties.corrupt")));
  }

  @Test
  void anUnreadableFileIsNotOverwrittenIfItCannotBeCopied() throws Exception {
    // With the ending of the copy, this name is too long for the file system.
    Path file = Files.writeString(folder.resolve("d".repeat(250)), UNREADABLE);

    assertThrows(IOException.class, () -> new DeveloperToolsSettings(file).set("a", "1"));

    assertEquals(UNREADABLE, Files.readString(file));
  }

  @Test
  void aFailedSaveIsReported() throws Exception {
    Path notAFolder = Files.writeString(folder.resolve("file"), "");
    DeveloperToolsSettings settings = new DeveloperToolsSettings(notAFolder.resolve("devtools.properties"));

    assertThrows(IOException.class, () -> settings.set("a", "1"));
  }
}
