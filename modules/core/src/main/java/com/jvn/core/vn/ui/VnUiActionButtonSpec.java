package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.Locale;

/**
 * A button on the dialogue interface, such as one that opens the history. Positions and sizes are fractions of
 * its coordinate space, which is either the text box or the whole viewport.
 *
 * @param id identifier
 * @param label text shown; the id if it is missing
 * @param action what pressing it does, see {@link VnUiActionButtonActions}; {@code noop} if it is missing
 * @param target what the action applies to, or {@code null}
 * @param enabled whether it can be pressed
 * @param assetPath image of the button, or {@code null}
 * @param hoverAssetPath image while the mouse is over it, or {@code null}
 * @param disabledAssetPath image while it can't be pressed, or {@code null}
 * @param boundsPoints outline of the area that can be clicked, as {@code x,y;x,y} in fractions of the button,
 *     or {@code null} for all of it
 * @param x left edge
 * @param y top edge
 * @param width width, at least 0.01
 * @param height height, at least 0.01
 * @param coordinateSpace {@code textbox} or {@code viewport}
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
  /** Creates a button that is placed relative to the text box. */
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

  /** Returns the value, or the default if it is infinite or not a number. */
  private static double sane(double value, double def) {
    if (Double.isNaN(value) || Double.isInfinite(value)) return def;
    return value;
  }
}
