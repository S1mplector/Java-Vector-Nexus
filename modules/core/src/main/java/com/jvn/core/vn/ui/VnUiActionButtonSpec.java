package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.Locale;

/**
 * Clickable button hotspot placed on top of VN dialogue UI.
 *
 * <p>Bounds can be normalized either to the textbox rect (0..1) or to the
 * viewport (0..1), controlled by {@code coordinateSpace}.
 */
public record VnUiActionButtonSpec(
    String id,
    String label,
    String action,
    String target,
    boolean enabled,
    String assetPath,
    String hoverAssetPath,
    String disabledAssetPath,
    String boundsPoints,
    double x,
    double y,
    double width,
    double height,
    String coordinateSpace
) {
  public VnUiActionButtonSpec(
      String id,
      String label,
      String action,
      String target,
      boolean enabled,
      String assetPath,
      String hoverAssetPath,
      String disabledAssetPath,
      String boundsPoints,
      double x,
      double y,
      double width,
      double height
  ) {
    this(id, label, action, target, enabled, assetPath, hoverAssetPath, disabledAssetPath, boundsPoints, x, y, width, height, "textbox");
  }

  /** Trims the texts, fills in defaults and limits the button to its coordinate space. */
  public VnUiActionButtonSpec {
    id = TextValues.trimOr(id, "button");
    label = TextValues.trimOr(label, id);
    action = TextValues.trimOr(action, "noop");
    target = TextValues.trimOr(target, null);
    assetPath = TextValues.trimOr(assetPath, null);
    hoverAssetPath = TextValues.trimOr(hoverAssetPath, null);
    disabledAssetPath = TextValues.trimOr(disabledAssetPath, null);
    boundsPoints = TextValues.trimOr(boundsPoints, null);
    coordinateSpace = normalizeCoordinateSpace(coordinateSpace);
    x = Scalars.clamp01(sane(x, 0.0));
    y = Scalars.clamp01(sane(y, 0.0));
    width = Scalars.clamp(sane(width, 0.12), 0.01, 1.0);
    height = Scalars.clamp(sane(height, 0.25), 0.01, 1.0);
    if (x + width > 1.0) width = Math.max(0.01, 1.0 - x);
    if (y + height > 1.0) height = Math.max(0.01, 1.0 - y);
  }

  /** Returns a button with this id that does nothing. */
  public static VnUiActionButtonSpec defaults(String id) {
    String safe = TextValues.trimOr(id, "button");
    return new VnUiActionButtonSpec(
        safe,
        safe,
        "noop",
        null,
        true,
        null,
        null,
        null,
        null,
        0.0,
        0.0,
        0.12,
        0.25,
        "textbox"
    );
  }

  /** Returns whether the position refers to the whole viewport instead of the text box. */
  public boolean viewportSpace() {
    return "viewport".equalsIgnoreCase(coordinateSpace);
  }

  /**
   * Returns {@code viewport} for {@code viewport}, {@code screen} and {@code global}, and {@code textbox} for
   * anything else.
   */
  public static String normalizeCoordinateSpace(String value) {
    String normalized = TextValues.trimOr(value, "textbox");
    if (normalized == null) return "textbox";
    String lower = normalized.trim().toLowerCase(Locale.ROOT);
    if ("viewport".equals(lower) || "screen".equals(lower) || "global".equals(lower)) return "viewport";
    return "textbox";
  }

  private static double sane(double value, double def) {
    if (Double.isNaN(value) || Double.isInfinite(value)) return def;
    return value;
  }
}
