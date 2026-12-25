package com.jvn.fx.vn;

import com.jvn.core.vn.VnAudioVisualizerConfig;
import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.vn.VnState;

/** Reads optional display settings from story variables; missing or invalid values are null. */
final class VnStateVariables {
  private VnStateVariables() {}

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

  static String readStringVariable(VnState state, String key) {
    if (state == null || key == null || key.isBlank()) return null;
    Object value = state.getVariables().get(key);
    if (value == null) return null;
    String text = value.toString().trim();
    return text.isEmpty() ? null : text;
  }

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
