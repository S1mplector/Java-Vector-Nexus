package com.jvn.editor.ui;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.fxmisc.richtext.CodeArea;

/**
 * Typing aids for code editors: closing brackets and quotes, and indenting new lines. Everything that belongs
 * together is inserted with one edit, so that a single undo removes it and restores text that was selected.
 */
final class CodeEditingKeys {
  /**
   * Adds the typing aids to an editor. They do nothing while it is read-only, and can't be removed again.
   *
   * <p>Typing an opening character adds the closing one behind the caret, or puts both around the selected
   * text. Typing a closing character that is already there moves the caret over it. Within a quoted text, no
   * pairs are added.
   *
   * <p>With {@code indentBlocks}, Enter keeps the indentation of the line. After an opening brace, the new line
   * is indented by two more spaces, and a closing brace directly behind the caret moves to a line of its own.
   *
   * @param pairs opening and closing characters in turn, such as <code>{}()</code>
   * @param indentBlocks whether Enter indents the new line
   */
  static void install(CodeArea area, String pairs, boolean indentBlocks) {
    area.addEventFilter(KeyEvent.KEY_TYPED, event -> {
      String typed = event.getCharacter();
      if (event.isConsumed() || !area.isEditable() || event.isShortcutDown() || event.isAltDown() || typed.length() != 1) return;
      char c = typed.charAt(0);
      int index = pairs.indexOf(c);
      if (index < 0) return;
      int start = area.getSelection().getStart();
      int end = area.getSelection().getEnd();
      String text = area.getText();
      if (c == '"' && escaped(text, start)) return;
      if (start == end && end < text.length() && text.charAt(end) == c && (index % 2 == 1 || c == '"')) {
        area.moveTo(end + 1);
      } else if (index % 2 == 0) {
        if (start == end && CodeAutoCompleter.openQuote(text, start) >= 0) return;
        char closer = pairs.charAt(index + 1);
        if (start == end && end < text.length() && text.charAt(end) == closer) return;
        String selected = area.getSelectedText();
        area.replaceText(start, end, c + selected + closer);
        area.selectRange(start + 1, start + 1 + selected.length());
      } else return;
      event.consume();
    });
    if (!indentBlocks) return;
    area.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
      if (event.isConsumed() || !area.isEditable() || event.getCode() != KeyCode.ENTER || event.isShortcutDown()
          || event.isAltDown() || area.getSelection().getLength() != 0) return;
      int caret = area.getCaretPosition();
      String text = area.getText();
      String before = text.substring(text.lastIndexOf('\n', caret - 1) + 1, caret);
      String indent = before.substring(0, before.length() - before.stripLeading().length());
      boolean block = before.stripTrailing().endsWith("{") && CodeAutoCompleter.openQuote(text, caret) < 0;
      String inner = "\n" + indent + (block ? "  " : "");
      boolean betweenBraces = block && caret < text.length() && text.charAt(caret) == '}';
      area.insertText(caret, inner + (betweenBraces ? "\n" + indent : ""));
      area.moveTo(caret + inner.length());
      event.consume();
    });
  }

  /** Returns whether the character at an offset is escaped, which an odd number of backslashes before it means. */
  private static boolean escaped(String text, int offset) {
    int start = offset;
    while (start > 0 && text.charAt(start - 1) == '\\') start--;
    return (offset - start) % 2 == 1;
  }
}
