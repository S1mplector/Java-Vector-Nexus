package com.jvn.core.scene2d;

/**
 * How something is combined with what is already drawn. A renderer lists the modes it supports in its
 * {@link RendererCapabilities}.
 */
public enum RenderBlendMode {
  /** Covers what is below, according to the opacity. */
  NORMAL("normal"),
  /** Adds the colors, which makes overlapping parts brighter. */
  ADDITIVE("additive"),
  /** Multiplies the colors, which makes them darker. */
  MULTIPLY("multiply"),
  /** Multiplies the inverted colors, which makes them brighter. */
  SCREEN("screen"),
  /** Keeps what is already drawn, but only where the new content is opaque. */
  DESTINATION_IN("destination-in");

  private final String apiName;

  /** Creates a mode with the name that backends know. */
  RenderBlendMode(String apiName) {
    this.apiName = apiName;
  }

  /** Returns the name passed to {@link Blitter2D#setBlendMode(String)}. */
  public String apiName() {
    return apiName;
  }
}
