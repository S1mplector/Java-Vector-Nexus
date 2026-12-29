package com.jvn.editor.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/** The row below a code editor with a message at the left and the caret position at the right. */
final class CodeEditorStatusBar {
  private CodeEditorStatusBar() {}

  /**
   * Puts the labels in a new row and gives them their styles. The editor keeps the labels and changes their
   * texts itself.
   *
   * @param primary message at the left, such as the number of errors
   * @param secondary caret position and size of the text at the right
   */
  static HBox create(Label primary, Label secondary) {
    primary.getStyleClass().add("code-editor-status-primary");
    secondary.getStyleClass().add("code-editor-status-secondary");
    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);
    HBox bar = new HBox(10, primary, spacer, secondary);
    bar.getStyleClass().add("code-editor-status-bar");
    bar.setPadding(new Insets(4, 10, 4, 10));
    bar.setAlignment(Pos.CENTER_LEFT);
    return bar;
  }
}
