package com.jvn.core.menu.config;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.Locale;

/**
 * Where the parts of a menu are placed. Vertical positions of 1 or less are fractions of the screen height;
 * larger values are pixels. Horizontal positions are fractions of the screen width.
 *
 * @param id name by which menus refer to this layout
 * @param listYStart top of the item list
 * @param lineHeight distance between items in pixels
 * @param listWidthFactor width of the list as a fraction of the screen, 0.1 through 1
 * @param textAlign {@code left}, {@code center} or {@code right}
 * @param hintsBottomMargin distance of the hints from the bottom in pixels
 * @param titleY vertical position of the title, or {@code null} for the default
 * @param subtitleGap space between title and subtitle in pixels
 * @param listXCenter center of the list, or {@code null} for the default
 * @param titleX position of the title, or {@code null} for the default
 * @param maxVisibleItems items shown at once, or {@code null} for as many as fit
 * @param titleAlign alignment of the title
 * @param hintsAlign alignment of the hints
 * @param hintsX position of the hints, or {@code null} for the default
 */
public record MenuLayoutSpec(
    String id,
    double listYStart,
    double lineHeight,
    double listWidthFactor,
    String textAlign,
    double hintsBottomMargin,
    Double titleY,
    double subtitleGap,
    Double listXCenter,
    Double titleX,
    Integer maxVisibleItems,
    String titleAlign,
    String hintsAlign,
    Double hintsX
) {
  /** Creates a layout with default positions across and as many visible items as fit. */
  public MenuLayoutSpec(String id, double listYStart, double lineHeight,
                        double listWidthFactor, String textAlign,
                        double hintsBottomMargin, Double titleY) {
    this(id, listYStart, lineHeight, listWidthFactor, textAlign, hintsBottomMargin, titleY, 12.0, null, null, null, "center", "center", null);
  }

  /** Creates a layout with the default space below the title and centered title and hints. */
  public MenuLayoutSpec(String id, double listYStart, double lineHeight,
                        double listWidthFactor, String textAlign,
                        double hintsBottomMargin, Double titleY,
                        Double listXCenter, Double titleX, Integer maxVisibleItems) {
    this(id, listYStart, lineHeight, listWidthFactor, textAlign, hintsBottomMargin, titleY, 12.0, listXCenter, titleX, maxVisibleItems, "center", "center", null);
  }

  /** Creates a layout with centered title and hints. */
  public MenuLayoutSpec(String id, double listYStart, double lineHeight,
                        double listWidthFactor, String textAlign,
                        double hintsBottomMargin, Double titleY,
                        double subtitleGap,
                        Double listXCenter, Double titleX, Integer maxVisibleItems) {
    this(id, listYStart, lineHeight, listWidthFactor, textAlign, hintsBottomMargin, titleY, subtitleGap, listXCenter, titleX, maxVisibleItems, "center", "center", null);
  }

  /**
   * Replaces values that aren't finite with defaults, limits fractions to their range and treats unknown
   * alignments as {@code center}.
   */
  public MenuLayoutSpec {
    id = TextValues.trimOr(id, "default");
    listYStart = sane(listYStart, 0.35);
    lineHeight = sane(lineHeight, 40.0);
    listWidthFactor = Scalars.clamp(sane(listWidthFactor, 1.0), 0.1, 1.0);
    textAlign = normalizeAlign(textAlign, "center");
    hintsBottomMargin = sane(hintsBottomMargin, 20.0);
    titleY = titleY != null ? sane(titleY, 60.0) : null;
    subtitleGap = Math.max(0.0, sane(subtitleGap, 12.0));
    if (listXCenter != null) listXCenter = Scalars.clamp(sane(listXCenter, 0.5), 0.0, 1.0);
    if (titleX != null) titleX = Scalars.clamp(sane(titleX, 0.5), 0.0, 1.0);
    if (maxVisibleItems != null && maxVisibleItems <= 0) maxVisibleItems = null;
    titleAlign = normalizeAlign(titleAlign, "center");
    hintsAlign = normalizeAlign(hintsAlign, "center");
    if (hintsX != null) hintsX = Scalars.clamp(sane(hintsX, 0.5), 0.0, 1.0);
  }

  /** Returns {@code left}, {@code center} or {@code right} in lower case, or the default for anything else. */
  private static String normalizeAlign(String v, String def) {
    String normalized = TextValues.trimOr(v, def).toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case "left", "center", "right" -> normalized;
      default -> def;
    };
  }

  /** Returns the value, or the default if it is infinite or not a number. */
  private static double sane(double v, double def) {
    if (Double.isNaN(v) || Double.isInfinite(v)) return def;
    return v;
  }
}
