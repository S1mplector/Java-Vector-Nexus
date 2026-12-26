package com.jvn.core.scene2d;

import java.util.List;

/**
 * One line of a {@link TextLayout2D}. Distances are in logical pixels.
 *
 * @param runs the pieces of the line, each with one style
 * @param width width of the text
 * @param baseline vertical position of the baseline within the layout
 * @param ascent height above the baseline
 * @param descent depth below the baseline
 * @param lineHeight distance to the next line
 * @param rightToLeft whether the line is read from right to left
 * @param startIndex index in the whole text of the first character
 * @param endIndex index after the last character
 */
public record TextLayoutLine(
    List<TextLayoutRun> runs,
    double width,
    double baseline,
    double ascent,
    double descent,
    double lineHeight,
    boolean rightToLeft,
    int startIndex,
    int endIndex
) {
  public TextLayoutLine {
    runs = List.copyOf(runs);
  }
}
