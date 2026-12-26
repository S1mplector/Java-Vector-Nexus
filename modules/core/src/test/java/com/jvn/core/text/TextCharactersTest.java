package com.jvn.core.text;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TextCharactersTest {
  private static final String SMILE = "\uD83D\uDE00";
  private static final String RARE_KANJI = "\uD842\uDFB7";
  private static final String FAMILY = "\uD83D\uDC69\u200D\uD83D\uDC67";
  private static final String THUMB_WITH_SKIN_TONE = "\uD83D\uDC4D\uD83C\uDFFD";

  @Test
  void charactersOfSeveralCharsAreNotSplit() {
    assertArrayEquals(new int[] {0}, TextCharacters.boundaries(null));
    assertArrayEquals(new int[] {0}, TextCharacters.boundaries(""));
    assertArrayEquals(new int[] {0, 1, 2, 3}, TextCharacters.boundaries("a\u00e9 "));
    assertArrayEquals(new int[] {0, 1, 3, 4}, TextCharacters.boundaries("a" + SMILE + "b"));
    assertArrayEquals(new int[] {0, 2, 3}, TextCharacters.boundaries(RARE_KANJI + "\u91ce"));
    assertArrayEquals(new int[] {0, 2, 3}, TextCharacters.boundaries("e\u0301x"));
    assertArrayEquals(new int[] {0, 5, 9}, TextCharacters.boundaries(FAMILY + THUMB_WITH_SKIN_TONE));
  }

  @Test
  void aCutMovesBackButKeepsAtLeastOneCharacter() {
    String text = "a" + SMILE + "b";
    assertEquals(1, TextCharacters.wholeEnd(text, 0));
    assertEquals(1, TextCharacters.wholeEnd(text, 2));
    assertEquals(3, TextCharacters.wholeEnd(text, 3));
    assertEquals(4, TextCharacters.wholeEnd(text, 99));
    assertEquals(2, TextCharacters.wholeEnd(SMILE + "b", 1));
    assertEquals(5, TextCharacters.wholeEnd(FAMILY + "b", 3));
    assertEquals(1, TextCharacters.wholeEnd("a", 0));
  }

  @Test
  void halfOfAPairInTheTextIsKept() {
    assertArrayEquals(new int[] {0, 1, 2, 3}, TextCharacters.boundaries("a\uD83Db"));
  }
}
