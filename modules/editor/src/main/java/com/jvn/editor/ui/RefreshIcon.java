package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/**
 * Refresh icons for editor commands and filter rows. Only the standard command animates on hover.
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

  /** The blue Explorer arrows stay still beside a search field. */
  public static Region explorer(double size) {
    return CommandArtwork.of(CommandIcon.Kind.EXPLORER_REFRESH, size);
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
