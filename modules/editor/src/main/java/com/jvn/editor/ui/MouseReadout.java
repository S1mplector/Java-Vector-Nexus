package com.jvn.editor.ui;

import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.stage.Screen;

/**
 * A text beside the mouse that moves along with it, for values read off a graph. An installed {@link Tooltip} stays where
 * it first appeared and is hidden while a mouse button is held.
 */
final class MouseReadout {
  /** Distance to the mouse, so that the text never lies under it and takes its events. */
  private static final double GAP = 16;

  private final Tooltip tooltip = new Tooltip();

  /** Sets the text. It can change while it is shown. */
  void setText(String text) {
    tooltip.setText(text);
  }

  /**
   * Shows the text beside the mouse, or moves it there. Does nothing if the node isn't in a visible window.
   *
   * @param owner node under the mouse, whose window and style sheets are used
   */
  void follow(Node owner, MouseEvent event) {
    if (owner.getScene() == null || owner.getScene().getWindow() == null || !owner.getScene().getWindow().isShowing()) return;
    double x = event.getScreenX(), y = event.getScreenY();
    if (!tooltip.isShowing()) tooltip.show(owner, x + GAP, y + GAP);
    var screens = Screen.getScreensForRectangle(x, y, 1, 1);
    var bounds = (screens.isEmpty() ? Screen.getPrimary() : screens.get(0)).getVisualBounds();
    tooltip.setAnchorX(beside(x, tooltip.getWidth(), bounds.getMaxX()));
    tooltip.setAnchorY(beside(y, tooltip.getHeight(), bounds.getMaxY()));
  }

  /** Hides the text. */
  void hide() {
    tooltip.hide();
  }

  /** Returns the start of a box after the mouse, or before it if the box would pass the end of the screen. */
  static double beside(double mouse, double size, double end) {
    return mouse + GAP + size <= end ? mouse + GAP : mouse - GAP - size;
  }
}
