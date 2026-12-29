package com.jvn.core.scene2d;

/**
 * The size of a line of text in logical pixels.
 *
 * @param width width of the text
 * @param ascent height above the baseline
 * @param descent depth below the baseline
 * @param leading extra space between lines
 */
public record TextFontMetrics2D(double width, double ascent, double descent, double leading) {
  /**
   * Checks the measurements.
   *
   * @throws IllegalArgumentException if one is negative
   */
  public TextFontMetrics2D {
    if (width < 0 || ascent < 0 || descent < 0 || leading < 0) {
      throw new IllegalArgumentException("Text metrics cannot be negative");
    }
  }

  /** Returns the distance between the baselines of two lines. */
  public double lineHeight() { return ascent + descent + leading; }
}
