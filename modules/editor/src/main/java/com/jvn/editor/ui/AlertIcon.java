package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.StackPane;

/** Watercolor warning triangle. */
public final class AlertIcon extends StackPane {
  private final double iconSize;

  private AlertIcon(double requestedSize) {
    iconSize = Math.max(12, Math.min(32, requestedSize));
    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().addAll("jvn-fx-icon", "jvn-alert-icon");
    getChildren().setAll(WatercolorIcon.view("warning", iconSize));
  }

  /**
   * Creates the icon.
   *
   * @param color retained for callers that previously supplied a tint
   * @param size width and height in pixels, limited to 12 through 32
   */
  public static AlertIcon of(String color, double size) {
    return new AlertIcon(size);
  }

  /** Returns the width and height in pixels after limiting. */
  public double iconSize() {
    return iconSize;
  }
}
