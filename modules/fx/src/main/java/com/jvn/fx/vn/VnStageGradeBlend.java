package com.jvn.fx.vn;

/**
 * Blend functions for the grading controls, such as multiply, screen or soft light.
 *
 * <p>Colors go in and come out as sRGB, but all modes except normal blending are calculated in linear light,
 * where adding and multiplying behaves like real light. Conversion between the two is slow, so rendering uses
 * tables with interpolated values, while {@link #composite(double, double, double, int)} is exact.
 */
public final class VnStageGradeBlend {
  private static final int TABLE_SIZE = 4096;
  private static final double[] TO_LINEAR = new double[TABLE_SIZE + 1];
  private static final double[] TO_SRGB = new double[TABLE_SIZE + 1];

  static {
    for (int i = 0; i <= TABLE_SIZE; i++) {
      double value = i / (double) TABLE_SIZE;
      TO_LINEAR[i] = exactSrgbToLinear(value);
      TO_SRGB[i] = exactLinearToSrgb(value);
    }
  }

  private VnStageGradeBlend() {}

  /**
   * Blends one color channel exactly and returns the result in sRGB. Values outside of their range are limited.
   *
   * @param base channel of the picture, 0 through 1 in sRGB
   * @param zone channel of the color laid over it, 0 through 1 in sRGB
   * @param weight how much that color counts, 0 through 1
   * @param mode blend mode from {@link #index}
   */
  public static double composite(double base, double zone, double weight, int mode) {
    return composite(base, zone, weight, mode, false);
  }

  /**
   * Blends like {@link #composite(double, double, double, int)}, but converts colors with tables. This is meant
   * for whole pictures.
   */
  static double fastComposite(double base, double zone, double weight, int mode) {
    return composite(base, zone, weight, mode, true);
  }

  /**
   * Blends one channel.
   *
   * @param sampled whether to use the tables instead of exact conversion
   */
  private static double composite(double base, double zone, double weight, int mode, boolean sampled) {
    double b = Math.clamp(base, 0.0, 1.0);
    double s = Math.clamp(zone, 0.0, 1.0);
    double w = Math.clamp(weight, 0.0, 1.0);
    if (w <= 0.0) return b;
    if (mode == 0) {
      return b * (1.0 - w) + s * w;
    }

    double bLin = sampled ? srgbToLinear(b) : exactSrgbToLinear(b);
    double sLin = sampled ? srgbToLinear(s) : exactSrgbToLinear(s);
    double blended;
    switch (mode) {
      case 1: // Multiply
        blended = bLin * sLin;
        break;
      case 2: // Screen
        blended = 1.0 - (1.0 - bLin) * (1.0 - sLin);
        break;
      case 3: // Overlay
        blended = bLin < 0.5 ? 2.0 * bLin * sLin : 1.0 - 2.0 * (1.0 - bLin) * (1.0 - sLin);
        break;
      case 4: // Soft Light
        blended = sLin <= 0.5
            ? bLin - (1.0 - 2.0 * sLin) * bLin * (1.0 - bLin)
            : bLin + (2.0 * sLin - 1.0) * (softLightCurve(bLin) - bLin);
        break;
      case 5: // Hard Light
        blended = sLin < 0.5 ? 2.0 * bLin * sLin : 1.0 - 2.0 * (1.0 - bLin) * (1.0 - sLin);
        break;
      case 6: // Color Dodge
        blended = sLin >= (1.0 - 1e-6) ? 1.0 : Math.clamp(bLin / (1.0 - sLin), 0.0, 1.0);
        break;
      case 7: // Color Burn
        blended = sLin <= 1e-6 ? 0.0 : 1.0 - Math.clamp((1.0 - bLin) / sLin, 0.0, 1.0);
        break;
      case 8: // Difference
        blended = Math.abs(bLin - sLin);
        break;
      case 9: // Exclusion
        blended = bLin + sLin - (2.0 * bLin * sLin);
        break;
      case 10: // Lighten
        blended = Math.max(bLin, sLin);
        break;
      case 11: // Darken
        blended = Math.min(bLin, sLin);
        break;
      case 12: // Add
        blended = Math.min(1.0, bLin + sLin);
        break;
      case 13: // Subtract
        blended = Math.max(0.0, bLin - sLin);
        break;
      default: // Normal
        blended = sLin;
        break;
    }
    double c = Math.clamp(blended, 0.0, 1.0);
    double blendedSrgb = sampled ? linearToSrgb(c) : exactLinearToSrgb(c);
    return b * (1.0 - w) + blendedSrgb * w;
  }

  /** Part of the formula for soft light that brightens dark and light values differently. */
  private static double softLightCurve(double b) {
    return b <= 0.25 ? ((16 * b - 12) * b + 4) * b : Math.sqrt(b);
  }

  /** Converts an sRGB channel to linear light, from the table. */
  static double srgbToLinear(double value) { return sample(TO_LINEAR, value); }

  /** Converts a channel in linear light to sRGB, from the table. */
  static double linearToSrgb(double value) { return sample(TO_SRGB, value); }

  /** Converts an sRGB channel to linear light, exactly. */
  private static double exactSrgbToLinear(double value) {
    return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
  }

  /** Converts a channel in linear light to sRGB, exactly. */
  private static double exactLinearToSrgb(double value) {
    return value <= 0.0031308 ? 12.92 * value : 1.055 * Math.pow(value, 1.0 / 2.4) - 0.055;
  }

  /** Reads a table and interpolates between its entries. Values outside of 0 through 1 are limited. */
  private static double sample(double[] table, double value) {
    if (value <= 0) return 0;
    if (value >= 1) return 1;
    double position = value * TABLE_SIZE;
    int start = (int) position;
    return table[start] + (table[start + 1] - table[start]) * (position - start);
  }

  /**
   * Returns the number of a blend mode, for {@link #composite}. Look it up once before going through the
   * pixels.
   *
   * @param mode name such as {@code soft light}, in any case. {@code null} and unknown names mean normal
   *     blending.
   * @return number from 0 (normal) through 13
   */
  public static int index(String mode) {
    if (mode == null) return 0;
    return switch (mode.toLowerCase(java.util.Locale.ROOT).strip()) {
      case "multiply" -> 1;
      case "screen" -> 2;
      case "overlay" -> 3;
      case "soft light" -> 4;
      case "hard light" -> 5;
      case "color dodge" -> 6;
      case "color burn" -> 7;
      case "difference" -> 8;
      case "exclusion" -> 9;
      case "lighten" -> 10;
      case "darken" -> 11;
      case "add" -> 12;
      case "subtract" -> 13;
      default -> 0;
    };
  }
}
