package com.jvn.editor.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;

/** The column with line numbers and markers at the left of a code editor. */
final class CodeEditorGutter {
  private CodeEditorGutter() {}

  /**
   * Wraps what is shown for one line in a pane with the style of the gutter. The pane has the size that it
   * paints, including its padding, so that the text doesn't jump sideways while scrolling creates new lines.
   *
   * @param lineNumber line number, possibly with a marker
   */
  static StackPane wrap(Node lineNumber) {
    StackPane gutter = new StackPane(lineNumber);
    gutter.setAlignment(Pos.CENTER_LEFT);
    gutter.getStyleClass().add("code-editor-gutter");
    return gutter;
  }
}
