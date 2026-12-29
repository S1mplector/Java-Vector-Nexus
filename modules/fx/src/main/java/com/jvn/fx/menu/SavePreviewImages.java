package com.jvn.fx.menu;

import java.io.File;
import java.util.stream.IntStream;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.fx.FxImageMemory;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

/**
 * Loads and keeps the pictures that belong to saves. For use on the JavaFX thread only.
 *
 * <p>The files are as large as the game's window was when saving, but menus draw them small and a list can show
 * many at once. A picture is therefore only kept with the detail that is needed to draw it. It is read again when it is needed
 * larger or when its file changes, for example because the player overwrote the save.
 */
final class SavePreviewImages {
  /** Memory that all kept pictures together may take. */
  static final long BUDGET_BYTES = 128L * 1024L * 1024L;
  /** The memory budget is the real limit. This one only stops very small pictures from piling up. */
  private static final int MAX_PICTURES = 1024;
  /** Pixels per drawn unit in each direction. More than one keeps pictures sharp on displays with scaled content. */
  private static final double DETAIL = 2.0;

  /**
   * How many times smaller than its file a picture can be kept. Larger steps than one mean that resizing the window
   * rarely reads the pictures again.
   */
  private static final int[] REDUCTIONS = {16, 12, 8, 6, 4, 3, 2};

  /** A picture and how many times smaller than its file it is. */
  private record Preview(Image image, int reduction, double fullWidth, double fullHeight, long lastModified, long length) {
    /** Returns whether the picture still matches the file, judged by its time of change and its size. */
    boolean isFrom(File file) {
      return lastModified == file.lastModified() && length == file.length();
    }
  }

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
    if (preview != null && preview.isFrom(file)
        && preview.reduction() <= reduction(preview.fullWidth(), preview.fullHeight(), width, height, cover)) {
      return preview.image();
    }

    // Read the time before the picture, so that a change in between is noticed on the next frame.
    long lastModified = file.lastModified();
    long length = file.length();
    readCount++;
    Image full = new Image(file.toURI().toString());
    int reduction = full.isError() ? 1 : reduction(full.getWidth(), full.getHeight(), width, height, cover);
    Image kept = reduction == 1 ? full : reduced(full, reduction);
    previews.put(path, new Preview(kept, reduction, full.getWidth(), full.getHeight(), lastModified, length));
    return kept;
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

  /** Returns how many times smaller a picture can be and still have enough detail for an area. */
  private static int reduction(double fullWidth, double fullHeight, double width, double height, boolean cover) {
    double horizontal = fullWidth / (width * DETAIL);
    double vertical = fullHeight / (height * DETAIL);
    double possible = cover ? Math.min(horizontal, vertical) : Math.max(horizontal, vertical);
    for (int reduction : REDUCTIONS) if (reduction <= possible) return reduction;
    return 1;
  }

  /**
   * Makes a picture smaller by averaging squares of pixels. This takes less time than letting JavaFX scale it while
   * decoding, which matters when a long list opens.
   */
  static Image reduced(Image full, int reduction) {
    int fullWidth = (int) full.getWidth();
    int fullHeight = (int) full.getHeight();
    int width = (fullWidth + reduction - 1) / reduction;
    int height = (fullHeight + reduction - 1) / reduction;
    int[] source = new int[fullWidth * fullHeight];
    int[] result = new int[width * height];
    // Premultiplied colors, so that transparent pixels don't darken the edges next to them.
    var format = PixelFormat.getIntArgbPreInstance();
    full.getPixelReader().getPixels(0, 0, fullWidth, fullHeight, format, source, 0, fullWidth);
    IntStream.range(0, height).parallel().forEach(y -> {
      int bottom = Math.min(fullHeight, (y + 1) * reduction);
      for (int x = 0; x < width; x++) {
        int right = Math.min(fullWidth, (x + 1) * reduction);
        result[y * width + x] = average(source, fullWidth, x * reduction, y * reduction, right, bottom);
      }
    });
    WritableImage image = new WritableImage(width, height);
    image.getPixelWriter().setPixels(0, 0, width, height, format, result, 0, width);
    return image;
  }

  /** Returns the average color of a block of pixels, used to make a picture smaller. */
  private static int average(int[] pixels, int rowLength, int left, int top, int right, int bottom) {
    int alpha = 0;
    int red = 0;
    int green = 0;
    int blue = 0;
    for (int y = top; y < bottom; y++) {
      for (int i = y * rowLength + left, end = y * rowLength + right; i < end; i++) {
        int color = pixels[i];
        alpha += color >>> 24;
        red += color >> 16 & 0xff;
        green += color >> 8 & 0xff;
        blue += color & 0xff;
      }
    }
    int count = (right - left) * (bottom - top);
    int half = count / 2;
    return (alpha + half) / count << 24 | (red + half) / count << 16 | (green + half) / count << 8 | (blue + half) / count;
  }
}
