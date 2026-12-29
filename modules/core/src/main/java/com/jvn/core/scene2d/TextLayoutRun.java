package com.jvn.core.scene2d;

import java.util.Arrays;
import java.util.Objects;

/**
 * A piece of a line in one style, with its position and the places where a caret can stand. It belongs to a
 * {@link TextLayoutLine} and can't be changed.
 */
public final class TextLayoutRun {
  private final String text;
  private final TextStyle2D style;
  private final int startIndex;
  private final int endIndex;
  private final double x;
  private final double width;
  /** Indexes in the whole text where a caret can stand, in ascending order. The first is the start of the run. */
  private final int[] caretIndices;
  /** Distance of each caret place from the start of the run. */
  private final double[] caretOffsets;

  /**
   * Creates a run and copies both arrays, which must be equally long.
   *
   * @param x where the run starts in the layout
   */
  TextLayoutRun(
      String text,
      TextStyle2D style,
      int startIndex,
      int endIndex,
      double x,
      double width,
      int[] caretIndices,
      double[] caretOffsets
  ) {
    this.text = Objects.requireNonNull(text);
    this.style = Objects.requireNonNull(style);
    this.startIndex = startIndex;
    this.endIndex = endIndex;
    this.x = x;
    this.width = width;
    this.caretIndices = caretIndices.clone();
    this.caretOffsets = caretOffsets.clone();
  }

  /** Returns the text of the run. */
  public String text() { return text; }
  /** Returns the style of the whole run. */
  public TextStyle2D style() { return style; }
  /** Returns the index of the first character in the whole text. */
  public int startIndex() { return startIndex; }
  /** Returns the index after the last character in the whole text. */
  public int endIndex() { return endIndex; }
  /** Returns the horizontal position of the run in the layout. */
  public double x() { return x; }
  /** Returns the width of the run. */
  public double width() { return width; }
  /** Returns a copy of the character indexes where a caret can stand, in ascending order. */
  public int[] caretIndices() { return caretIndices.clone(); }
  /** Returns a copy of the distances from the start of the run to each of {@link #caretIndices()}. */
  public double[] caretOffsets() { return caretOffsets.clone(); }

  /**
   * Returns the horizontal position in the layout of the caret before a character. An index inside a combined
   * character gives the start of it, and one outside the run gives its nearer edge.
   */
  double caretX(int index) {
    int pos = Arrays.binarySearch(caretIndices, index);
    if (pos >= 0) return x + caretOffsets[pos];
    int insertion = -pos - 1;
    if (insertion <= 0) return x;
    if (insertion >= caretOffsets.length) return x + width;
    return x + caretOffsets[insertion - 1];
  }

  /**
   * Returns the index of the caret place nearest to a point.
   *
   * @param localX distance from the start of the run
   */
  int hitTest(double localX) {
    if (localX <= 0.0) return caretIndices[0];
    for (int i = 1; i < caretOffsets.length; i++) {
      double midpoint = (caretOffsets[i - 1] + caretOffsets[i]) * 0.5;
      if (localX < midpoint) return caretIndices[i - 1];
    }
    return caretIndices[caretIndices.length - 1];
  }
}
