package com.jvn.core.scene2d;

/** The shape of the ends of a line. */
public enum StrokeCap {
  BUTT("butt"), ROUND("round"), SQUARE("square");

  private final String apiName;
  StrokeCap(String apiName) { this.apiName = apiName; }
  /** Returns the name passed to {@link Blitter2D#setStrokeCap(String)}. */
  public String apiName() { return apiName; }
}
