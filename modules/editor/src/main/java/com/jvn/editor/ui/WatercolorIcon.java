package com.jvn.editor.ui;

import com.jvn.fx.ui.PaintedIcons;
import java.util.Locale;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

/** Share the artwork, but give each control its own JavaFX node. */
public final class WatercolorIcon {
  private WatercolorIcon() {}

  static String key(Enum<?> kind) {
    return kind.name().toLowerCase(Locale.ROOT).replace('_', '-');
  }

  public static Image image(String key) {
    return PaintedIcons.image(key);
  }

  public static ImageView view(String key, double size) {
    return PaintedIcons.view(key, size);
  }

  public static StackPane region(String key, double size) {
    var pane = new StackPane(view(key, size));
    pane.setMinSize(size, size);
    pane.setPrefSize(size, size);
    pane.setMaxSize(size, size);
    pane.setMouseTransparent(true);
    return pane;
  }
}
