package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.StackPane;

/** Watercolor plus sign for adding a tab. */
public final class NewTabIcon extends StackPane {
  private final double iconSize;

  private NewTabIcon(double requestedSize) {
    iconSize = Math.max(16, Math.min(34, requestedSize));
    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("new-tab-icon");
    getChildren().setAll(WatercolorIcon.view("plus", iconSize));
  }

  /**
   * Creates the icon.
   *
   * @param size width and height in pixels, limited to 16 through 34
   */
  public static NewTabIcon of(double size) {
    return new NewTabIcon(size);
  }

  /** Creates the icon with 20 pixels. */
  public static NewTabIcon compact() {
    return of(20);
  }

  /** Returns the width and height in pixels after limiting. */
  public double iconSize() {
    return iconSize;
  }
}
