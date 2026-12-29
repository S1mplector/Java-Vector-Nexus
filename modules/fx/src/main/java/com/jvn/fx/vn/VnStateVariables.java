package com.jvn.fx.vn;

import com.jvn.core.vn.VnAudioVisualizerConfig;
import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.vn.VnState;

/**
 * Reads optional display settings from story variables. Scripts can set a variable to a number, a boolean or a
 * text, so each method accepts all forms that make sense. A result of {@code null} means that the variable is
 * missing or invalid, and the caller uses its default.
 */
final class VnStateVariables {
  private VnStateVariables() {}

  /**
   * Reads a number. A text is parsed; if that fails, a warning is logged.
   *
   * @param state current state, or {@code null}
   * @param key name of the variable
   * @return the number, which may be infinite or NaN, or {@code null}
   */
  static Double readDoubleVariable(VnState state, String key) {
    if (state == null || key == null || key.isBlank()) return null;
    Object value = state.getVariables().get(key);
    if (value == null) return null;
    if (value instanceof Number n) return n.doubleValue();
    if (value instanceof String s) {
      try {
        return Double.parseDouble(s.trim());
      } catch (NumberFormatException e) {
        WarnOnce.invalid(key, s, "the default");
        return null;
      }
    }
    return null;
  }

  /**
   * Reads a text. Other values are converted to text.
   *
   * @param state current state, or {@code null}
   * @param key name of the variable
   * @return the trimmed text, or {@code null} if it is missing or blank
   */
  static String readStringVariable(VnState state, String key) {
    if (state == null || key == null || key.isBlank()) return null;
    Object value = state.getVariables().get(key);
    if (value == null) return null;
    String text = value.toString().trim();
    return text.isEmpty() ? null : text;
  }

  /**
   * Reads a switch. Numbers other than 0 are {@code true}. For texts, {@link VnAudioVisualizerConfig#isTruthy}
   * decides.
   *
   * @param state current state, or {@code null}
   * @param key name of the variable
   * @return the value, or {@code null} if it is missing, blank or of another type
   */
  static Boolean readBooleanVariable(VnState state, String key) {
    if (state == null || key == null || key.isBlank()) return null;
    Object value = state.getVariables().get(key);
    if (value == null) return null;
    if (value instanceof Boolean b) return b;
    if (value instanceof Number n) return n.doubleValue() != 0.0;
    if (value instanceof String s) {
      String text = s.trim();
      if (text.isEmpty()) return null;
      return VnAudioVisualizerConfig.isTruthy(text);
    }
    return null;
  }
}
