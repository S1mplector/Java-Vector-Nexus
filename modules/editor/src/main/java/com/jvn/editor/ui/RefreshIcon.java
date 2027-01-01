package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/**
 * The icon for reading contents again, used everywhere in the editor. It grows and glows while the mouse is
 * over the button in which it is placed.
 */
public final class RefreshIcon extends Pane {
  private static final Color GLOW = Color.web("#63c9f2");
  private final double iconSize;

  private RefreshIcon(double requestedSize) {
    iconSize = Math.max(14, Math.min(32, requestedSize));
    var artwork = CommandArtwork.of(CommandIcon.Kind.REFRESH, iconSize);
    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().addAll("jvn-fx-icon", "jvn-standard-refresh-icon");
    getChildren().setAll(artwork);
    IconButtonGlow.install(this, iconSize, GLOW);
  }

  /**
   * Creates the icon.
   *
   * @param size width and height in pixels, limited to 14 through 32
   */
  public static RefreshIcon of(double size) {
    return new RefreshIcon(size);
  }

  /** Small monochrome arrow for file and asset filters. */
  public static javafx.scene.layout.Region quiet() {
    var arrow = new javafx.scene.shape.SVGPath();
    arrow.setContent("M 14 6 A 6.25 6.25 0 1 0 14 12 M 14 2 V 6 H 10");
    arrow.setFill(null);
    arrow.setStroke(javafx.scene.paint.Color.web("#afb6bf"));
    arrow.setStrokeWidth(1.6);
    arrow.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
    arrow.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
    arrow.getStyleClass().add("sidebar-reload-arrow");
    return new javafx.scene.layout.StackPane(arrow);
  }

  /** Creates the icon with 18 pixels. */
  public static RefreshIcon compact() {
    return of(18);
  }

  /** Returns the width and height in pixels after limiting. */
  public double iconSize() {
    return iconSize;
  }
}
