package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits the arguments of a script command, such as {@code hero "Hello there" fast}, into single texts.
 *
 * <p>Whitespace separates arguments. Double quotes keep text with spaces together, and they may also stand in
 * the middle of an argument, so {@code title="My game"} is one argument. A backslash takes the next character
 * literally, inside and outside quotes, which allows quotes, spaces and backslashes in an argument.
 */
public final class VnArgTokenizer {
  private VnArgTokenizer() {
  }

  /**
   * Splits arguments at whitespace outside quotes. Quotes and escaping backslashes are removed, and a quote
   * that isn't closed extends to the end. Empty quoted arguments are dropped, so {@code ""} can't be used to
   * pass an empty text.
   *
   * @param input the arguments; may be {@code null}
   * @return the arguments in a new list; empty for blank input
   */
  public static List<String> tokenize(String input) {
    List<String> out = new ArrayList<>();
    if (input == null || input.isBlank()) return out;

    StringBuilder current = new StringBuilder();
    boolean inQuotes = false;
    boolean escaping = false;

    for (int i = 0; i < input.length(); i++) {
      char c = input.charAt(i);
      if (escaping) {
        current.append(c);
        escaping = false;
        continue;
      }
      if (c == '\\') {
        escaping = true;
        continue;
      }
      if (inQuotes) {
        if (c == '"') {
          inQuotes = false;
        } else {
          current.append(c);
        }
        continue;
      }
      if (c == '"') {
        inQuotes = true;
        continue;
      }
      if (Character.isWhitespace(c)) {
        if (current.length() > 0) {
          out.add(current.toString());
          current.setLength(0);
        }
        continue;
      }
      current.append(c);
    }

    if (escaping) current.append('\\');
    if (current.length() > 0) out.add(current.toString());
    return out;
  }

  /** Splits arguments like {@link #tokenize}, but returns an array. */
  public static String[] tokenizeToArray(String input) {
    List<String> tokens = tokenize(input);
    return tokens.toArray(new String[0]);
  }
}
