package com.jvn.core.scene2d;

/** The reading direction of a text. {@code AUTO} derives it from the characters. */
public enum TextDirection {
  /**
   * Decides for each line from its first character with a clear direction, and assumes left to right without
   * one.
   */
  AUTO,
  /** As in Latin script. */
  LEFT_TO_RIGHT,
  /** As in Arabic or Hebrew. */
  RIGHT_TO_LEFT
}
