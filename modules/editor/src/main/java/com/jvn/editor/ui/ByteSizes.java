package com.jvn.editor.ui;

import java.util.Locale;

/** Texts for file sizes and amounts of memory. One KB is 1024 bytes, and numbers have a decimal point in every locale. */
public final class ByteSizes {
  private static final String[] UNITS = {"KB", "MB", "GB", "TB"};

  private ByteSizes() {}

  /** Returns an exact size for lists and details, such as {@code 12.4 MB} or {@code 1.25 GB}. */
  public static String precise(long bytes) {
    if (bytes < 1024) return bytes + " B";
    double kb = bytes / 1024.0;
    if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
    double mb = kb / 1024.0;
    if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
    return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
  }

  /** Returns a short size with a decimal only below 10, such as {@code 1.5 MB} or {@code 12 MB}. */
  public static String rounded(long bytes) {
    if (bytes < 1024) return bytes + " B";
    double value = bytes / 1024.0;
    int unit = 0;
    while (value >= 1024.0 && unit < UNITS.length - 1) {
      value /= 1024.0;
      unit++;
    }
    return String.format(Locale.ROOT, value >= 10.0 ? "%.0f %s" : "%.1f %s", value, UNITS[unit]);
  }

  /** Returns whole megabytes rounded down, or {@code unknown} for the negative values Java uses for unknown limits. */
  static String megabytes(long bytes) {
    return bytes < 0 ? "unknown" : bytes / (1024 * 1024) + " MB";
  }
}
