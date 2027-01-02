package com.jvn.fx.ui;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Cached built-in artwork for the runtime. Project-provided images use the project asset loader. */
public final class PaintedIcons {
  private record Key(String name, int pixels) {}

  private static final Map<Key, Image> IMAGES = new ConcurrentHashMap<>();

  private PaintedIcons() {}

  public static Image image(String name) {
    return image(name, 0);
  }

  private static Image image(String name, int pixels) {
    return IMAGES.computeIfAbsent(new Key(name, pixels), key -> {
      var url = PaintedIcons.class.getResource("/com/jvn/branding/watercolor/" + key.name() + ".png");
      return new Image(Objects.requireNonNull(url, key.name()).toExternalForm(), pixels, pixels, true, true);
    });
  }

  public static ImageView view(String name, double size) {
    // Pre-filter tiny glyphs at double density so narrow strokes survive toolbar scaling.
    int pixels = size <= 16 ? 32 : size <= 24 ? 48 : size <= 32 ? 64 : 0;
    ImageView view = new ImageView(image(name, pixels));
    view.setFitWidth(size);
    view.setFitHeight(size);
    view.setPreserveRatio(true);
    view.setMouseTransparent(true);
    return view;
  }
}
