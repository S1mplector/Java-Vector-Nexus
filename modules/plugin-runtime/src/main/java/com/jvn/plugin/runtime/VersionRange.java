package com.jvn.plugin.runtime;

/**
 * Decides whether a version is within a range such as {@code >=1.2.0 <2.0.0}, {@code ^1.4} or {@code 1.x}.
 *
 * <p>Only the first three numbers of a version count. A leading {@code v} and everything after {@code -} or
 * {@code +} are ignored, so {@code 1.2.0-beta} equals {@code 1.2.0}. It is used for the plugin API and for
 * dependencies between plugins.
 */
final class VersionRange {
  private VersionRange() {}

  /**
   * Returns whether a version is within a range. The range can have several conditions with spaces between
   * them, which must all be met:
   * <ul>
   * <li>{@code 1.2.0} or {@code =1.2.0}: exactly this version
   * <li>{@code >=}, {@code <=}, {@code >} and {@code <}: compared with the version
   * <li>{@code 1.x} or {@code 1.2.*}: the same first one or two numbers
   * <li>{@code ^1.2.0}: at least this version with the same first number; before 1.0, the first number that
   * isn't 0 must be the same
   * </ul>
   *
   * <p>There must be no space after an operator. A missing or blank range and {@code *} accept everything.
   *
   * @throws IllegalArgumentException if the range or the version can't be read
   */
  static boolean accepts(String range, String version) {
    if (range == null || range.isBlank() || "*".equals(range.trim())) return true;
    int[] actual = parse(version);
    for (String clause : range.trim().split("\\s+")) {
      if (clause.endsWith(".x") || clause.endsWith(".*")) {
        String prefix = clause.substring(0, clause.length() - 2);
        int[] expected = parse(prefix);
        int specifiedParts = prefix.split("\\.").length;
        if (actual[0] != expected[0] || (specifiedParts > 1 && actual[1] != expected[1])) return false;
      } else if (clause.startsWith("^")) {
        int[] expected = parse(clause.substring(1));
        if (compare(actual, expected) < 0 || actual[0] != expected[0]) return false;
        // Before 1.0, the first non-zero component defines compatibility.
        String core = clause.substring(1).replaceFirst("^[vV]", "").split("[-+]", 2)[0];
        int specifiedParts = core.split("\\.").length;
        if (expected[0] == 0 && specifiedParts > 1 && actual[1] != expected[1]) return false;
        if (expected[0] == 0 && expected[1] == 0 && specifiedParts > 2 && actual[2] != expected[2]) return false;
      } else {
        String operator = clause.startsWith(">=") || clause.startsWith("<=") ? clause.substring(0, 2)
            : clause.startsWith(">") || clause.startsWith("<") || clause.startsWith("=") ? clause.substring(0, 1) : "=";
        int[] expected = parse(clause.substring(operator.equals("=") && !clause.startsWith("=") ? 0 : operator.length()));
        int comparison = compare(actual, expected);
        if ((">=".equals(operator) && comparison < 0) || ("<=".equals(operator) && comparison > 0)
            || (">".equals(operator) && comparison <= 0) || ("<".equals(operator) && comparison >= 0)
            || ("=".equals(operator) && comparison != 0)) return false;
      }
    }
    return true;
  }

  /**
   * Reads the three numbers of a version. Missing ones are 0, and any after the third are ignored.
   *
   * @throws IllegalArgumentException if there is no first number or a part isn't a number
   */
  private static int[] parse(String value) {
    String clean = value == null ? "" : value.trim().replaceFirst("^[vV]", "").split("[-+]", 2)[0];
    String[] parts = clean.split("\\.");
    if (parts.length == 0 || parts[0].isBlank()) throw new IllegalArgumentException("Invalid version: " + value);
    int[] parsed = new int[] {0, 0, 0};
    for (int i = 0; i < Math.min(3, parts.length); i++) parsed[i] = Integer.parseInt(parts[i]);
    return parsed;
  }

  /**
   * Compares two versions number by number. The result is negative if the left one is older, and 0 if they are
   * equal.
   */
  private static int compare(int[] left, int[] right) {
    for (int i = 0; i < 3; i++) {
      int comparison = Integer.compare(left[i], right[i]);
      if (comparison != 0) return comparison;
    }
    return 0;
  }
}
