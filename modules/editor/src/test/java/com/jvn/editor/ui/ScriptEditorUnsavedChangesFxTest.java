package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class ScriptEditorUnsavedChangesFxTest {
  @TempDir Path root;

  @Test
  void cancelKeepsUnsavedTabsOpen() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "old");
    FxToolkit.runFx(() -> {
      Tab tab = tab(file, true);
      assertFalse(ScriptEditorLauncherView.confirmClose(List.of(tab), new Label(), name -> "cancel"));
      assertEquals("old", Files.readString(file));
      return null;
    });
  }

  @Test
  void discardClosesWithoutWriting() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "old");
    FxToolkit.runFx(() -> {
      assertTrue(ScriptEditorLauncherView.confirmClose(
          List.of(tab(file, true)), new Label(), name -> "discard"));
      assertEquals("old", Files.readString(file));
      return null;
    });
  }

  @Test
  void saveWritesBeforeClosingAndSavedTabsAreNotAskedAbout() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "old");
    FxToolkit.runFx(() -> {
      Tab tab = tab(file, true);
      assertTrue(ScriptEditorLauncherView.confirmClose(List.of(tab), new Label(), name -> "save"));
      assertEquals("new", Files.readString(file));
      assertTrue(ScriptEditorLauncherView.confirmClose(
          List.of(tab), new Label(), name -> fail("asked about a saved file")));
      return null;
    });
  }

  @Test
  void anotherEditorCanChangeOrDeleteTheFileWithoutLosingItsChangesOnClose() throws Exception {
    Path file = Files.writeString(root.resolve("a.vns"), "old");
    FxToolkit.runFx(() -> {
      Tab edited = tab(file, true);
      Files.writeString(file, "external");
      assertFalse(ScriptEditorLauncherView.confirmClose(List.of(edited), new Label(), name -> "save"));
      assertEquals("external", Files.readString(file));
      Tab clean = tab(file, false);
      Files.delete(file);
      assertFalse(ScriptEditorLauncherView.confirmClose(List.of(clean), new Label(), name -> "cancel"));
      assertFalse(Files.exists(file));
      return null;
    });
  }

  @Test
  void failedSaveKeepsTheTabOpen() throws Exception {
    FxToolkit.runFx(() -> {
      Tab tab = tab(unwritableFolder().resolve("a.vns"), true);
      assertFalse(ScriptEditorLauncherView.confirmClose(List.of(tab), new Label(), name -> "save"));
      return null;
    });
  }

  @Test
  void saveAllReportsFilesThatCouldNotBeSaved() throws Exception {
    Path good = Files.writeString(root.resolve("good.vns"), "old");
    FxToolkit.runFx(() -> {
      Label status = new Label();
      TabPane tabs = new TabPane(tab(unwritableFolder().resolve("bad.vns"), true), tab(good, true));
      ScriptEditorLauncherView.saveAllTabs(tabs, status);
      assertEquals("new", Files.readString(good));
      assertEquals("Could not save bad.vns. Saved 1 of 2 files.", status.getText());
      return null;
    });
  }

  @Test
  void popOutWindowClosesOnRequestWhenNothingIsUnsaved() throws Exception {
    Files.writeString(Files.createDirectories(root.resolve("scripts")).resolve("a.vns"), "@label start");
    FxToolkit.runFx(() -> {
      var view = new ScriptEditorLauncherView();
      view.setProjectRoot(root.toFile());
      new Scene(view, 320, 700);
      view.applyCss();
      view.layout();
      view.lookupAll(".button").stream()
          .filter(node -> node instanceof Button button && "Pop Out Window".equals(button.getText()))
          .map(Button.class::cast).findFirst().orElseThrow().fire();
      assertTrue(view.isEditorWindowOpen());
      assertTrue(view.requestCloseEditorWindow());
      assertFalse(view.isEditorWindowOpen());
      return null;
    });
  }

  /** A file where a folder is needed, so nothing can be saved below it. */
  private Path unwritableFolder() throws Exception {
    return Files.writeString(root.resolve("blocker"), "");
  }

  private static Tab tab(Path file, boolean dirty) {
    Tab tab = new Tab(file.getFileName().toString());
    tab.getProperties().put("file", file.toFile());
    tab.getProperties().put("diskContent", "old");
    tab.getProperties().put("baseName", file.getFileName().toString());
    tab.getProperties().put("dirty", dirty);
    tab.getProperties().put("editor", new ScriptEditorLauncherView.TextEditorSession() {
      @Override public Node node() { return new Label(); }
      @Override public String getText() { return "new"; }
      @Override public void setText(String text) {}
      @Override public void setFontSize(double fontSize) {}
      @Override public void setOnTextChanged(Consumer<String> listener) {}
    });
    return tab;
  }
}
