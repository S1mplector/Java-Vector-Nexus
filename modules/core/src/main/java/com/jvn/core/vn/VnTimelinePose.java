package com.jvn.core.vn;

import org.jspecify.annotations.Nullable;

/**
 * How timelines moved, scaled, rotated, faded, hid or recolored a whole character. Saves and rollback keep it.
 * A value is null when no timeline set it.
 */
public record VnTimelinePose(
    @Nullable Double x, @Nullable Double y,
    @Nullable Double scaleX, @Nullable Double scaleY,
    @Nullable Double rotationDeg,
    @Nullable Double pivotX, @Nullable Double pivotY,
    double alpha, boolean visible, VnTimelineEffects effects) {

  /** A pose without effects. */
  public VnTimelinePose(
      @Nullable Double x, @Nullable Double y,
      @Nullable Double scaleX, @Nullable Double scaleY,
      @Nullable Double rotationDeg,
      @Nullable Double pivotX, @Nullable Double pivotY,
      double alpha, boolean visible) {
    this(x, y, scaleX, scaleY, rotationDeg, pivotX, pivotY, alpha, visible, VnTimelineEffects.NONE);
  }

  /** The pose as text, in the order of the record. Values that are not set are empty. */
  public String[] toStrings() {
    return new String[] {
        text(x), text(y), text(scaleX), text(scaleY), text(rotationDeg), text(pivotX), text(pivotY),
        Double.toString(alpha), Boolean.toString(visible), effects.toText()};
  }

  /** Reads {@link #toStrings()}. Missing or damaged values count as not set. */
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
