package com.jvn.fx.menu;

import java.io.File;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.fx.FxImageMemory;

import javafx.scene.image.Image;

/**
 * Loads and keeps the pictures that belong to saves. For use on the JavaFX thread only.
 *
 * <p>The files are as large as the game's window was when saving, but menus draw them small and a list can show
 * many at once. A picture is therefore only kept about as large as it is drawn. It is read again when it is needed
 * larger or when its file changes, for example because the player overwrote the save.
 */
final class SavePreviewImages {
  static final long BUDGET_BYTES = 128L * 1024L * 1024L;
  /** The memory budget is the real limit. This one only stops very small pictures from piling up. */
  private static final int MAX_PICTURES = 1024;
  /** Pixels per drawn unit in each direction. More than one keeps pictures sharp on displays with scaled content. */
  private static final double DETAIL = 2.0;

  /** A picture and the part of its full size at which it was read, from 0 to 1. */
  private record Preview(Image image, double scale, Size fullSize, long lastModified, long length) {
    boolean isFrom(File file) {
      return lastModified == file.lastModified() && length == file.length();
    }
  }

  private record Size(int width, int height) {}

  private final BoundedImageCache<Preview> previews =
      new BoundedImageCache<>(MAX_PICTURES, BUDGET_BYTES, preview -> FxImageMemory.estimatedBytes(preview.image()));
  private long readCount;

  /**
   * Returns the picture in a file, large enough to be drawn in an area. If the file is damaged,
   * {@link Image#isError()} is true for the result.
   *
   * @param file an existing file
   * @param width width of the area
   * @param height height of the area
   * @param cover true if the picture fills the area and is cut off, false if all of it is shown within the area
   */
  Image load(File file, double width, double height, boolean cover) {
    String path = file.getAbsolutePath();
    Preview preview = previews.get(path);
    boolean current = preview != null && preview.isFrom(file);
    if (current && preview.scale() >= neededScale(preview.fullSize(), width, height, cover)) return preview.image();

    // Read the time before the picture, so that a change in between is noticed on the next frame.
    long lastModified = file.lastModified();
    long length = file.length();
    Size fullSize = current ? preview.fullSize() : readSize(file);
    double scale = stepAtLeast(neededScale(fullSize, width, height, cover));
    preview = new Preview(read(file, fullSize, scale), scale, fullSize, lastModified, length);
    previews.put(path, preview);
    return preview.image();
  }

  /** Drops all pictures. */
  void clear() {
    previews.clear();
  }

  /** Returns how often a picture was read from its file. */
  long readCount() {
    return readCount;
  }

  /** Returns the estimated memory of all kept pictures in bytes. */
  long keptBytes() {
    return previews.currentWeight();
  }

  private Image read(File file, Size fullSize, double scale) {
    readCount++;
    String url = file.toURI().toString();
    if (scale >= 1) return new Image(url);
    return new Image(url, Math.ceil(fullSize.width() * scale), Math.ceil(fullSize.height() * scale), false, true);
  }

  private static double neededScale(Size fullSize, double width, double height, boolean cover) {
    if (fullSize == null) return 1;
    double horizontal = width / fullSize.width();
    double vertical = height / fullSize.height();
    return Math.min(1, DETAIL * (cover ? Math.max(horizontal, vertical) : Math.min(horizontal, vertical)));
  }

  /** Rounds up to 1, 0.71, 0.5, 0.35 and so on, so that resizing the window rarely reads the pictures again. */
  private static double stepAtLeast(double scale) {
    if (!(scale > 0)) return 1;
    int step = (int) Math.floor(-2 * Math.log(scale) / Math.log(2) + 1e-9);
    return Math.max(scale, Math.pow(2, -step / 2.0));
  }

  /** Returns the size without decoding the picture, or null if it can't be read. */
  private static Size readSize(File file) {
    try (ImageInputStream input = ImageIO.createImageInputStream(file)) {
      if (input == null) return null;
      Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext()) return null;
      ImageReader reader = readers.next();
      try {
        reader.setInput(input);
        return new Size(reader.getWidth(0), reader.getHeight(0));
      } finally {
        reader.dispose();
      }
    } catch (IOException | RuntimeException unreadable) {
      // reason: the picture is then read in full size, which reports whether it is damaged
      return null;
    }
  }
}
