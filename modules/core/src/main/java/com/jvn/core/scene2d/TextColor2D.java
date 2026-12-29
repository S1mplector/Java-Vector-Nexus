package com.jvn.core.scene2d;

/**
 * The color of a piece of text, or the instruction to use the color that is already set.
 *
 * @param red 0 through 1
 * @param green 0 through 1
 * @param blue 0 through 1
 * @param alpha opacity, 0 through 1
 * @param inherited whether to use the current color; the other values then have no meaning
 */
public record TextColor2D(double red, double green, double blue, double alpha, boolean inherited) {
  private static final TextColor2D INHERITED = new TextColor2D(0, 0, 0, 0, true);

  /**
   * Checks the channels of a color.
   *
   * @throws IllegalArgumentException if a channel of a color that isn't inherited lies outside 0 through 1
   */
  public TextColor2D {
    if (!inherited && (!channel(red) || !channel(green) || !channel(blue) || !channel(alpha))) {
      throw new IllegalArgumentException("Text color channels must be finite and in [0, 1]");
    }
  }

  /** Returns the marker for the text color that is already set. */
  public static TextColor2D inherit() { return INHERITED; }

  /** Returns a color with components from 0 through 1. */
  public static TextColor2D rgba(double red, double green, double blue, double alpha) {
    return new TextColor2D(red, green, blue, alpha, false);
  }

  /** Returns whether a value lies from 0 through 1. */
  private static boolean channel(double value) {
    return Double.isFinite(value) && value >= 0.0 && value <= 1.0;
  }
}
