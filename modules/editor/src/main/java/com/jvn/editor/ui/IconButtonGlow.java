package com.jvn.editor.ui;

import javafx.scene.control.ButtonBase;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/** Makes an icon grow and glow while the mouse is over its button, and shrink while the button is pressed. */
final class IconButtonGlow {
  private IconButtonGlow() {}

  /** Follows the button that the icon is put in, also if it is added to one later. */
  static void install(Region icon, double iconSize, Color glow) {
    icon.parentProperty().addListener((obs, oldParent, newParent) -> {
      if (!(newParent instanceof ButtonBase button)) return;
      button.hoverProperty().addListener((o, was, is) -> update(icon, button, iconSize, glow));
      button.pressedProperty().addListener((o, was, is) -> update(icon, button, iconSize, glow));
      update(icon, button, iconSize, glow);
    });
  }

  /** Sets size and glow for the present state of the button. */
  private static void update(Region icon, ButtonBase button, double iconSize, Color glow) {
    double scale = 1.0;
    DropShadow shadow = null;
    if (button.isPressed()) {
      scale = 0.94;
      shadow = new DropShadow(Math.max(2.4, iconSize * 0.14), glow.deriveColor(0, 0.8, 0.8, 0.72));
    } else if (button.isHover()) {
      scale = 1.05;
      shadow = new DropShadow(Math.max(5.0, iconSize * 0.3), glow);
    }
    icon.setScaleX(scale);
    icon.setScaleY(scale);
    icon.setEffect(shadow);
  }
}
