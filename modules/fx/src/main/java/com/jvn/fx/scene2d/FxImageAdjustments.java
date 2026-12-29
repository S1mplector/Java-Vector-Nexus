package com.jvn.fx.scene2d;

import com.jvn.core.scene2d.EntityColors;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.Effect;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import org.jspecify.annotations.Nullable;

/**
 * Colors and blur of pictures on a JavaFX canvas, as scenes and stories draw them. Dimming and blur are effects of the
 * canvas, which run on the graphics card. Other color changes need a new picture.
 */
public final class FxImageAdjustments {
  private static final double EPSILON = 1e-9;
  /** The largest radius that JavaFX allows. */
  private static final double MAX_BLUR_RADIUS = 63.0;

  private FxImageAdjustments() {}

  /**
   * Returns the brightness from 0 to below 1 if that is all the matrix changes, so that {@link #effect} can do it.
   * Otherwise NaN, also for a missing or damaged matrix.
   */
  public static double dimming(double @Nullable [] matrix) {
    if (matrix == null || matrix.length < EntityColors.MATRIX_LENGTH) return Double.NaN;
    double brightness = matrix[0];
    if (!Double.isFinite(brightness) || brightness < 0.0 || brightness >= 1.0) return Double.NaN;
    for (int i = 0; i < EntityColors.MATRIX_LENGTH; i++) {
      double expected = switch (i) {
        case 0, 6, 12 -> brightness;
        case 18 -> 1.0;
        default -> 0.0;
      };
      if (Math.abs(matrix[i] - expected) > EPSILON) return Double.NaN;
    }
    return brightness;
  }

  /**
   * Returns the canvas effect for dimming and blur, or null if there is nothing to do.
   *
   * @param dimming result of {@link #dimming}; NaN for none
   * @param blurRadius radius in pixels
   */
  public static @Nullable Effect effect(double dimming, double blurRadius) {
    Effect effect = null;
    if (!Double.isNaN(dimming)) {
      // For values from 0 through 1 JavaFX's ColorAdjust shader scales HSB value,
      // which is exactly the uniform RGB multiplication represented by this matrix.
      // Prism executes the effect on the selected graphics pipeline, avoiding a CPU
      // pixel pass and a new texture upload for every animated Puppeteer frame.
      ColorAdjust brightness = new ColorAdjust();
      brightness.setBrightness(dimming - 1.0);
      effect = brightness;
    }
    if (blurRadius > EPSILON) {
      GaussianBlur blur = new GaussianBlur(Math.min(MAX_BLUR_RADIUS, blurRadius));
      blur.setInput(effect);
      effect = blur;
    }
    return effect;
  }

  /** Returns a copy of the picture with the color matrix applied to every pixel. This takes long for large pictures. */
  public static Image withColorMatrix(Image source, double[] matrix) {
    int width = Math.max(1, (int) Math.round(source.getWidth()));
    int height = Math.max(1, (int) Math.round(source.getHeight()));
    WritableImage output = new WritableImage(width, height);
    PixelReader reader = source.getPixelReader();
    PixelWriter writer = output.getPixelWriter();
    if (reader == null || writer == null) return output;
    int[] pixels = new int[width * height];
    reader.getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
    PixelEffects.applyColorMatrix(pixels, matrix);
    writer.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
    return output;
  }
}
