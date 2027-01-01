package com.jvn.editor.ui;

import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnScene;
import java.util.Map;
import java.util.TreeMap;

/** Snapshot of an editable value at one preview stop. Never writes to the persistent store. */
record VnsVariableEdit(VnNode node, String name, Object original) {
  static Map<String, VnsVariableEdit> capture(VnScene scene) {
    var edits = new TreeMap<String, VnsVariableEdit>();
    if (scene == null || !scene.isPausedAtBreakpoint()) return edits;
    var state = scene.getState();
    state.getVariables().forEach((key, value) -> {
      if (key == null || key.isBlank() || key.startsWith("persistent.") || key.startsWith("ui.")
          || key.equals("stage.activePreset") || key.equals("screen.return")) return;
      if (value instanceof String || value instanceof Boolean || value instanceof Integer
          || value instanceof Long || value instanceof Double || value instanceof Float
          || value instanceof Short || value instanceof Byte) {
        edits.put(key, new VnsVariableEdit(state.getCurrentNode(), key, value));
      }
    });
    return edits;
  }

  Object parse(String text) {
    if (original instanceof String) return text;
    String input = text.strip();
    if (original instanceof Boolean) {
      if ("true".equalsIgnoreCase(input)) return true;
      if ("false".equalsIgnoreCase(input)) return false;
      throw new IllegalArgumentException("Enter true or false.");
    }
    try {
      if (original instanceof Integer) return Integer.valueOf(input);
      if (original instanceof Long) return Long.valueOf(input);
      if (original instanceof Short) return Short.valueOf(input);
      if (original instanceof Byte) return Byte.valueOf(input);
      if (original instanceof Double) {
        double number = Double.parseDouble(input);
        if (Double.isFinite(number)) return number;
      }
      if (original instanceof Float) {
        float number = Float.parseFloat(input);
        if (Float.isFinite(number)) return number;
      }
    } catch (NumberFormatException invalid) {
      // Report the required type below, without echoing arbitrary input.
    }
    throw new IllegalArgumentException((original instanceof Double || original instanceof Float)
        ? "Enter a finite number, such as 0.5." : "Enter a whole number within the variable's range.");
  }

  boolean apply(VnScene scene, String text) {
    if (!scene.isPausedAtBreakpoint() || scene.getState().getCurrentNode() != node
        || !original.equals(scene.getState().getVariable(name))) {
      throw new IllegalStateException("The preview changed. Reopen the editor at a breakpoint.");
    }
    Object value = parse(text);
    if (original.equals(value)) return false;
    scene.getState().setVariable(name, value);
    return true;
  }
}
