package com.jvn.core.config;

import java.util.Locale;
import java.util.Set;

/** Wording shared by the loaders that report problems in config files. */
public final class ConfigDiagnostics {
  private ConfigDiagnostics() {}

  /**
   * Suggests a correction for a misspelled key.
   *
   * @return text such as {@code " (did you mean 'lineHeight'?)"}, or an empty string if no candidate is
   *     within two edits
   */
  public static String closestKeyHint(String key, Set<String> candidates) {
    if (key == null || key.isBlank() || candidates == null || candidates.isEmpty()) return "";
    String source = key.trim().toLowerCase(Locale.ROOT);
    String best = null;
    int bestDistance = Integer.MAX_VALUE;
    for (String candidate : candidates) {
      if (candidate == null || candidate.isBlank()) continue;
      int distance = levenshteinDistance(source, candidate.toLowerCase(Locale.ROOT));
      if (distance < bestDistance) {
        bestDistance = distance;
        best = candidate;
      }
    }
    if (best == null || bestDistance > 2) return "";
    return " (did you mean '" + best + "'?)";
  }

  /**
   * Returns the number of single-character edits that turn one string into the other. Case matters. With a
   * {@code null} argument it is {@link Integer#MAX_VALUE}.
   */
  public static int levenshteinDistance(String a, String b) {
    if (a == null || b == null) return Integer.MAX_VALUE;
    int[][] dp = new int[a.length() + 1][b.length() + 1];
    for (int i = 0; i <= a.length(); i++) dp[i][0] = i;
    for (int j = 0; j <= b.length(); j++) dp[0][j] = j;
    for (int i = 1; i <= a.length(); i++) {
      for (int j = 1; j <= b.length(); j++) {
        int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
        int deletion = dp[i - 1][j] + 1;
        int insertion = dp[i][j - 1] + 1;
        int substitution = dp[i - 1][j - 1] + cost;
        dp[i][j] = Math.min(Math.min(deletion, insertion), substitution);
      }
    }
    return dp[a.length()][b.length()];
  }

  /** Returns an exception's class name and message on one line, for messages to authors. */
  public static String simplify(Exception ex) {
    if (ex == null) return "unknown error";
    String message = ex.getMessage();
    if (message == null || message.isBlank()) return ex.getClass().getSimpleName();
    return ex.getClass().getSimpleName() + ": " + message;
  }
}
