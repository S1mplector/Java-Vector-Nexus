package com.jvn.core.scene2d;

/** The horizontal alignment of text. */
public enum TextHorizontalAlign {
  LEFT("left"), CENTER("center"), RIGHT("right");

  private final String apiName;
  /** Creates an alignment with the name that backends know. */
  TextHorizontalAlign(String apiName) { this.apiName = apiName; }
  /** Returns the name passed to {@link Blitter2D#setTextAlign(String, String)}. */
  public String apiName() { return apiName; }
}
