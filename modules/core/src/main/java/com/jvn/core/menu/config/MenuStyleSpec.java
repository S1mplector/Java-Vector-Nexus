package com.jvn.core.menu.config;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;

/**
 * How a menu and its items look. Every value except the id may be {@code null}, which leaves it to the
 * engine's theme. Colors are written as in CSS, font sizes, shadow offsets and paddings are in pixels, and
 * opacities go from 0 to 1. Prefixes are put in front of an item's label.
 */
public record MenuStyleSpec(
    String id,
    // --- Item text colors ---
    String itemColor,
    String itemSelectedColor,
    String itemHoverColor,
    String itemDisabledColor,
    // --- Item prefixes ---
    String itemPrefix,
    String itemSelectedPrefix,
    String itemDisabledPrefix,
    // --- Item font ---
    String itemFontFamily,
    String itemFontWeight,
    Integer itemFontSize,
    // --- Item text effects ---
    String itemShadowColor,
    Double itemShadowOffsetX,
    Double itemShadowOffsetY,
    Double itemOpacity,
    // --- Button skins ---
    String buttonAssetPath,
    String buttonSelectedAssetPath,
    String buttonHoverAssetPath,
    String buttonDisabledAssetPath,
    Double buttonTextPaddingX,
    Double buttonTextPaddingY,
    // --- Title styling ---
    String titleColor,
    String titleFontFamily,
    String titleFontWeight,
    Integer titleFontSize,
    String titleShadowColor,
    // --- Hints styling ---
    String hintsColor,
    String hintsFontFamily,
    String hintsFontWeight,
    Integer hintsFontSize,
    // --- Background ---
    String backgroundAssetPath,
    String backgroundColor,
    Double backgroundOpacity
) {
  /**
   * Turns blank texts, non-finite numbers and font sizes below 1 into {@code null}, and limits opacities to 0
   * through 1.
   */
  public MenuStyleSpec {
    id = TextValues.trimOr(id, "default");
    itemColor = TextValues.trimOr(itemColor, null);
    itemSelectedColor = TextValues.trimOr(itemSelectedColor, null);
    itemHoverColor = TextValues.trimOr(itemHoverColor, null);
    itemDisabledColor = TextValues.trimOr(itemDisabledColor, null);
    itemPrefix = normalizePrefix(itemPrefix, null);
    itemSelectedPrefix = normalizePrefix(itemSelectedPrefix, null);
    itemDisabledPrefix = normalizePrefix(itemDisabledPrefix, null);
    itemFontFamily = TextValues.trimOr(itemFontFamily, null);
    itemFontWeight = TextValues.trimOr(itemFontWeight, null);
    if (itemFontSize != null && itemFontSize <= 0) itemFontSize = null;
    itemShadowColor = TextValues.trimOr(itemShadowColor, null);
    if (itemShadowOffsetX != null && !Double.isFinite(itemShadowOffsetX)) itemShadowOffsetX = null;
    if (itemShadowOffsetY != null && !Double.isFinite(itemShadowOffsetY)) itemShadowOffsetY = null;
    if (itemOpacity != null) itemOpacity = Scalars.clamp(itemOpacity, 0.0, 1.0);
    buttonAssetPath = TextValues.trimOr(buttonAssetPath, null);
    buttonSelectedAssetPath = TextValues.trimOr(buttonSelectedAssetPath, null);
    buttonHoverAssetPath = TextValues.trimOr(buttonHoverAssetPath, null);
    buttonDisabledAssetPath = TextValues.trimOr(buttonDisabledAssetPath, null);
    if (buttonTextPaddingX != null && !Double.isFinite(buttonTextPaddingX)) buttonTextPaddingX = null;
    if (buttonTextPaddingY != null && !Double.isFinite(buttonTextPaddingY)) buttonTextPaddingY = null;
    titleColor = TextValues.trimOr(titleColor, null);
    titleFontFamily = TextValues.trimOr(titleFontFamily, null);
    titleFontWeight = TextValues.trimOr(titleFontWeight, null);
    if (titleFontSize != null && titleFontSize <= 0) titleFontSize = null;
    titleShadowColor = TextValues.trimOr(titleShadowColor, null);
    hintsColor = TextValues.trimOr(hintsColor, null);
    hintsFontFamily = TextValues.trimOr(hintsFontFamily, null);
    hintsFontWeight = TextValues.trimOr(hintsFontWeight, null);
    if (hintsFontSize != null && hintsFontSize <= 0) hintsFontSize = null;
    backgroundAssetPath = TextValues.trimOr(backgroundAssetPath, null);
    backgroundColor = TextValues.trimOr(backgroundColor, null);
    if (backgroundOpacity != null) backgroundOpacity = Scalars.clamp(backgroundOpacity, 0.0, 1.0);
  }

  private static String normalizePrefix(String v, String def) {
    if (v == null) return def;
    return v.trim();
  }
}
