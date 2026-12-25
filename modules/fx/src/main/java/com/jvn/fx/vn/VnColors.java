package com.jvn.fx.vn;

import com.jvn.core.diagnostics.WarnOnce;
import java.util.Locale;
import javafx.scene.paint.Color;
import javafx.scene.text.FontWeight;

/** Parsing of colours and font weights, shared by the visual novel and menu renderers. */
public final class VnColors {
  private VnColors() {}

  public static FontWeight parseFontWeight(String raw, FontWeight fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return FontWeight.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      WarnOnce.invalid("A font weight", raw, fallback);
      return fallback;
    }
  }

  static Color parseColor(String raw, Color fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Color.web(raw.trim());
    } catch (IllegalArgumentException e) {
      WarnOnce.invalid("A colour", raw, fallback);
      return fallback;
    }
  }
}
