package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;

/** FX-thread adapter for the same vector paths that Swing paints in the Engine Hub. */
final class CommandArtwork extends Pane {
  private record Key(CommandIcon.Kind kind, int pixels) {}

  // Share pixels, never nodes. Keep toolbar sizes sharp on Retina displays.
  private static final Map<Key, Image> CACHE = new LinkedHashMap<>(128, .75f, true) {
    @Override protected boolean removeEldestEntry(Map.Entry<Key, Image> entry) {
      return size() > 192;
    }
  };

  static CommandArtwork of(CommandIcon.Kind kind, double size) {
    return new CommandArtwork(kind, size);
  }

  private CommandArtwork(CommandIcon.Kind kind, double size) {
    var key = new Key(kind, (int) Math.ceil(size * 2));
    var image = CACHE.computeIfAbsent(key,
        k -> SwingFXUtils.toFXImage(CommandIcon.image(k.kind(), k.pixels()), null));
    var view = new ImageView(image);
    view.setFitWidth(size);
    view.setFitHeight(size);
    view.setSmooth(true);
    getChildren().add(view);
    setMinSize(size, size);
    setPrefSize(size, size);
    setMaxSize(size, size);
    setMouseTransparent(true);
  }
}
