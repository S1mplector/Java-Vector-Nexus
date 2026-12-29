package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

/**
 * Style classes of a part of a code editor's text. A list of ranges in order, without gaps or overlaps,
 * describes the whole text. Working with such lists makes it possible to add marks for errors on top of the
 * highlighting before the editor gets the result.
 *
 * @param start offset of the first character
 * @param end offset after the last character
 * @param styles style classes from the editor's stylesheet; empty for plain text
 */
record StyledRange(int start, int end, List<String> styles) {
  /**
   * Adds a style to all text between two offsets, and splits ranges that are only partly inside. The original
   * ranges aren't changed.
   *
   * @param ranges ranges in the order of the text
   * @param start offset of the first character to style
   * @param end offset after the last one. If it isn't larger than {@code start}, the same list is returned.
   * @param style style class to add; ranges that already have it stay as they are
   */
  static List<StyledRange> overlay(List<StyledRange> ranges, int start, int end, String style) {
    if (end <= start) return ranges;
    List<StyledRange> out = new ArrayList<>();
    for (StyledRange range : ranges) {
      if (range.end <= start || range.start >= end) {
        out.add(range);
        continue;
      }
      if (range.start < start) out.add(new StyledRange(range.start, start, range.styles));
      List<String> merged = new ArrayList<>(range.styles);
      if (!merged.contains(style)) merged.add(style);
      out.add(new StyledRange(Math.max(range.start, start), Math.min(range.end, end), merged));
      if (range.end > end) out.add(new StyledRange(end, range.end, range.styles));
    }
    return out;
  }

  /**
   * Converts ranges for the editor, and joins neighbours with equal styles. The offsets themselves are lost:
   * only the lengths are passed on, so the ranges must begin at the start of the text and have no gaps.
   */
  static StyleSpans<Collection<String>> toStyleSpans(List<StyledRange> ranges) {
    StyleSpansBuilder<Collection<String>> out = new StyleSpansBuilder<>();
    for (int i = 0; i < ranges.size(); ) {
      StyledRange first = ranges.get(i);
      int end = first.end;
      for (i++; i < ranges.size() && ranges.get(i).start == end && ranges.get(i).styles.equals(first.styles); i++) {
        end = ranges.get(i).end;
      }
      out.add(first.styles, Math.max(0, end - first.start));
    }
    return out.create();
  }
}
