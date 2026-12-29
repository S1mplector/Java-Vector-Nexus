package com.jvn.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Escapes of quoted texts in scripts. */
class QuotedTextTest {
  @Test
  void resolvesEscapes() {
    assertEquals("a\n\r\t\"\\b", TextValues.unescapeQuoted("a\\n\\r\\t\\\"\\\\b"));
  }

  @Test
  void dropsTheBackslashOfUnknownEscapesButKeepsOneAtTheEnd() {
    assertEquals("q\\", TextValues.unescapeQuoted("\\q\\"));
    assertEquals("", TextValues.unescapeQuoted(null));
  }
}
