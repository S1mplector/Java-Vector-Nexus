package com.jvn.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TextValuesTest {
  @Test
  void firstNonBlankKeepsTheValueUnchanged() {
    assertEquals(" a ", TextValues.firstNonBlank(null, "  ", " a ", "b"));
    assertNull(TextValues.firstNonBlank(null, " "));
    assertNull(TextValues.firstNonBlank((String[]) null));
  }

  @Test
  void emptyVariantsNeverReturnNull() {
    assertEquals(" a ", TextValues.firstNonBlankOrEmpty("", " a "));
    assertEquals("", TextValues.firstNonBlankOrEmpty(null, " "));
    assertEquals("a", TextValues.firstNonBlankTrimmed(null, " a "));
    assertEquals("", TextValues.firstNonBlankTrimmed((String[]) null));
  }

  @Test
  void parseDoubleFallsBackOnlyForMissingOrInvalidText() {
    assertEquals(1.5, TextValues.parseDouble(" 1.5 ", 7));
    assertEquals(7, TextValues.parseDouble(null, 7));
    assertEquals(7, TextValues.parseDouble(" ", 7));
    assertEquals(7, TextValues.parseDouble("1,5", 7));
    assertEquals(Double.NaN, TextValues.parseDouble("NaN", 7));
  }

  @Test
  void parseFiniteDoubleAlsoRejectsNonFiniteText() {
    assertEquals(-2, TextValues.parseFiniteDouble("-2", 7));
    assertEquals(7, TextValues.parseFiniteDouble("NaN", 7));
    assertEquals(7, TextValues.parseFiniteDouble("-Infinity", 7));
    assertEquals(7, TextValues.parseFiniteDouble("x", 7));
  }
}
