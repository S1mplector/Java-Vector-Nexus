package com.jvn.core.scene2d;

import java.util.Objects;

/** Immutable state applied while an offscreen target is composited. */
public final class CompositeOptions {
  /** The options that draw a layer unchanged. */
  private static final CompositeOptions NORMAL =
      new CompositeOptions(1.0, RenderBlendMode.NORMAL, 0.0, null);

  private final double alpha;
  private final RenderBlendMode blendMode;
  private final double blurRadius;
  private final double[] colorMatrix;

  /**
   * Creates the options.
   *
   * @param alpha opacity from 0 through 1
   * @param blendMode how the layer is combined with what is below it
   * @param blurRadius blur radius in pixels; 0 for none
   * @param colorMatrix 20 values, which are copied, or {@code null} to keep the colors
   * @throws IllegalArgumentException if a number is out of range or the matrix has a different length
   */
  public CompositeOptions(
      double alpha,
      RenderBlendMode blendMode,
      double blurRadius,
      double[] colorMatrix
  ) {
    if (!Double.isFinite(alpha) || alpha < 0.0 || alpha > 1.0) {
      throw new IllegalArgumentException("alpha must be finite and in [0, 1]");
    }
    if (!Double.isFinite(blurRadius) || blurRadius < 0.0) {
      throw new IllegalArgumentException("blurRadius must be finite and non-negative");
    }
    if (colorMatrix != null && colorMatrix.length != 20) {
      throw new IllegalArgumentException("colorMatrix must contain exactly 20 values");
    }
    this.alpha = alpha;
    this.blendMode = Objects.requireNonNull(blendMode, "blendMode");
    this.blurRadius = blurRadius;
    this.colorMatrix = colorMatrix == null ? null : colorMatrix.clone();
  }

  /** Returns options that draw a layer unchanged. */
  public static CompositeOptions normal() { return NORMAL; }

  /** Returns the opacity, 0 through 1. */
  public double alpha() { return alpha; }
  /** Returns how the layer is combined with what is below it. */
  public RenderBlendMode blendMode() { return blendMode; }
  /** Returns the blur radius in pixels, 0 for none. */
  public double blurRadius() { return blurRadius; }
  /** Returns a copy of the color matrix, or {@code null} if the colors aren't changed. */
  public double[] colorMatrix() { return colorMatrix == null ? null : colorMatrix.clone(); }

  /** Returns a copy with another opacity. */
  public CompositeOptions withAlpha(double value) {
    return new CompositeOptions(value, blendMode, blurRadius, colorMatrix);
  }

  /** Returns a copy with another blend mode. */
  public CompositeOptions withBlendMode(RenderBlendMode value) {
    return new CompositeOptions(alpha, value, blurRadius, colorMatrix);
  }

  /** Returns a copy with another blur radius. */
  public CompositeOptions withBlurRadius(double value) {
    return new CompositeOptions(alpha, blendMode, value, colorMatrix);
  }

  /** Returns a copy with another color matrix. {@code null} keeps the colors. */
  public CompositeOptions withColorMatrix(double[] value) {
    return new CompositeOptions(alpha, blendMode, blurRadius, value);
  }
}
