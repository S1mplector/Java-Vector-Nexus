package com.jvn.core.vn;

/** Chooses the smallest number type that holds a script value without changing it. */
final class VnNumbers {
  /** Largest magnitude below which a double represents every whole number exactly. */
  private static final double MAX_EXACT_WHOLE = 1L << 53;

  private VnNumbers() {}

  /** Returns an Integer or Long for whole results in range, otherwise the original value. */
  static Number compact(double value) {
    double whole = Math.rint(value);
    if (!(Math.abs(value - whole) < 1e-9) || Math.abs(whole) > MAX_EXACT_WHOLE) return value;
    return narrow((long) whole);
  }

  /** Parses a whole number as an Integer when it fits, otherwise as a Long. */
  static Number parseWhole(String text) {
    return narrow(Long.parseLong(text));
  }

  private static Number narrow(long value) {
    if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) return (int) value;
    return value;
  }
}
