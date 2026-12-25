package com.jvn.fx.vn;

import javafx.scene.paint.Color;

/** Colour parsing shared by the visual novel renderers. */
final class VnColors {
  private VnColors() {}

  static Color parseColor(String raw, Color fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Color.web(raw.trim());
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return fallback;
    }
  }
}
