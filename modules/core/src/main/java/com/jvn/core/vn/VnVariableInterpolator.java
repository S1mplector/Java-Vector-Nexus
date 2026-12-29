package com.jvn.core.vn;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills in variables such as <code>${gold}</code> in a text. {@link VnTextFormatter} also supports plurals and
 * similar blocks; this class is for texts that only need variables.
 *
 * <p>Names may contain letters, digits, dots, hyphens and underscores. Missing variables give an empty text.
 */
public final class VnVariableInterpolator {
  private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_.-]+)\\}");

  private VnVariableInterpolator() {
  }

  /**
   * Replaces the variables in a text. The text is gone through only once, so a value that contains
   * <code>${...}</code> itself is shown as it is.
   *
   * @param template text to fill in; {@code null} gives an empty text
   * @param variables values by name; {@code null} means none
   */
  public static String interpolate(String template, Map<String, ?> variables) {
    if (template == null) return "";
    if (template.isEmpty()) return template;
    if (variables == null || variables.isEmpty()) {
      return PLACEHOLDER.matcher(template).replaceAll("");
    }

    Matcher matcher = PLACEHOLDER.matcher(template);
    StringBuffer out = new StringBuffer();
    while (matcher.find()) {
      String key = matcher.group(1);
      Object value = variables.get(key);
      String replacement = value == null ? "" : String.valueOf(value);
      matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
    }
    matcher.appendTail(out);
    return out.toString();
  }
}
