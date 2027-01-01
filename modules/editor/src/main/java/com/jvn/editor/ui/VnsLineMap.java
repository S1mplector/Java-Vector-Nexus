package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Maps the running preview's original lines to the edited buffer. All public-facing lines start at 1. */
final class VnsLineMap {
  private final List<Edit> edits = new ArrayList<>();
  private boolean modified;

  void applied() {
    edits.clear();
    modified = false;
  }

  boolean modified() { return modified; }

  int editorLine(int compiledLine) {
    int line = compiledLine;
    for (Edit edit : edits) {
      if (line <= 0) break;
      line = edit.map(line);
    }
    return line;
  }

  /**
   * RichTextFX supplies the exact changed range. Using it keeps identical dialogue lines distinct.
   * Text-only changes never add to the map. Whole-buffer reloads retain the common outer lines.
   */
  void change(int line, int column, String removed, String inserted,
              TreeSet<Integer> stops, TreeSet<Integer> bookmarks) {
    if (removed.equals(inserted)) return;
    modified = true;
    if (removed.indexOf('\n') < 0 && inserted.indexOf('\n') < 0) return;
    int common = 0;
    int lineStart = 0;
    while (common < removed.length() && common < inserted.length()
        && removed.charAt(common) == inserted.charAt(common)) {
      if (removed.charAt(common++) == '\n') {
        line++;
        lineStart = common;
        column = 0;
      } else column++;
    }
    // A shared speaker prefix on the first differing line can belong to an inserted line.
    // Prefer a complete matching suffix before deciding that this was a mid-line split.
    if (lineStart > 0 && common > lineStart) {
      common = lineStart;
      column = 0;
    }
    int oldEnd = removed.length();
    int newEnd = inserted.length();
    while (oldEnd > common && newEnd > common
        && removed.charAt(oldEnd - 1) == inserted.charAt(newEnd - 1)) {
      oldEnd--;
      newEnd--;
    }
    int lost = breaks(removed, common, oldEnd);
    int added = breaks(inserted, common, newEnd);
    if (lost == added) return;
    // A split inside a line keeps its marker on the first half. At column zero it follows the text.
    int start = column == 0 ? line : line + 1;
    Edit edit = new Edit(start, lost, added);
    edits.add(edit);
    edit.move(stops, 0);
    edit.move(bookmarks, 1); // CodeArea's bookmark paragraphs are zero-based.
  }

  private static int breaks(String s, int from, int end) {
    int count = 0;
    for (int i = from; i < end; i++) if (s.charAt(i) == '\n') count++;
    return count;
  }

  private record Edit(int start, int lost, int added) {
    int map(int line) {
      if (line < start) return line;
      if (line < start + lost) return -1;
      return line + added - lost;
    }

    void move(TreeSet<Integer> marks, int offset) {
      if (marks.isEmpty()) return;
      var old = new ArrayList<>(marks);
      marks.clear();
      for (int m : old) {
        int line = map(m + offset);
        if (line > 0) marks.add(line - offset);
      }
    }
  }
}
