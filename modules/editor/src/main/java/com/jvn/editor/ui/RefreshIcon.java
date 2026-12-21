package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.CacheHint;
import javafx.scene.control.ButtonBase;
import javafx.scene.effect.DropShadow;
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
    parentProperty().addListener((obs, oldParent, newParent) -> {
      if (newParent instanceof ButtonBase button) installButtonTreatment(button);
    });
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

  private void installButtonTreatment(ButtonBase button) {
    button.hoverProperty().addListener((obs, wasHovered, hovered) -> updateButtonEffect(button));
    button.pressedProperty().addListener((obs, wasPressed, pressed) -> updateButtonEffect(button));
    updateButtonEffect(button);
  }

  private void updateButtonEffect(ButtonBase button) {
    if (button.isPressed()) {
      setScaleX(0.94);
      setScaleY(0.94);
      setEffect(new DropShadow(Math.max(2.4, iconSize * 0.14), GLOW.deriveColor(0, 0.8, 0.8, 0.72)));
    } else if (button.isHover()) {
      setScaleX(1.05);
      setScaleY(1.05);
      setEffect(new DropShadow(Math.max(5.0, iconSize * 0.3), GLOW));
    } else {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(null);
    }
  }
}
