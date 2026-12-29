package com.jvn.core.scene2d;

/** Which part of the text lies at the vertical drawing position. */
public enum TextVerticalAlign {
  BASELINE("baseline"), TOP("top"), MIDDLE("middle"), BOTTOM("bottom");

  private final String apiName;
  /** Creates an alignment with the name that backends know. */
  TextVerticalAlign(String apiName) { this.apiName = apiName; }
  /** Returns the name passed to {@link Blitter2D#setTextAlign(String, String)}. */
  public String apiName() { return apiName; }
}
