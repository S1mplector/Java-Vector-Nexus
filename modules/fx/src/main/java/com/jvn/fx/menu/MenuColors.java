package com.jvn.fx.menu;

import com.jvn.core.diagnostics.WarnOnce;
import java.util.Locale;
import javafx.scene.paint.Color;

/**
 * Reads the colors in menu styles and themes.
 *
 * <p>{@link MenuTheme} and {@link MenuRenderer} use it for all colors that a project writes into its menu
 * files. Beware of eight-digit colors: here the first two digits are the opacity, while the story's
 * {@link com.jvn.fx.vn.VnColors} expects it at the end.
 */
final class MenuColors {
  private MenuColors() {}

  /**
   * Reads {@code #RRGGBB}, {@code #AARRGGBB}, {@code rgb(...)} or {@code rgba(...)}. The numbers in brackets go from 0 to
   * 255 if one of them is above 1, and otherwise from 0 to 1. Blank text gives the default, and so does a colour that can't
   * be read, with a warning in the log.
   */
  static Color parseColor(String raw, Color def) {
    if (raw == null || raw.isBlank()) return def;
    String t = raw.trim();
    try {
      if (t.startsWith("#")) {
        String hex = t.substring(1);
        if (hex.length() == 6) {
          int r = Integer.parseInt(hex.substring(0, 2), 16);
          int g = Integer.parseInt(hex.substring(2, 4), 16);
          int b = Integer.parseInt(hex.substring(4, 6), 16);
          return Color.rgb(r, g, b);
        }
        if (hex.length() == 8) {
          int a = Integer.parseInt(hex.substring(0, 2), 16);
          int r = Integer.parseInt(hex.substring(2, 4), 16);
          int g = Integer.parseInt(hex.substring(4, 6), 16);
          int b = Integer.parseInt(hex.substring(6, 8), 16);
          return Color.rgb(r, g, b, a / 255.0);
        }
      } else if (t.toLowerCase(Locale.ROOT).startsWith("rgb")) {
        int lp = t.indexOf('(');
        int rp = t.indexOf(')');
        if (lp >= 0 && rp > lp) {
          String[] parts = t.substring(lp + 1, rp).split(",");
          double r = Double.parseDouble(parts[0].trim());
          double g = Double.parseDouble(parts[1].trim());
          double b = Double.parseDouble(parts[2].trim());
          double a = parts.length >= 4 ? Double.parseDouble(parts[3].trim()) : 1.0;
          if (r > 1 || g > 1 || b > 1 || a > 1) {
            return Color.rgb((int) r, (int) g, (int) b, a > 1 ? (a / 255.0) : a);
          }
          return Color.color(r, g, b, a);
        }
      }
    } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
      // reason: reported below, together with colours in an unknown format
    }
    WarnOnce.invalid("A menu colour", raw, "the default colour");
    return def;
  }
}
