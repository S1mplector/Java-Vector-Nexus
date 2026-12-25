package com.jvn.core.menu.config;

import com.jvn.core.text.TextValues;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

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

  private static String normalizeText(String v, String def) {
    if (v == null) return def;
    String t = v.trim();
    return t.isEmpty() ? "" : t;
  }
}
