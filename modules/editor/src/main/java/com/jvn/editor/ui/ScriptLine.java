package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * A line of a script and its place in the whole text.
 *
 * @param index number of the line, from 0
 * @param start offset of its first character
 * @param end offset of its line break or of the end of the text
 * @param text the line without its line break
 */
record ScriptLine(int index, int start, int end, String text) {
  /**
   * Splits a text into its lines at each {@code \n}. A {@code \r} before it stays in the line. There is always
   * at least one line, also for {@code null}, and a line break at the end is followed by an empty line, as in
   * the editor.
   */
  static List<ScriptLine> split(String text) {
    String source = text == null ? "" : text;
    List<ScriptLine> out = new ArrayList<>();
    int start = 0;
    for (int i = 0; i <= source.length(); i++) {
      if (i == source.length() || source.charAt(i) == '\n') {
        out.add(new ScriptLine(out.size(), start, i, source.substring(start, i)));
        start = i + 1;
      }
    }
    return out;
  }

  /** Returns the text without spaces at its ends. */
  String trimmed() {
    return text.trim();
  }
}
