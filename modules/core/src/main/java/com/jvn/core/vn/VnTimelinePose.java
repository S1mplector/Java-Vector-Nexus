package com.jvn.core.vn;

import org.jspecify.annotations.Nullable;

/**
 * How timelines moved, scaled, rotated, faded, hid or recolored a whole character. Saves and rollback keep it,
 * so that the character looks the same after going back to this moment.
 *
 * <p>A value that no timeline has set is {@code null}. This isn't the same as the usual value, because the
 * renderer uses its own placement for it.
 *
 * @param x horizontal movement from the character's position, or {@code null}
 * @param y vertical movement from the character's position, or {@code null}
 * @param scaleX horizontal scale, 1 for the usual size, or {@code null}
 * @param scaleY vertical scale, 1 for the usual size, or {@code null}
 * @param rotationDeg rotation in degrees, or {@code null}
 * @param pivotX horizontal center of rotation as a fraction of the character's width, or {@code null}
 * @param pivotY vertical center of rotation as a fraction of the character's height, or {@code null}
 * @param alpha opacity from 0 to 1
 * @param visible whether the character is drawn at all
 * @param effects blur, colors, matrices and depth
 */
public record VnTimelinePose(
    @Nullable Double x, @Nullable Double y,
    @Nullable Double scaleX, @Nullable Double scaleY,
    @Nullable Double rotationDeg,
    @Nullable Double pivotX, @Nullable Double pivotY,
    double alpha, boolean visible, VnTimelineEffects effects) {

  /** Creates a pose without effects. */
  public VnTimelinePose(
      @Nullable Double x, @Nullable Double y,
      @Nullable Double scaleX, @Nullable Double scaleY,
      @Nullable Double rotationDeg,
      @Nullable Double pivotX, @Nullable Double pivotY,
      double alpha, boolean visible) {
    this(x, y, scaleX, scaleY, rotationDeg, pivotX, pivotY, alpha, visible, VnTimelineEffects.NONE);
  }

  /** Returns the pose as texts for a save, in the order of the record. Values that aren't set are empty. */
  public String[] toStrings() {
    return new String[] {
        text(x), text(y), text(scaleX), text(scaleY), text(rotationDeg), text(pivotX), text(pivotY),
        Double.toString(alpha), Boolean.toString(visible), effects.toText()};
  }

  /**
   * Reads {@link #toStrings()}. Saves of older versions have fewer values, so missing ones are allowed; like
   * damaged ones, they count as not set.
   *
   * @param values the texts; may be {@code null}
   * @return the pose. Without values, the character is visible and opaque.
   */
  public static VnTimelinePose fromStrings(String @Nullable [] values) {
    Double alpha = number(values, 7);
    return new VnTimelinePose(
        number(values, 0), number(values, 1), number(values, 2), number(values, 3), number(values, 4),
        number(values, 5), number(values, 6),
        alpha == null ? 1.0 : alpha,
        values == null || values.length <= 8 || !"false".equalsIgnoreCase(values[8]),
        VnTimelineEffects.fromText(values == null || values.length <= 9 ? null : values[9]));
  }

  private static String text(@Nullable Double value) {
    return value == null ? "" : value.toString();
  }

  /**
   * Reads one number.
   *
   * @return the number, or {@code null} if it is missing, damaged or not finite
   */
  private static @Nullable Double number(String @Nullable [] values, int index) {
    if (values == null || index >= values.length || values[index] == null || values[index].isBlank()) return null;
    try {
      double value = Double.parseDouble(values[index]);
      return Double.isFinite(value) ? value : null;
    } catch (NumberFormatException damaged) {
      // reason: one damaged value must not stop the rest of the save from loading
      return null;
    }
  }
}
