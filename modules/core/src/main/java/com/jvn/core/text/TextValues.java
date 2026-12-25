package com.jvn.core.text;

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
}
