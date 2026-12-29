package com.jvn.core.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads and writes the outlines of clickable areas that aren't rectangles, and tests whether a point is inside.
 * Layout files store them as {@code x1,y1;x2,y2;...}.
 *
 * <p>Coordinates are fractions of the element's rectangle, usually from 0 through 1. This isn't checked, so an
 * outline can reach beyond the rectangle.
 */
public final class BoundsPointCodec {
  private BoundsPointCodec() {
  }

  /**
   * A corner of a polygon.
   *
   * @param x horizontal position, usually as a fraction of the width
   * @param y vertical position, usually as a fraction of the height
   */
  public record Point(double x, double y) {
  }

  /**
   * Converts points to text, with at most four decimals. Points that are {@code null} or not finite are left
   * out.
   *
   * @param points the points; may be {@code null}
   * @return the text, empty if there are no points
   */
  public static String encode(List<Point> points) {
    if (points == null || points.isEmpty()) return "";
    StringBuilder out = new StringBuilder();
    for (Point point : points) {
      if (point == null || !Double.isFinite(point.x()) || !Double.isFinite(point.y())) continue;
      if (out.length() > 0) out.append(';');
      out.append(format(point.x())).append(',').append(format(point.y()));
    }
    return out.toString();
  }

  /**
   * Reads points from text. Pairs that can't be read are skipped, so the result may have fewer points. Never
   * returns {@code null}.
   */
  public static List<Point> parse(String encoded) {
    List<Point> out = new ArrayList<>();
    if (encoded == null || encoded.isBlank()) return out;
    String[] pairs = encoded.split(";");
    for (String pair : pairs) {
      if (pair == null || pair.isBlank()) continue;
      String[] xy = pair.trim().split(",");
      if (xy.length != 2) continue;
      Double x = parseDouble(xy[0]);
      Double y = parseDouble(xy[1]);
      if (x == null || y == null) continue;
      out.add(new Point(x, y));
    }
    return out;
  }

  /**
   * Returns whether a point is in a polygon whose corners are fractions of a rectangle.
   *
   * @param localPoints the corners; {@code null} ones are left out, and fewer than three contain nothing
   * @param rectX left edge of the rectangle
   * @param rectY top edge of the rectangle
   * @param rectW width of the rectangle
   * @param rectH height of the rectangle
   * @param px horizontal position of the point, in the units of the rectangle
   * @param py vertical position of the point
   */
  public static boolean containsInRect(List<Point> localPoints, double rectX, double rectY, double rectW, double rectH, double px, double py) {
    if (localPoints == null || localPoints.size() < 3) return false;
    List<Point> absolute = new ArrayList<>(localPoints.size());
    for (Point point : localPoints) {
      if (point == null) continue;
      absolute.add(new Point(
          rectX + rectW * point.x(),
          rectY + rectH * point.y()
      ));
    }
    return contains(absolute, px, py);
  }

  /**
   * Returns whether a point is in a polygon, by counting how many sides lie to the right of it. A point exactly
   * on a side may count as inside or outside.
   *
   * @param polygon the corners in order, in the units of the point; fewer than three contain nothing
   */
  public static boolean contains(List<Point> polygon, double px, double py) {
    if (polygon == null || polygon.size() < 3) return false;
    boolean inside = false;
    int n = polygon.size();
    for (int i = 0, j = n - 1; i < n; j = i++) {
      Point pi = polygon.get(i);
      Point pj = polygon.get(j);
      if (pi == null || pj == null) continue;
      double xi = pi.x();
      double yi = pi.y();
      double xj = pj.x();
      double yj = pj.y();

      boolean intersects = ((yi > py) != (yj > py))
          && (px < (xj - xi) * (py - yi) / ((yj - yi) + 1e-12) + xi);
      if (intersects) inside = !inside;
    }
    return inside;
  }

  /** Writes a number with a decimal point and at most four decimals, without zeros at the end. */
  private static String format(double value) {
    if (Math.rint(value) == value) return Long.toString(Math.round(value));
    return String.format(Locale.ROOT, "%.4f", value)
        .replaceAll("0+$", "")
        .replaceAll("\\.$", "");
  }

  /** Reads a number. Returns {@code null} if it is blank, malformed or not finite. */
  private static Double parseDouble(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      double value = Double.parseDouble(raw.trim());
      return Double.isFinite(value) ? value : null;
    } catch (NumberFormatException ignored) {
      // reason: null tells the caller that this is not a point
      return null;
    }
  }
}

