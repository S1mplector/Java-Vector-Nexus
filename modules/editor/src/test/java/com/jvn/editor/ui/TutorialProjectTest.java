package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class TutorialProjectTest {
  @Test void pinnedEvenWithoutProjectsOrMatches() throws Exception {
    FxToolkit.runFx(() -> {
      var explorer = new ProjectExplorerView();
      ((TextField) explorer.lookup(".project-explorer-filter")).setText("no-matches");
      for (var view : java.util.List.of(explorer, new WelcomeCenterView())) {
        new javafx.scene.Scene(view, 1000, 700);
        view.applyCss();
        var button = (Button) view.lookup("#pinned-tutorial");
        assertTrue(button.isVisible() && button.isManaged());
        assertNotNull(button.getGraphic());
        assertTrue(button.getText().contains(TutorialProject.VERSION));
        assertTrue(button.getText().contains("Published"));
      }
      return null;
    });
  }

  @Test void reopenPreservesEditsAndUnrelatedFolders(@TempDir Path parent) throws Exception {
    Path target = parent.resolve("Tutorial-" + TutorialProject.VERSION);
    FxToolkit.runFx(() -> TutorialProject.prepare(target));
    Properties manifest = new Properties();
    try (var stream = Files.newInputStream(target.resolve("jvn.project"))) { manifest.load(stream); }
    assertEquals(TutorialProject.VERSION, manifest.getProperty("version"));
    assertEquals(TutorialProject.PUBLISHED.toString(), manifest.getProperty("tutorial.published"));
    for (String ext : java.util.List.of("svg", "icns", "ico", "png")) {
      assertTrue(Files.size(target.resolve("packaging/icon." + ext)) > 0);
    }
    Path script = target.resolve(manifest.getProperty("entryVns"));
    assertTrue(Files.isRegularFile(script));
    Files.writeString(script, "edited");
    assertEquals(target, TutorialProject.prepare(target));
    assertEquals("edited", Files.readString(script));
    assertThrows(IOException.class, () -> TutorialProject.prepare(parent));
  }
}
