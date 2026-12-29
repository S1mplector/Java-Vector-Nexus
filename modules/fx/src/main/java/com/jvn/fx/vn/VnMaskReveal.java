package com.jvn.fx.vn;

import java.nio.IntBuffer;
import java.util.stream.IntStream;

import javafx.scene.image.Image;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

/**
 * Fades an image in, pixel by pixel, in the order given by a grayscale mask. Every frame of the transition
 * changes all pixels, so they are written directly in the format that JavaFX draws, without a conversion on its
 * thread.
 *
 * <p>An instance holds the pixels of one image and one mask, which is a lot of memory.
 * {@link VnTransitionRenderer} keeps it only while the transition is running.
 */
final class VnMaskReveal {
  /** Share of the transition each pixel spends fading; softens the moving edge. */
  static final double EDGE = 0.15;

  private final Image source;
  private final Image mask;
  private final int width;
  private final int height;
  private final int[] colors;
  private final byte[] brightness;
  private final int[] pixels;
  private final PixelBuffer<IntBuffer> buffer;
  private final WritableImage frame;

  /**
   * Reads the image and stretches the mask over it.
   *
   * @param source image to reveal; must be completely loaded
   * @param mask grayscale image of any size; must be completely loaded
   */
  VnMaskReveal(Image source, Image mask) {
    this.source = source;
    this.mask = mask;
    this.width = (int) source.getWidth();
    this.height = (int) source.getHeight();
    this.colors = read(source);
    this.brightness = scaledBrightness(mask, width, height);
    this.pixels = new int[colors.length];
    this.buffer = new PixelBuffer<>(
        width, height, IntBuffer.wrap(pixels), PixelFormat.getIntArgbPreInstance());
    this.frame = new WritableImage(buffer);
  }

  /** Returns whether this object was made for exactly these two images. */
  boolean isFor(Image otherSource, Image otherMask) {
    return source == otherSource && mask == otherMask;
  }

  /**
   * Returns the image at a point of the transition.
   *
   * @param progress progress of the transition from 0, where nothing is visible, to 1
   * @return the image. The next call changes the same object, so draw it before calling again.
   */
  Image frame(double progress) {
    int[] opacity = new int[256];
    for (int i = 0; i < 256; i++) opacity[i] = (int) Math.round(255 * opacity(i / 255.0, progress));
    IntStream.range(0, height).parallel().forEach(y -> {
      for (int i = y * width, end = i + width; i < end; i++) {
        int color = colors[i];
        int alpha = (color >>> 24) * opacity[brightness[i] & 0xff] / 255;
        pixels[i] = premultiplied(color, alpha);
      }
    });
    buffer.updateBuffer(ignored -> null);
    return frame;
  }

  /**
   * Scales the colors by the opacity, rounded in the same way as JavaFX does it.
   *
   * @param color color as ARGB; its own alpha is ignored
   * @param alpha opacity from 0 through 255
   * @return the color in the premultiplied format
   */
  static int premultiplied(int color, int alpha) {
    if (alpha == 255) return color | 0xff000000;
    if (alpha == 0) return 0;
    int red = ((color >> 16 & 0xff) * alpha + 127) / 255;
    int green = ((color >> 8 & 0xff) * alpha + 127) / 255;
    int blue = ((color & 0xff) * alpha + 127) / 255;
    return alpha << 24 | red << 16 | green << 8 | blue;
  }

  /**
   * Returns how visible a pixel is. White starts at once and black finishes with the transition. Each pixel
   * fades over a short time instead of appearing suddenly.
   *
   * @param brightness brightness of the mask from 0 (black) to 1 (white)
   * @param progress progress of the transition from 0 to 1
   * @return opacity from 0 to 1
   */
  static double opacity(double brightness, double progress) {
    double start = (1.0 - brightness) * (1.0 - EDGE);
    return Math.max(0.0, Math.min(1.0, (progress - start) / EDGE));
  }

  /** Reads all pixels of an image as ARGB, in rows from the top. */
  private static int[] read(Image image) {
    int w = (int) image.getWidth();
    int h = (int) image.getHeight();
    int[] argb = new int[w * h];
    image.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), argb, 0, w);
    return argb;
  }

  /**
   * Stretches the mask over the image and converts it to brightness. Transparent mask pixels count as black.
   * Values between the mask's pixels are interpolated, so a small mask gives smooth results.
   *
   * @return a brightness from 0 to 255 (as unsigned byte) for each pixel of the image
   */
  private static byte[] scaledBrightness(Image mask, int width, int height) {
    int w = (int) mask.getWidth();
    int h = (int) mask.getHeight();
    int[] argb = read(mask);
    double[] gray = new double[argb.length];
    for (int i = 0; i < argb.length; i++) {
      int c = argb[i];
      gray[i] = (0.299 * (c >> 16 & 0xff) + 0.587 * (c >> 8 & 0xff) + 0.114 * (c & 0xff)) * (c >>> 24) / 255.0;
    }
    byte[] scaled = new byte[width * height];
    IntStream.range(0, height).parallel().forEach(y -> {
      double sy = Math.max(0, Math.min(h - 1, (y + 0.5) * h / height - 0.5));
      int y0 = (int) sy;
      int y1 = Math.min(h - 1, y0 + 1);
      for (int x = 0; x < width; x++) {
        double sx = Math.max(0, Math.min(w - 1, (x + 0.5) * w / width - 0.5));
        int x0 = (int) sx;
        int x1 = Math.min(w - 1, x0 + 1);
        double top = gray[y0 * w + x0] + (gray[y0 * w + x1] - gray[y0 * w + x0]) * (sx - x0);
        double bottom = gray[y1 * w + x0] + (gray[y1 * w + x1] - gray[y1 * w + x0]) * (sx - x0);
        scaled[y * width + x] = (byte) Math.round(top + (bottom - top) * (sy - y0));
      }
    });
    return scaled;
  }
}
