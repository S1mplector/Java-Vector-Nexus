package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

/**
 * Style classes of a part of a code editor's text.
 *
 * @param start offset of the first character
 * @param end offset after the last character
 */
record StyledRange(int start, int end, List<String> styles) {
  /** Adds a style to all text between two offsets, and splits ranges that are only partly inside. */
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

  /** Converts ranges that cover the text without gaps for the editor, and joins neighbours with equal styles. */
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
