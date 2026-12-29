package com.jvn.fx.vn;

import com.jvn.core.diagnostics.WarnOnce;
import java.util.Locale;
import javafx.scene.paint.Color;
import javafx.scene.text.FontWeight;

/**
 * Parsing of colors and font weights, shared by the visual novel and menu renderers. A mistake in a style must
 * not stop the game, so invalid values give a fallback and a warning in the log. The warning appears once and
 * not on every frame.
 */
public final class VnColors {
  private VnColors() {}

  /**
   * Reads a font weight such as {@code bold} or {@code semi_bold}. Case doesn't matter.
   *
   * @param raw name of the weight; {@code null} or blank gives the fallback without a warning
   * @param fallback result for a missing or unknown name
   * @return the font weight
   */
  public static FontWeight parseFontWeight(String raw, FontWeight fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return FontWeight.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      WarnOnce.invalid("A font weight", raw, fallback);
      return fallback;
    }
  }

  /**
   * Reads a color in any form that {@link Color#web(String)} accepts, such as {@code #RRGGBB},
   * {@code #RRGGBBAA} or a name. Menus read 8 digits in another order, see {@code MenuColors}.
   *
   * @param raw text of the color; {@code null} or blank gives the fallback without a warning
   * @param fallback result for a missing or invalid color
   */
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
