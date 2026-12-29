package com.jvn.core.text;

import java.util.Locale;

/** Chooses and parses text values shared by the engine, renderers and editor. */
public final class TextValues {
  private TextValues() {}

  /** Returns the first value that is not blank, unchanged, or null when there is none. */
  public static String firstNonBlank(String... values) {
    if (values == null) return null;
    for (String value : values) {
      if (value != null && !value.isBlank()) return value;
    }
    return null;
  }

  /** Returns the first value that is not blank, unchanged, or an empty string when there is none. */
  public static String firstNonBlankOrEmpty(String... values) {
    String value = firstNonBlank(values);
    return value == null ? "" : value;
  }

  /** Returns the first value that is not blank, trimmed, or an empty string when there is none. */
  public static String firstNonBlankTrimmed(String... values) {
    return firstNonBlankOrEmpty(values).trim();
  }

  /** Returns the trimmed value, or the fallback when it is null or empty after trimming. */
  public static String trimOr(String value, String fallback) {
    if (value == null) return fallback;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? fallback : trimmed;
  }

  /** Returns the trimmed value, or null when it is null or empty after trimming. */
  public static String trimToNull(String value) {
    return trimOr(value, null);
  }

  /** Returns the trimmed value in lower case, or an empty string for null. */
  public static String trimmedLowerCase(String value) {
    return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
  }

  /** Parses true/false, yes/no, on/off or 1/0. Returns the fallback for missing or other text. */
  public static boolean parseBoolean(String raw, boolean fallback) {
    return switch (trimmedLowerCase(raw)) {
      case "true", "1", "yes", "on" -> true;
      case "false", "0", "no", "off" -> false;
      default -> fallback;
    };
  }

  /** Parses a number, including NaN and infinities. Returns the fallback for missing or invalid text. */
  public static double parseDouble(String raw, double fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Double.parseDouble(raw.trim());
    } catch (NumberFormatException ignored) {
      // reason: malformed numeric text input; caller uses fallback value
      return fallback;
    }
  }

  /** Parses a number, returning the fallback for missing, invalid, NaN or infinite text. */
  public static double parseFiniteDouble(String raw, double fallback) {
    double value = parseDouble(raw, fallback);
    return Double.isFinite(value) ? value : fallback;
  }

  /** Puts the first letter of each word in upper case and keeps everything else, including the spaces. */
  public static String capitalizeWords(String text) {
    StringBuilder out = new StringBuilder(text.length());
    boolean startsWord = true;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      out.append(startsWord ? Character.toUpperCase(c) : c);
      startsWord = Character.isWhitespace(c);
    }
    return out.toString();
  }

  /**
   * Resolves the escapes {@code \n}, {@code \r}, {@code \t}, {@code \"} and {@code \\} of a quoted text. Before any other
   * character the backslash is dropped, and one at the very end is kept. {@code null} gives an empty text.
   */
  public static String unescapeQuoted(String text) {
    if (text == null) return "";
    if (text.indexOf('\\') < 0) return text;
    StringBuilder out = new StringBuilder(text.length());
    boolean escaped = false;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (escaped) {
        out.append(switch (c) {
          case 'n' -> '\n';
          case 'r' -> '\r';
          case 't' -> '\t';
          default -> c;
        });
        escaped = false;
      } else if (c == '\\') {
        escaped = true;
      } else {
        out.append(c);
      }
    }
    if (escaped) out.append('\\');
    return out.toString();
  }
}
