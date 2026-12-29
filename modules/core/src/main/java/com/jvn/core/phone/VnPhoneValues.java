package com.jvn.core.phone;

import java.util.ArrayList;
import java.util.List;

/** Parses values shared by phone commands and phone property files. */
final class VnPhoneValues {
  private VnPhoneValues() {}

  /** Splits a text at {@code |}. The parts are trimmed and empty ones are left out. Never returns {@code null}. */
  static List<String> splitPipe(String raw) {
    List<String> values = new ArrayList<>();
    if (raw == null || raw.isBlank()) return values;
    for (String token : raw.split("\\|")) {
      String normalized = token == null ? null : token.trim();
      if (normalized != null && !normalized.isEmpty()) {
        values.add(normalized);
      }
    }
    return values;
  }

  /** Reads a whole number. Returns the fallback for blank or malformed text. */
  static int parseInt(String token, int fallback) {
    if (token == null || token.isBlank()) return fallback;
    try {
      return Integer.parseInt(token.trim());
    } catch (NumberFormatException ignored) {
      // reason: malformed numeric text input; caller uses fallback value
      return fallback;
    }
  }
}
