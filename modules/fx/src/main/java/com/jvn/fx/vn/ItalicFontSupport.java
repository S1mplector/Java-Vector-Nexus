package com.jvn.fx.vn;

import java.util.Locale;

import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;

/**
 * Resolves native italic faces and identifies fonts that need a synthetic slant. Many fonts have no italic
 * face. JavaFX then silently returns an upright face or one of another family, so the result has to be checked.
 */
final class ItalicFontSupport {
  /** Horizontal shear that slants upright letters to the right. */
  static final double SYNTHETIC_SHEAR = -0.22;

  private ItalicFontSupport() {}

  /**
   * Finds the italic face of a font.
   *
   * @param baseFont upright font, whose family and size are kept
   * @param weight weight of the italic face, or {@code null} for normal
   * @return the font to draw with, and whether the letters have to be slanted
   */
  static ResolvedItalic resolve(Font baseFont, FontWeight weight) {
    Font italicFont = Font.font(
        baseFont.getFamily(),
        weight == null ? FontWeight.NORMAL : weight,
        FontPosture.ITALIC,
        baseFont.getSize()
    );
    return resolve(baseFont, italicFont);
  }

  /**
   * Decides whether an italic face can be used. It must really be italic and belong to the same family.
   *
   * @param baseFont upright font, which is returned if the other one can't be used
   * @param italicFont what JavaFX found for the italic face
   */
  static ResolvedItalic resolve(Font baseFont, Font italicFont) {
    if (hasNativeItalicPosture(italicFont)
        && italicFont.getFamily().equalsIgnoreCase(baseFont.getFamily())) {
      return new ResolvedItalic(italicFont, false);
    }
    return new ResolvedItalic(baseFont, true);
  }

  /** Returns whether the name of a font's style says that it is italic or oblique. */
  static boolean hasNativeItalicPosture(Font font) {
    if (font == null || font.getStyle() == null) return false;
    String style = font.getStyle().toLowerCase(Locale.ROOT);
    return style.contains("italic") || style.contains("oblique");
  }

  /**
   * Result of the search for an italic face.
   *
   * @param font font to draw with
   * @param synthetic whether the font is upright, so that the letters must be slanted by
   *     {@link #SYNTHETIC_SHEAR}
   */
  record ResolvedItalic(Font font, boolean synthetic) {}
}
