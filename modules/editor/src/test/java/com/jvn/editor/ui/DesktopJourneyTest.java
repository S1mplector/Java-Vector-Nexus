package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class DesktopJourneyTest {
  @TempDir Path temporary;

  @Test void editPreviewSaveAndReopen() throws Exception {
    String configured = System.getenv("JVN_JOURNEY_GAME");
    Path game = configured == null ? temporary : Path.of(configured);
    Path script = game.resolve("scripts/story/prologue.vns");
    if (configured == null) {
      Files.createDirectories(script.getParent());
      Files.writeString(script, "@scenario prologue\n@character narrator \"Narrator\"\n"
          + "narrator: Native packaging smoke test.\n[end]\n");
    }
    String before = Files.readString(script);
    String after = before.replace("Native packaging smoke test.", "İstanbul, 02:17. The last ferry is waiting.");
    assertNotEquals(before, after);
    FxToolkit.runFx(() -> {
      var messages = new ArrayList<String>();
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        tab.setProjectRoot(game.toFile());
        tab.setOnStatus(messages::add);
        ((VnsCodeEditor) tab.getEditorNode()).setText(after);
        assertTrue(tab.isDirty());
        tab.hotReloadFromPreview();
        assertTrue(messages.contains("Hot reloaded VNS preview"), messages::toString);
        assertFalse(tab.isDirty());
      } finally {
        tab.dispose();
      }
      FileEditorTab reopened = new FileEditorTab(script.toFile());
      try {
        assertEquals(after, reopened.getCurrentTextSnapshot());
        assertFalse(reopened.isDirty());
      } finally {
        reopened.dispose();
      }
      return null;
    });
    assertEquals(after, Files.readString(script));
  }
}
