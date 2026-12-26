package com.jvn.core.text;

import java.text.BreakIterator;
import java.util.Arrays;
import java.util.Locale;

/**
 * Finds the places where a text can be cut without splitting a character that the player sees as one. An emoji or a
 * rare kanji takes at least two {@code char}s, and accents, skin tones and joined emoji add more.
 */
public final class TextCharacters {
  private TextCharacters() {}

  /** Returns the places where a text can be cut, in order, including 0 and the length of the text. */
  public static int[] boundaries(String text) {
    if (text == null || text.isEmpty()) return new int[] {0};
    int[] result = new int[text.length() + 1];
    if (isSimple(text)) {
      for (int i = 0; i < result.length; i++) result[i] = i;
      return result;
    }
    BreakIterator characters = BreakIterator.getCharacterInstance(Locale.ROOT);
    characters.setText(text);
    int count = 0;
    for (int at = characters.first(); at != BreakIterator.DONE; at = characters.next()) result[count++] = at;
    return Arrays.copyOf(result, count);
  }

  /**
   * Moves a cut back to the start of the character that it would split. If that leaves nothing, the first character
   * is kept whole instead, so that a loop which cuts a text into lines always gets further.
   *
   * @param text a text with at least one character
   * @param end where the text should be cut, limited to the text
   * @return a place to cut that is greater than 0
   */
  public static int wholeEnd(String text, int end) {
    int limited = Math.max(1, Math.min(end, text.length()));
    if (limited == text.length()) return limited;
    int[] boundaries = boundaries(text);
    int found = Arrays.binarySearch(boundaries, limited);
    int index = found >= 0 ? found : -found - 2;
    return boundaries[Math.max(1, index)];
  }

  /** Whether every {@code char} is a character of its own, as in most texts of European languages. */
  private static boolean isSimple(String text) {
    for (int i = 0; i < text.length(); i++) {
      char value = text.charAt(i);
      // The first combining mark is U+0300. A carriage return and a line feed belong together.
      if (value >= 0x300 || value == '\r') return false;
    }
    return true;
  }
}
