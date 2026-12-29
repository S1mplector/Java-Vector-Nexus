package com.jvn.core.scene2d;

/** Optional rendering features that a {@link Blitter2D} backend may provide. */
public enum RenderFeature {
  /** {@link Blitter2D#transform}. */
  AFFINE_TRANSFORM,
  /** Paths of lines, as in {@link Blitter2D#beginPath}. */
  VECTOR_PATHS,
  /** Line ends, corners and dashes. */
  ADVANCED_STROKE,
  /** {@link Blitter2D#setClipRect}. */
  RECTANGULAR_CLIP,
  /** Filled and outlined polygons. */
  POLYGONS,
  /** Filled and outlined arcs. */
  ARCS,
  /** {@link Blitter2D#setFillLinearGradient}. */
  LINEAR_GRADIENT,
  /** {@link Blitter2D#setFillRadialGradient}. */
  RADIAL_GRADIENT,
  /** {@link Blitter2D#setTextAlign(String, String)}. */
  TEXT_ALIGNMENT,
  /** Blend modes other than {@link RenderBlendMode#NORMAL}. */
  BLEND_MODES,
  /** {@link Blitter2D#setColorMatrix}. */
  COLOR_MATRIX,
  /** {@link Blitter2D#setBlurRadius}. */
  BLUR,
  /** {@link Blitter2D#createRenderTarget} and {@link Blitter2D#drawRenderTarget}. */
  OFFSCREEN_RENDER_TARGETS,
  /** {@link Blitter2D#applyAlphaMask}. */
  ALPHA_MASKS,
  /** Text layout measured with real fonts. */
  TEXT_LAYOUT
}
