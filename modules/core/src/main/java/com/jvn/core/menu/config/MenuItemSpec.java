package com.jvn.core.menu.config;

import com.jvn.core.text.TextValues;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One entry of a menu. Values that are {@code null} are taken from the item's style or the engine's defaults.
 *
 * <p>Bounds and preview coordinates of 1 or less are fractions of the available space; larger values are
 * pixels.
 *
 * @param id identifier, unique within its menu
 * @param label text shown, which may be an {@code i18n:} key; {@code null} for generated entries such as save
 *     slots
 * @param styleId style to use, or {@code null} for the menu's default style
 * @param iconPath icon asset
 * @param enabled whether the item can be selected
 * @param action what selecting the item does
 * @param buttonAssetPath button image
 * @param buttonSelectedAssetPath button image while selected
 * @param buttonDisabledAssetPath button image while disabled
 * @param boundsX left edge of an explicit position
 * @param boundsY top edge
 * @param boundsWidth width
 * @param boundsHeight height
 * @param slotPreviewEnabled whether a save slot shows its picture
 * @param slotPreviewPlaceholderAssetPath picture for a slot without one
 * @param slotPreviewFrameAssetPath frame drawn around the picture
 * @param slotPreviewX left edge of the picture within the item
 * @param slotPreviewY top edge of the picture within the item
 * @param slotPreviewWidth width of the picture
 * @param slotPreviewHeight height of the picture
 * @param extras other properties from the config file, unmodifiable
 * @param fontFamily font of this item
 * @param fontWeight weight of the font
 * @param fontSize size of the font
 */
public record MenuItemSpec(
    String id,
    String label,
    String styleId,
    String iconPath,
    boolean enabled,
    MenuActionSpec action,
    String buttonAssetPath,
    String buttonSelectedAssetPath,
    String buttonDisabledAssetPath,
    Double boundsX,
    Double boundsY,
    Double boundsWidth,
    Double boundsHeight,
    boolean slotPreviewEnabled,
    String slotPreviewPlaceholderAssetPath,
    String slotPreviewFrameAssetPath,
    Double slotPreviewX,
    Double slotPreviewY,
    Double slotPreviewWidth,
    Double slotPreviewHeight,
    Map<String, String> extras,
    String fontFamily,
    String fontWeight,
    Integer fontSize
) {
  /**
   * Trims texts and replaces unusable values: a blank id becomes {@code item}, a {@code null} action does
   * nothing, and non-finite coordinates and sizes below 1 become {@code null}.
   */
  public MenuItemSpec {
    id = TextValues.trimOr(id, "item");
    label = normalizeText(label, null);
    styleId = TextValues.trimOr(styleId, null);
    iconPath = TextValues.trimOr(iconPath, null);
    action = action == null ? MenuActionSpec.noop() : action;
    buttonAssetPath = TextValues.trimOr(buttonAssetPath, null);
    buttonSelectedAssetPath = TextValues.trimOr(buttonSelectedAssetPath, null);
    buttonDisabledAssetPath = TextValues.trimOr(buttonDisabledAssetPath, null);
    if (boundsX != null && !Double.isFinite(boundsX)) boundsX = null;
    if (boundsY != null && !Double.isFinite(boundsY)) boundsY = null;
    if (boundsWidth != null && !Double.isFinite(boundsWidth)) boundsWidth = null;
    if (boundsHeight != null && !Double.isFinite(boundsHeight)) boundsHeight = null;
    slotPreviewPlaceholderAssetPath = TextValues.trimOr(slotPreviewPlaceholderAssetPath, null);
    slotPreviewFrameAssetPath = TextValues.trimOr(slotPreviewFrameAssetPath, null);
    if (slotPreviewX != null && !Double.isFinite(slotPreviewX)) slotPreviewX = null;
    if (slotPreviewY != null && !Double.isFinite(slotPreviewY)) slotPreviewY = null;
    if (slotPreviewWidth != null && !Double.isFinite(slotPreviewWidth)) slotPreviewWidth = null;
    if (slotPreviewHeight != null && !Double.isFinite(slotPreviewHeight)) slotPreviewHeight = null;
    extras = extras == null ? Collections.emptyMap()
        : Collections.unmodifiableMap(new LinkedHashMap<>(extras));
    fontFamily = TextValues.trimOr(fontFamily, null);
    fontWeight = TextValues.trimOr(fontWeight, null);
    if (fontSize != null && fontSize <= 0) fontSize = null;
  }

  /** Creates an item without a picture of a save slot. */
  public MenuItemSpec(
      String id,
      String label,
      String styleId,
      String iconPath,
      boolean enabled,
      MenuActionSpec action,
      String buttonAssetPath,
      String buttonSelectedAssetPath,
      String buttonDisabledAssetPath,
      Double boundsX,
      Double boundsY,
      Double boundsWidth,
      Double boundsHeight
  ) {
    this(
        id,
        label,
        styleId,
        iconPath,
        enabled,
        action,
        buttonAssetPath,
        buttonSelectedAssetPath,
        buttonDisabledAssetPath,
        boundsX,
        boundsY,
        boundsWidth,
        boundsHeight,
        false,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null
    );
  }

  /** Trims a text but keeps an empty one, which means that nothing is shown. {@code null} gives the default. */
  private static String normalizeText(String v, String def) {
    if (v == null) return def;
    String t = v.trim();
    return t.isEmpty() ? "" : t;
  }
}
