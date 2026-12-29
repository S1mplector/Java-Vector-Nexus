package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;

/**
 * A button of an overlay screen. Positions and sizes are fractions of the screen box or of the whole
 * viewport.
 *
 * @param id identifier, unique within the screen
 * @param screenId screen that the button belongs to
 * @param label text shown
 * @param action what pressing it does
 * @param target what the action applies to
 * @param enabled whether it can be pressed
 * @param x left edge
 * @param y top edge
 * @param width width
 * @param height height
 * @param coordinateSpace {@code screen} or {@code viewport}
 */
public record VnOverlayButtonSpec(
    String id,
    String screenId,
    String label,
    String action,
    String target,
    boolean enabled,
    double x,
    double y,
    double width,
    double height,
    String coordinateSpace
) {
  /** Trims the texts, fills in defaults and limits positions and sizes to their ranges. */
  public VnOverlayButtonSpec {
    id = TextValues.trimOr(id, "button");
    screenId = TextValues.trimOr(screenId, "");
    label = TextValues.trimOr(label, id);
    action = TextValues.trimOr(action, "noop");
    target = TextValues.trimOr(target, "");
    coordinateSpace = normalizeCoordinateSpace(coordinateSpace);
    x = Scalars.clamp01(sane(x, 0.0));
    y = Scalars.clamp01(sane(y, 0.0));
    width = Scalars.clamp(sane(width, 0.25), 0.01, 1.0);
    height = Scalars.clamp(sane(height, 0.18), 0.01, 1.0);
  }

  /** Returns whether the position refers to the whole viewport instead of the screen box. */
  public boolean viewportSpace() {
    return "viewport".equalsIgnoreCase(coordinateSpace);
  }

  /**
   * Returns {@code viewport} for {@code viewport} and {@code screen_global}, and {@code screen} for anything
   * else. Case doesn't matter.
   */
  public static String normalizeCoordinateSpace(String raw) {
    String normalized = TextValues.trimOr(raw, "screen");
    if ("viewport".equalsIgnoreCase(normalized) || "screen_global".equalsIgnoreCase(normalized)) {
      return "viewport";
    }
    return "screen";
  }

  /** Returns the value, or the fallback if it is infinite or not a number. */
  private static double sane(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
