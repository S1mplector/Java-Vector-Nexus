package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Lines and styled ranges of the code editors. */
@SuppressWarnings("NullAway")
class ScriptRangesTest {
  @Test
  void splitsLinesAndKeepsTheEmptyLastOne() {
    assertEquals(List.of(new ScriptLine(0, 0, 2, "ab"), new ScriptLine(1, 3, 3, "")), ScriptLine.split("ab\n"));
    assertEquals(List.of(new ScriptLine(0, 0, 0, "")), ScriptLine.split(null));
  }

  @Test
  void addsAStyleToPartsOfRanges() {
    var ranges = List.of(new StyledRange(0, 4, List.of("a")), new StyledRange(4, 8, List.of()));
    assertEquals(
        List.of(new StyledRange(0, 2, List.of("a")), new StyledRange(2, 4, List.of("a", "error")),
            new StyledRange(4, 6, List.of("error")), new StyledRange(6, 8, List.of())),
        StyledRange.overlay(ranges, 2, 6, "error"));
  }

  @Test
  void joinsNeighboursWithTheSameStyles() {
    var spans = StyledRange.toStyleSpans(List.of(new StyledRange(0, 2, List.of("a")),
        new StyledRange(2, 5, List.of("a")), new StyledRange(5, 6, List.of())));
    assertEquals(2, spans.getSpanCount());
    assertEquals(5, spans.getStyleSpan(0).getLength());
  }
}
