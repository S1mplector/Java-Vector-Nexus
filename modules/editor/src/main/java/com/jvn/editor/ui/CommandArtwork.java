package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;

/**
 * Shows an icon of {@link CommandIcon}, which Engine Hub uses too. It is drawn as an image with twice the size,
 * so that it stays sharp on displays with a high resolution. Images are shared between all icons of the same
 * kind and size. Use it only on the JavaFX thread.
 */
final class CommandArtwork extends Pane {
  /**
   * Key of an image.
   *
   * @param kind the icon
   * @param pixels width and height of the image
   */
  private record Key(CommandIcon.Kind kind, int pixels) {}

  // Share pixels, never nodes. Keep toolbar sizes sharp on Retina displays.
  /** The images that were used last, 192 at most. */
  private static final Map<Key, Image> CACHE = new LinkedHashMap<>(128, .75f, true) {
    @Override protected boolean removeEldestEntry(Map.Entry<Key, Image> entry) {
      return size() > 192;
    }
  };

  /**
   * Creates an icon.
   *
   * @param size width and height as shown, in pixels
   */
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
