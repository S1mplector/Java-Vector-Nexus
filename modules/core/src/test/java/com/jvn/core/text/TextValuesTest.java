package com.jvn.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

  @Test
  void trimmingTreatsEmptyTextAsMissing() {
    assertEquals("a b", TextValues.trimOr(" a b ", "x"));
    assertEquals("x", TextValues.trimOr("  ", "x"));
    assertNull(TextValues.trimOr(null, null));
    assertEquals("a", TextValues.trimToNull(" a "));
    assertNull(TextValues.trimToNull(" "));
    assertEquals("ab", TextValues.trimmedLowerCase(" AB "));
    assertEquals("", TextValues.trimmedLowerCase(null));
  }

  @Test
  void parseBooleanFallsBackForMissingOrUnknownText() {
    for (String raw : new String[] {"true", " YES ", "on", "1"}) {
      assertTrue(TextValues.parseBoolean(raw, false), raw);
    }
    for (String raw : new String[] {"false", " No ", "OFF", "0"}) {
      assertFalse(TextValues.parseBoolean(raw, true), raw);
    }
    for (String raw : new String[] {null, "", " ", "maybe"}) {
      assertTrue(TextValues.parseBoolean(raw, true));
      assertFalse(TextValues.parseBoolean(raw, false));
    }
  }
}
