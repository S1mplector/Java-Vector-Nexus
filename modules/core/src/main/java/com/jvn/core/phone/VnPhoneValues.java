package com.jvn.core.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parses values shared by phone commands and phone property files. */
final class VnPhoneValues {
  private VnPhoneValues() {}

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

  static int parseInt(String token, int fallback) {
    if (token == null || token.isBlank()) return fallback;
    try {
      return Integer.parseInt(token.trim());
    } catch (NumberFormatException ignored) {
      // reason: malformed numeric text input; caller uses fallback value
      return fallback;
    }
  }

  static boolean parseBoolean(String token, boolean fallback) {
    if (token == null || token.isBlank()) return fallback;
    return switch (token.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "on" -> true;
      case "false", "0", "no", "off" -> false;
      default -> fallback;
    };
  }
}
