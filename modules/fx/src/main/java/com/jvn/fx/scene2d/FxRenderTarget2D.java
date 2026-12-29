package com.jvn.fx.scene2d;

import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.RenderTarget2D;
import java.io.File;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * A picture that scenes can draw into before it is drawn on the screen, for example for masks.
 *
 * <p>It has a canvas that is never shown and an {@link FxBlitter2D} for drawing on it. To use the result,
 * JavaFX must copy the canvas into an image. That is slow, so the copy is kept until something is drawn again.
 * For use on the JavaFX thread.
 */
final class FxRenderTarget2D implements RenderTarget2D {
  private final double width;
  private final double height;
  private final double pixelScale;
  private final Canvas canvas;
  private final FxBlitter2D blitter;
  private boolean valid = true;
  private boolean snapshotDirty = true;
  private WritableImage cachedSnapshot;

  /**
   * Creates an empty picture.
   *
   * @param width width in units of the scene
   * @param height height in units of the scene
   * @param pixelScale pixels for each unit; more than 1 gives a sharper picture that takes more memory
   * @param projectRoot folder in which the blitter searches files, or {@code null}
   * @throws IllegalArgumentException if a size or the scale isn't positive and finite
   */
  FxRenderTarget2D(double width, double height, double pixelScale, File projectRoot) {
    validateDimensions(width, height, pixelScale);
    this.width = width;
    this.height = height;
    this.pixelScale = pixelScale;
    this.canvas = new Canvas(Math.ceil(width * pixelScale), Math.ceil(height * pixelScale));
    this.canvas.getGraphicsContext2D().scale(pixelScale, pixelScale);
    this.blitter = new FxBlitter2D(canvas.getGraphicsContext2D());
    this.blitter.setProjectRoot(projectRoot);
    this.blitter.setViewport(width, height);
    this.blitter.attachRenderTarget(this);
  }

  /** Returns the content as an image. The same image is returned until something is drawn again. */
  WritableImage snapshot() {
    ensureValid();
    if (!snapshotDirty && cachedSnapshot != null) return cachedSnapshot;
    cachedSnapshot = new WritableImage(
        Math.max(1, (int) Math.ceil(canvas.getWidth())),
        Math.max(1, (int) Math.ceil(canvas.getHeight())));
    SnapshotParameters parameters = new SnapshotParameters();
    parameters.setFill(Color.TRANSPARENT);
    canvas.snapshot(parameters, cachedSnapshot);
    snapshotDirty = false;
    return cachedSnapshot;
  }

  /** Marks the last image as out of date. The blitter calls this whenever it draws. */
  void markDirty() { snapshotDirty = true; }

  @Override public double getWidth() { return width; }
  @Override public double getHeight() { return height; }
  @Override public double getPixelScale() { return pixelScale; }
  @Override public Blitter2D getBlitter() { ensureValid(); return blitter; }
  @Override public boolean isValid() { return valid; }
  @Override public void dispose() { valid = false; cachedSnapshot = null; }

  /** Throws an exception if the picture has already been released. */
  private void ensureValid() {
    if (!valid) throw new IllegalStateException("Render target has been disposed");
  }

  /** Throws an exception if the size isn't usable, before a canvas is created with it. */
  private static void validateDimensions(double width, double height, double pixelScale) {
    if (!Double.isFinite(width) || width <= 0.0
        || !Double.isFinite(height) || height <= 0.0
        || !Double.isFinite(pixelScale) || pixelScale <= 0.0) {
      throw new IllegalArgumentException("Render target dimensions and pixel scale must be positive and finite");
    }
  }
}
