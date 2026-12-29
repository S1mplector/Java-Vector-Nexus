package com.jvn.core.scene2d;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Draws to offscreen layers and combines them. It works with every renderer that has
 * {@link RenderFeature#OFFSCREEN_RENDER_TARGETS}.
 *
 * <p>The compositor owns the layers it creates. {@link #close()} disposes of all of them at once, so use it in
 * a try-with-resources statement or keep it as long as its layers.
 */
public final class Compositor2D implements AutoCloseable {
  private final Blitter2D destination;
  private final List<RenderTarget2D> ownedTargets = new ArrayList<>();

  /**
   * Creates a compositor that draws onto a renderer.
   *
   * @throws UnsupportedOperationException if the renderer has no {@link
   *     RenderFeature#OFFSCREEN_RENDER_TARGETS}
   */
  public Compositor2D(Blitter2D destination) {
    this.destination = Objects.requireNonNull(destination, "destination");
    destination.require(RenderFeature.OFFSCREEN_RENDER_TARGETS);
  }

  /** Creates a layer with one physical pixel per logical pixel. The compositor owns it. */
  public RenderTarget2D createTarget(double width, double height) {
    return createTarget(width, height, 1.0);
  }

  /**
   * Creates a layer that the compositor owns.
   *
   * @param width width in logical pixels
   * @param height height in logical pixels
   * @param pixelScale physical pixels per logical pixel
   */
  public RenderTarget2D createTarget(double width, double height, double pixelScale) {
    RenderTarget2D target = destination.createRenderTarget(width, height, pixelScale);
    ownedTargets.add(target);
    return target;
  }

  /**
   * Creates a layer that the compositor owns and draws its contents.
   *
   * @param renderer draws the contents, and is called before this method returns
   */
  public RenderTarget2D renderToTarget(
      double width,
      double height,
      double pixelScale,
      Consumer<Blitter2D> renderer
  ) {
    Objects.requireNonNull(renderer, "renderer");
    RenderTarget2D target = createTarget(width, height, pixelScale);
    renderer.accept(target.getBlitter());
    return target;
  }

  /** Draws a layer onto the destination without effects. */
  public void composite(RenderTarget2D target, double x, double y, double width, double height) {
    composite(target, x, y, width, height, CompositeOptions.normal());
  }

  /**
   * Draws a layer onto the destination, scaled to the given size. The destination's drawing state is restored
   * afterwards.
   *
   * @throws UnsupportedOperationException if the renderer lacks a feature that the options need
   */
  public void composite(
      RenderTarget2D target,
      double x,
      double y,
      double width,
      double height,
      CompositeOptions options
  ) {
    Objects.requireNonNull(target, "target");
    Objects.requireNonNull(options, "options");
    ensureValid(target);
    validateOptions(options);

    destination.push();
    try {
      destination.setGlobalAlpha(options.alpha());
      if (options.blendMode() != RenderBlendMode.NORMAL) {
        destination.setBlendMode(options.blendMode());
      }
      if (options.blurRadius() > 0.0) destination.setBlurRadius(options.blurRadius());
      double[] matrix = options.colorMatrix();
      if (matrix != null) destination.setColorMatrix(matrix);
      destination.drawRenderTarget(target, x, y, width, height);
    } finally {
      destination.pop();
    }
  }

  /**
   * Draws a layer and, over it, a second one that becomes visible with the progress. The first layer stays
   * fully visible until the end, so it shows through transparent parts of the second one until it disappears at
   * 1.
   *
   * @param progress 0 shows only the first layer and 1 only the second; other values are limited to this range
   */
  public void crossFade(
      RenderTarget2D from,
      RenderTarget2D to,
      double progress,
      double x,
      double y,
      double width,
      double height
  ) {
    double t = Math.max(0.0, Math.min(1.0, progress));
    if (t < 1.0) composite(from, x, y, width, height);
    if (t > 0.0) composite(to, x, y, width, height, CompositeOptions.normal().withAlpha(t));
  }

  /**
   * Makes a layer transparent where a mask is transparent, by multiplying the opacity of both. The layer is
   * changed, and the mask isn't.
   *
   * @param content the layer to change
   * @param mask a layer of the same renderer
   * @throws IllegalStateException if a layer was disposed of
   * @throws UnsupportedOperationException if the renderer has no {@link RenderFeature#ALPHA_MASKS}
   */
  public void applyAlphaMask(RenderTarget2D content, RenderTarget2D mask) {
    ensureValid(content);
    ensureValid(mask);
    Blitter2D targetBlitter = content.getBlitter();
    targetBlitter.require(RenderFeature.ALPHA_MASKS);
    targetBlitter.applyAlphaMask(mask);
  }

  /**
   * Checks that the destination has everything that the options need.
   *
   * @throws UnsupportedOperationException if something isn't supported
   */
  private void validateOptions(CompositeOptions options) {
    RendererCapabilities capabilities = destination.getCapabilities();
    capabilities.requireBlendMode(options.blendMode());
    if (options.blurRadius() > 0.0) capabilities.require(RenderFeature.BLUR);
    if (options.colorMatrix() != null) capabilities.require(RenderFeature.COLOR_MATRIX);
  }

  /**
   * Checks that a layer wasn't disposed of.
   *
   * @throws IllegalStateException if it was
   */
  private static void ensureValid(RenderTarget2D target) {
    if (!target.isValid()) throw new IllegalStateException("Render target has been disposed");
  }

  /** Disposes of all layers that this compositor created, the newest first. */
  @Override
  public void close() {
    for (int i = ownedTargets.size() - 1; i >= 0; i--) {
      RenderTarget2D target = ownedTargets.get(i);
      if (target.isValid()) target.dispose();
    }
    ownedTargets.clear();
  }
}
