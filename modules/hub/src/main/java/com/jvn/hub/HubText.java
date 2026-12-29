package com.jvn.hub;

/**
 * Shortening and fallbacks for messages shown in the Hub.
 *
 * <p>Output of Git and Gradle can be much longer than a dialog or the status line. {@link #compactForDialog}
 * keeps several lines and {@link #compactMessage} makes one short line. None of the methods returns
 * {@code null} unless a {@code null} fallback was given.
 */
final class HubText {
  private HubText() {}

  /** Reads a whole number, with negative ones raised to 0. Returns the fallback for other text. */
  static int parseNonNegativeInt(String value, int fallback) {
    try {
      return Math.max(0, Integer.parseInt(value == null ? "" : value.strip()));
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  /** Cuts Git output to 1,800 characters. */
  static String compactForDialog(String text) {
    if (text == null || text.isBlank()) return "(no Git output captured)";
    String trimmed = text.strip();
    int limit = 1800;
    if (trimmed.length() <= limit) return trimmed;
    return trimmed.substring(0, limit) + "\n... output truncated ...";
  }

  /** Returns an error's message, or its class name if it has none. */
  static String exceptionMessage(Throwable ex) {
    if (ex == null) return "Unknown failure";
    String message = ex.getMessage();
    return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
  }

  /** Puts a message on one line of at most 96 characters, without the {@code [hub]} prefix. */
  static String compactMessage(String text) {
    if (text == null) return "";
    String compact = text.replaceAll("\\s+", " ").trim();
    if (compact.startsWith("[hub] ")) compact = compact.substring(6);
    if (compact.length() > 96) {
      compact = compact.substring(0, 93) + "...";
    }
    return compact;
  }

  /** Returns the trimmed value, or the fallback if it is blank. */
  static String firstNonBlank(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }
}
