package com.jvn.editor.ui;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import org.fxmisc.richtext.CodeArea;

/**
 * Opens and closes the find bar at the top of a code editor, with shortcuts of its own: Ctrl+F opens it, Ctrl+H
 * opens it with the replace row, and Escape closes it. On a Mac, the Command key works as well.
 *
 * <p>The bar takes the {@code top} place of the editor's pane, so the editor must not use it for anything else.
 * The panel reacts to keys before the text does and consumes those that it handles.
 */
final class EditorSearchPanel {
  private final BorderPane editor;
  private final CodeArea codeArea;
  private final EditorSearchBar bar = new EditorSearchBar();

  /**
   * Creates the bar and adds the shortcuts to the editor. The bar stays closed.
   *
   * @param editor the pane whose top shows the bar
   * @param codeArea the text to search
   * @param replaceShortcut whether Ctrl+H opens the bar with its replace row
   */
  EditorSearchPanel(BorderPane editor, CodeArea codeArea, boolean replaceShortcut) {
    this.editor = editor;
    this.codeArea = codeArea;
    bar.setCodeArea(codeArea);
    bar.setOnClose(this::hide);
    editor.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
      boolean shortcut = e.isMetaDown() || e.isControlDown();
      if (shortcut && e.getCode() == KeyCode.F) {
        show();
      } else if (shortcut && replaceShortcut && e.getCode() == KeyCode.H) {
        showReplace();
        bar.focusReplace();
      } else if (e.getCode() == KeyCode.ESCAPE && isShown()) {
        hide();
      } else {
        return;
      }
      e.consume();
    });
  }

  /** Opens the bar and moves the focus to it. Searches for the selected text if it is on one line. */
  void show() {
    if (!isShown()) editor.setTop(bar);
    String selected = codeArea.getSelectedText();
    if (selected != null && !selected.isEmpty() && !selected.contains("\n")) bar.setSearchText(selected);
    bar.focus();
  }

  /** Opens the bar with its replace row. */
  void showReplace() {
    show();
    bar.showReplace(true);
  }

  /** Closes the bar, hides its replace row and returns the focus to the code. Does nothing if it is closed. */
  void hide() {
    if (!isShown()) return;
    editor.setTop(null);
    bar.showReplace(false);
    codeArea.requestFocus();
  }

  /** Returns whether the bar is open. */
  private boolean isShown() {
    return editor.getTop() == bar;
  }
}
