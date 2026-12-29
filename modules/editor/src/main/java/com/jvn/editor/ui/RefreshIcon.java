package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/** Standard scalable Windows 7-style refresh icon shared by every editor surface. */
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

  public static RefreshIcon of(double size) {
    return new RefreshIcon(size);
  }

  public static RefreshIcon compact() {
    return of(18);
  }

  public double iconSize() {
    return iconSize;
  }
}
