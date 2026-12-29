package com.jvn.editor.ui.build;

import java.util.ArrayList;
import java.util.List;

/** Creates parts of file names and commands for building a game. */
public class BuildCliFormatter {

  /**
   * Returns a text that is safe in a file name. Other characters than unaccented letters, digits, dots, hyphens
   * and underscores become hyphens. Punctuation at both ends is removed.
   *
   * @param value the text; a blank one, or one without a usable character, becomes {@code jvn-game}
   */
  public static String safeToken(String value) {
    String sanitized = (value == null ? "" : value.trim())
        .replaceAll("[^A-Za-z0-9._-]+", "-")
        .replaceAll("^[._-]+|[._-]+$", "");
    return sanitized.isBlank() ? "jvn-game" : sanitized;
  }

  /**
   * Returns a version of exactly three numbers for installers. Missing numbers become 0, and a 0 at the
   * beginning becomes 1, so {@code 0.5-beta} gives {@code 1.5.0}.
   */
  public static String safeNativeVersionToken(String value) {
    java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d+").matcher(value == null ? "" : value);
    List<String> parts = new ArrayList<>();
    while (matcher.find() && parts.size() < 3) {
      parts.add(matcher.group());
    }
    while (parts.size() < 3) {
      parts.add("0");
    }
    if (parts.isEmpty() || "0".equals(parts.get(0))) {
      parts.set(0, "1");
    }
    return String.join(".", parts);
  }

  /** Returns a text in quotes for a Unix shell, if it needs any. A blank one becomes a pair of quotes. */
  public static String shellQuote(String value) {
    if (value == null || value.isBlank()) return "''";
    if (value.matches("[A-Za-z0-9_./:=@-]+")) return value;
    return "'" + value.replace("'", "'\"'\"'") + "'";
  }

  /**
   * Returns the command that runs a Gradle task from a terminal.
   *
   * @param taskName the task; a blank one is left out
   * @param args options; blank ones are left out, and {@code null} means none
   */
  public static String buildCliCommand(String taskName, List<String> args) {
    StringBuilder cmd = new StringBuilder("./jvnw gradle");
    if (taskName != null && !taskName.isBlank()) {
      cmd.append(' ').append(shellQuote(taskName));
    }
    if (args != null) {
      for (String arg : args) {
        if (arg != null && !arg.isBlank()) {
          cmd.append(' ').append(shellQuote(arg));
        }
      }
    }
    return cmd.toString();
  }
}
