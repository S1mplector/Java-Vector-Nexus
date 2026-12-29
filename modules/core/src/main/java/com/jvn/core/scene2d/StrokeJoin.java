package com.jvn.core.scene2d;

/** The shape of the corners of a line. */
public enum StrokeJoin {
  MITER("miter"), ROUND("round"), BEVEL("bevel");

  private final String apiName;
  /** Creates a shape with the name that backends know. */
  StrokeJoin(String apiName) { this.apiName = apiName; }
  /** Returns the name passed to {@link Blitter2D#setStrokeJoin(String)}. */
  public String apiName() { return apiName; }
}
