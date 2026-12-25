package com.jvn.fx.ui;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;

/**
 * Clips canvas drawing. Use these instead of {@link GraphicsContext#clip()}.
 *
 * <p>For most clips JavaFX first draws a mask, using the opacity left over from earlier drawing. After
 * something faint, such as a fading particle, everything inside the clip becomes faint too. The faint mask is
 * also reused for the next one, so this can last for many frames.
 */
public final class CanvasClips {
  private static final double TOLERANCE = 1e-9;

  private CanvasClips() {}

  /**
   * Clips to a rectangle, rounded to whole canvas pixels, which JavaFX does without a mask. A rotated rectangle
   * is not rounded. Replaces the current path.
   */
  public static void clipRect(GraphicsContext gc, double x, double y, double width, double height) {
    Affine transform = gc.getTransform();
    Bounds pixels = transform.transform(new BoundingBox(x, y, Math.max(0, width), Math.max(0, height)));
    boolean upright = Math.abs(transform.getMxy()) < TOLERANCE && Math.abs(transform.getMyx()) < TOLERANCE;
    if (!upright || !Double.isFinite(pixels.getMaxX()) || !Double.isFinite(pixels.getMaxY())) {
      gc.beginPath();
      gc.rect(x, y, width, height);
      gc.closePath();
      clipPath(gc);
      return;
    }
    double left = Math.rint(pixels.getMinX());
    double top = Math.rint(pixels.getMinY());
    // JavaFX ignores an empty clip, which would let everything through.
    double right = Math.max(left + 1, Math.rint(pixels.getMaxX()));
    double bottom = Math.max(top + 1, Math.rint(pixels.getMaxY()));
    gc.setTransform(new Affine());
    gc.beginPath();
    gc.rect(left, top, right - left, bottom - top);
    gc.closePath();
    gc.clip();
    gc.setTransform(transform);
  }

  /** Clips to the current path, which can have any shape. */
  public static void clipPath(GraphicsContext gc) {
    clearLeftoverOpacity(gc);
    gc.clip();
  }

  /** Draws nothing visible at full opacity, both directly and through the buffer that JavaFX uses for masks. */
  private static void clearLeftoverOpacity(GraphicsContext gc) {
    gc.save();
    gc.setTransform(new Affine());
    gc.setGlobalAlpha(1.0);
    gc.setEffect(null);
    gc.setFill(Color.TRANSPARENT);
    for (BlendMode mode : new BlendMode[] {BlendMode.ADD, BlendMode.SRC_OVER}) {
      gc.setGlobalBlendMode(mode);
      gc.fillRect(0, 0, 1, 1);
    }
    gc.restore();
  }
}
