package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import java.util.function.Supplier;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** The find bar and its shortcuts in the code editors, and the status bar below them. */
@ExtendWith(FxToolkitExtension.class)
@SuppressWarnings("NullAway")
class CodeEditorSearchFxTest {
  /** Ctrl+F opens the bar with the selected word, and Escape closes it. */
  @Test
  void shortcutsOpenAndCloseTheFindBar() throws Exception {
    for (Supplier<BorderPane> factory : List.<Supplier<BorderPane>>of(JavaCodeEditor::new, VnsCodeEditor::new)) {
      FxToolkit.runFx(() -> {
        BorderPane editor = factory.get();
        new Scene(editor, 500, 300);
        CodeArea area = (CodeArea) editor.lookup(".code-area");
        area.replaceText("hello world");
        area.selectRange(6, 11);

        press(editor, KeyCode.F, true);
        EditorSearchBar bar = (EditorSearchBar) editor.getTop();
        assertTrue(bar.isVisible() && bar.isManaged());
        assertEquals("world", ((TextField) bar.lookup(".editor-search-field")).getText());

        press(editor, KeyCode.ESCAPE, false);
        assertNull(editor.getTop());
        return null;
      });
    }
  }

  /** Only the VNS editor opens the replace row with Ctrl+H. The row is hidden again the next time. */
  @Test
  void replaceShortcutBelongsToTheStoryEditor() throws Exception {
    FxToolkit.runFx(() -> {
      JavaCodeEditor java = new JavaCodeEditor();
      new Scene(java, 500, 300);
      press(java, KeyCode.H, true);
      assertNull(java.getTop());

      VnsCodeEditor story = new VnsCodeEditor();
      new Scene(story, 500, 300);
      press(story, KeyCode.H, true);
      EditorSearchBar bar = (EditorSearchBar) story.getTop();
      assertTrue(bar.getChildren().get(1).isVisible());
      story.hideSearchBar();
      story.showSearchBar();
      assertFalse(bar.getChildren().get(1).isVisible());
      return null;
    });
  }

  /** The caret position is shown at the right end of the status bar. */
  @Test
  void statusBarFollowsTheCaret() throws Exception {
    for (Supplier<BorderPane> factory :
        List.<Supplier<BorderPane>>of(JavaCodeEditor::new, JesCodeEditor::new, TimelineCodeEditor::new)) {
      FxToolkit.runFx(() -> {
        BorderPane editor = factory.get();
        new Scene(editor, 500, 300);
        CodeArea area = (CodeArea) editor.lookup(".code-area");
        area.replaceText("one\ntwo");
        area.moveTo(1, 2);
        var bar = (javafx.scene.layout.HBox) editor.lookup(".code-editor-status-bar");
        var text = ((javafx.scene.control.Label) bar.getChildren().get(2)).getText();
        assertTrue(text.startsWith("Ln 2, Col 3"), text);
        return null;
      });
    }
  }

  private static void press(BorderPane editor, KeyCode code, boolean control) {
    Event.fireEvent(editor, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, control, false, false));
  }
}
