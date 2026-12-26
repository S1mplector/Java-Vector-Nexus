package com.jvn.core.scene2d;

/**
 * Backend-owned offscreen surface that can be drawn through a {@link Blitter2D}
 * and later composited into another surface from the same backend.
 */
public interface RenderTarget2D extends AutoCloseable {
  /** Returns the width in logical pixels. */
  double getWidth();
  /** Returns the height in logical pixels. */
  double getHeight();
  /** Returns the number of physical pixels per logical pixel. */
  double getPixelScale();
  /** Returns the renderer that draws onto this surface. */
  Blitter2D getBlitter();
  /** Returns whether the surface can still be used, which ends when it is disposed of. */
  boolean isValid();
  /** Releases the surface. It can't be used afterwards. */
  void dispose();

  @Override
  default void close() {
    dispose();
  }
}
