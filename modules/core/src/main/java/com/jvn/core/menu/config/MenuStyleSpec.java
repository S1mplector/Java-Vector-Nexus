package com.jvn.core.menu.config;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;

/**
 * How a menu and its items look. Every value except the id may be {@code null}, which leaves it to the engine's
 * theme. Colors are written as in CSS, font sizes, shadow offsets and paddings are in pixels, and opacities go
 * from 0 to 1.
 *
 * @param id name by which menus refer to this style; {@code default} if it is missing
 * @param itemColor text color of an item
 * @param itemSelectedColor text color of the selected item
 * @param itemHoverColor text color of an item under the mouse
 * @param itemDisabledColor text color of an item that can't be selected
 * @param itemPrefix text in front of an item's label
 * @param itemSelectedPrefix text in front of the selected item's label
 * @param itemDisabledPrefix text in front of the label of an item that can't be selected
 * @param itemFontFamily font of the items
 * @param itemFontWeight font weight of the items, such as {@code BOLD}
 * @param itemFontSize font size of the items
 * @param itemShadowColor color of the shadow of the items' text
 * @param itemShadowOffsetX horizontal distance of that shadow
 * @param itemShadowOffsetY vertical distance of that shadow
 * @param itemOpacity opacity of the items
 * @param buttonAssetPath image behind an item
 * @param buttonSelectedAssetPath image behind the selected item
 * @param buttonHoverAssetPath image behind an item under the mouse
 * @param buttonDisabledAssetPath image behind an item that can't be selected
 * @param buttonTextPaddingX horizontal distance of the label from the edge of the button
 * @param buttonTextPaddingY vertical distance of the label from the edge of the button
 * @param titleColor color of the title
 * @param titleFontFamily font of the title
 * @param titleFontWeight font weight of the title
 * @param titleFontSize font size of the title
 * @param titleShadowColor color of the title's shadow
 * @param hintsColor color of the key hints
 * @param hintsFontFamily font of the key hints
 * @param hintsFontWeight font weight of the key hints
 * @param hintsFontSize font size of the key hints
 * @param backgroundAssetPath image behind the menu
 * @param backgroundColor color behind the menu
 * @param backgroundOpacity opacity of the background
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

  /** Trims a prefix but keeps an empty one, which means that there is no prefix. {@code null} gives the default. */
  private static String normalizePrefix(String v, String def) {
    if (v == null) return def;
    return v.trim();
  }
}
