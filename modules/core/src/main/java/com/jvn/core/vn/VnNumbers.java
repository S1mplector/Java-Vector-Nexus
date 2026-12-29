package com.jvn.core.vn;

/**
 * Chooses the smallest number type that holds a script value without changing it. Calculations use
 * {@code double}, but a player should read {@code 3} and not {@code 3.0} when a text shows a variable.
 */
final class VnNumbers {
  /** Largest magnitude below which a double represents every whole number exactly. */
  private static final double MAX_EXACT_WHOLE = 1L << 53;

  private VnNumbers() {}

  /**
   * Returns a whole result as an {@link Integer}, or as a {@link Long} if it is too large for that. Results
   * that differ from a whole number by less than a billionth count as whole, because calculations with
   * fractions are rarely exact.
   *
   * @param value result of a calculation
   * @return the number; the original value if it has a fraction, isn't finite or is too large to be exact
   */
  static Number compact(double value) {
    double whole = Math.rint(value);
    if (!(Math.abs(value - whole) < 1e-9) || Math.abs(whole) > MAX_EXACT_WHOLE) return value;
    return narrow((long) whole);
  }

  /**
   * Reads a whole number as an {@link Integer}, or as a {@link Long} if it is too large for that.
   *
   * @param text digits with an optional sign
   * @throws NumberFormatException if the text isn't a whole number or doesn't fit into a {@link Long}
   */
  static Number parseWhole(String text) {
    return narrow(Long.parseLong(text));
  }

  /** Returns the value as an {@link Integer} if it fits, and as a {@link Long} otherwise. */
  private static Number narrow(long value) {
    if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) return (int) value;
    return value;
  }
}
