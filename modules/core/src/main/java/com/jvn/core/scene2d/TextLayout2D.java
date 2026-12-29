package com.jvn.core.scene2d;

import java.util.List;

/**
 * Text that was broken into lines and positioned by {@link Blitter2D#layoutText}. It can be drawn any number of
 * times with {@link Blitter2D#drawTextLayout}, and it finds the character at a point and the place of a
 * character. It can't be changed.
 *
 * <p>All positions are in logical pixels from the top left corner of the layout.
 */
public final class TextLayout2D {
  private final List<TextLayoutLine> lines;
  private final double width;
  private final double height;
  private final boolean truncated;
  private final int textLength;

  /**
   * Creates a layout from finished lines.
   *
   * @param textLength number of characters in the whole text, including those that were cut off
   */
  TextLayout2D(List<TextLayoutLine> lines, double width, double height, boolean truncated, int textLength) {
    this.lines = List.copyOf(lines);
    this.width = width;
    this.height = height;
    this.truncated = truncated;
    this.textLength = textLength;
  }

  /** Returns the lines from top to bottom. */
  public List<TextLayoutLine> lines() { return lines; }
  /** Returns the width of the layout. */
  public double width() { return width; }
  /** Returns the height of the layout. */
  public double height() { return height; }
  /** Returns whether text was left out because of a limit. */
  public boolean truncated() { return truncated; }
  /** Returns the number of characters in the text that was laid out. */
  public int textLength() { return textLength; }

  /**
   * Returns the caret position nearest to a point. Points outside the text give the nearest line.
   *
   * @param x horizontal position within the layout
   * @param y vertical position within the layout
   */
  public TextHitResult hitTest(double x, double y) {
    if (lines.isEmpty()) return new TextHitResult(0, 0, false);
    int lineIndex = lines.size() - 1;
    for (int i = 0; i < lines.size(); i++) {
      TextLayoutLine line = lines.get(i);
      double top = line.baseline() - line.ascent();
      if (y < top + line.lineHeight()) { lineIndex = i; break; }
    }
    TextLayoutLine line = lines.get(lineIndex);
    if (line.runs().isEmpty()) return new TextHitResult(line.startIndex(), lineIndex, false);
    for (TextLayoutRun run : line.runs()) {
      if (x <= run.x() + run.width()) {
        int index = run.hitTest(x - run.x());
        return new TextHitResult(index, lineIndex, x > run.caretX(index));
      }
    }
    return new TextHitResult(line.endIndex(), lineIndex, true);
  }

  /**
   * Returns the horizontal position of the caret before a character. An index outside the visible text gives
   * the end of the last line, or 0 for an empty layout.
   */
  public double caretX(int characterIndex) {
    for (TextLayoutLine line : lines) {
      if (characterIndex < line.startIndex() || characterIndex > line.endIndex()) continue;
      for (TextLayoutRun run : line.runs()) {
        if (characterIndex >= run.startIndex() && characterIndex <= run.endIndex()) {
          return run.caretX(characterIndex);
        }
      }
    }
    if (lines.isEmpty() || lines.get(lines.size() - 1).runs().isEmpty()) return 0.0;
    TextLayoutRun last = lines.get(lines.size() - 1).runs().get(
        lines.get(lines.size() - 1).runs().size() - 1);
    return last.x() + last.width();
  }
}
