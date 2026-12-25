package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class NumberFieldsTest {
  private final Locale before = Locale.getDefault();

  @AfterEach
  void restoreLocale() {
    Locale.setDefault(before);
  }

  @Test
  void acceptsPointAndCommaWhereTheSystemUsesACommaForDecimals() {
    Locale.setDefault(Locale.GERMANY);
    assertEquals(1.5, NumberFields.parse(" 1,5 "));
    assertEquals(1.5, NumberFields.parse("1.5"));
    assertThrows(NumberFormatException.class, () -> NumberFields.parse("1.234,5"));
  }

  @Test
  void rejectsACommaElsewhereInsteadOfReadingOneThousandAsOne() {
    Locale.setDefault(Locale.US);
    assertThrows(NumberFormatException.class, () -> NumberFields.parse("1,000"));
  }
}
