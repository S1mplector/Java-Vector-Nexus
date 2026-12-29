package com.jvn.core.math;

/**
 * Tests for points, overlaps, distances and rays with the shapes of this package. All methods only read their
 * arguments. Shapes that merely touch count as overlapping.
 */
public final class Geometry2D {
  private Geometry2D() {}

  /** Returns whether a point is in a shape. A {@code null} shape contains nothing. */
  public static boolean contains(Shape2D shape, double x, double y) {
    return shape != null && shape.contains(x, y);
  }

  /** Returns whether two rectangles overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Rect a, Rect b) {
    return a != null && b != null && a.intersects(b);
  }

  /** Returns whether two boxes overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Aabb2 a, Aabb2 b) {
    return a != null && a.intersects(b);
  }

  /** Returns whether two circles overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Circle a, Circle b) {
    if (a == null || b == null) return false;
    double dx = a.x - b.x;
    double dy = a.y - b.y;
    double rr = a.r + b.r;
    return dx * dx + dy * dy <= rr * rr;
  }

  /** Returns whether a circle and a rectangle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Circle circle, Rect rect) {
    if (circle == null || rect == null) return false;
    double closestX = Scalars.clamp(circle.x, rect.left(), rect.right());
    double closestY = Scalars.clamp(circle.y, rect.top(), rect.bottom());
    double dx = closestX - circle.x;
    double dy = closestY - circle.y;
    return dx * dx + dy * dy <= circle.r * circle.r;
  }

  /** Returns whether a rectangle and a circle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Rect rect, Circle circle) {
    return intersects(circle, rect);
  }

  /** Returns whether a capsule and a circle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Capsule2 capsule, Circle circle) {
    if (capsule == null || circle == null) return false;
    double rr = capsule.r + circle.r;
    return distancePointSegmentSq(circle.x, circle.y, capsule.x1, capsule.y1, capsule.x2, capsule.y2) <= rr * rr;
  }

  /** Returns whether a circle and a capsule overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Circle circle, Capsule2 capsule) {
    return intersects(capsule, circle);
  }

  /** Returns whether a capsule and a rectangle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Capsule2 capsule, Rect rect) {
    if (capsule == null || rect == null) return false;
    double radius = Double.isFinite(capsule.r) ? Math.max(0.0, capsule.r) : 0.0;
    double left = rect.left();
    double top = rect.top();
    double right = rect.right();
    double bottom = rect.bottom();
    // Unless they cross, the nearest points include an end of the segment or a corner of the rectangle.
    return segmentIntersectsAabb(capsule.x1, capsule.y1, capsule.x2, capsule.y2, left, top, right, bottom)
        || intersects(new Circle(capsule.x1, capsule.y1, radius), rect)
        || intersects(new Circle(capsule.x2, capsule.y2, radius), rect)
        || cornerWithin(capsule, left, top, radius)
        || cornerWithin(capsule, right, top, radius)
        || cornerWithin(capsule, left, bottom, radius)
        || cornerWithin(capsule, right, bottom, radius);
  }

  /** Returns whether a corner of a rectangle is at most the radius away from the middle line of a capsule. */
  private static boolean cornerWithin(Capsule2 capsule, double x, double y, double radius) {
    return distancePointSegmentSq(x, y, capsule.x1, capsule.y1, capsule.x2, capsule.y2) <= radius * radius;
  }

  /** Returns whether a rectangle and a capsule overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Rect rect, Capsule2 capsule) {
    return intersects(capsule, rect);
  }

  /**
   * Returns the squared distance from a point to the nearest point of a segment. This avoids a square root
   * when distances are only compared.
   */
  public static double distancePointSegmentSq(double px, double py, double x1, double y1, double x2, double y2) {
    double dx = x2 - x1;
    double dy = y2 - y1;
    double lenSq = dx * dx + dy * dy;
    if (lenSq == 0.0) {
      double ox = px - x1;
      double oy = py - y1;
      return ox * ox + oy * oy;
    }
    double t = Scalars.clamp(((px - x1) * dx + (py - y1) * dy) / lenSq, 0.0, 1.0);
    double cx = x1 + dx * t;
    double cy = y1 + dy * t;
    double ox = px - cx;
    double oy = py - cy;
    return ox * ox + oy * oy;
  }

  /** Returns the distance from a point to the nearest point of a segment. */
  public static double distancePointSegment(double px, double py, double x1, double y1, double x2, double y2) {
    return Math.sqrt(distancePointSegmentSq(px, py, x1, y1, x2, y2));
  }

  /**
   * Returns whether a point lies on a segment.
   *
   * @param epsilon tolerance for the cross and dot products; it is not a distance, because it depends on the
   *     segment's length
   */
  public static boolean pointOnSegment(double px, double py, double x1, double y1, double x2, double y2, double epsilon) {
    double cross = (px - x1) * (y2 - y1) - (py - y1) * (x2 - x1);
    if (Math.abs(cross) > epsilon) return false;
    double dot = (px - x1) * (px - x2) + (py - y1) * (py - y2);
    return dot <= epsilon;
  }

  /**
   * Finds where a segment enters a rectangle.
   *
   * @return x, y and the fraction of the segment from 0 to 1, or {@code null} if it misses or an argument is
   *     {@code null}
   */
  public static double[] raycastSegmentAABB(Segment2 segment, Rect rect) {
    if (segment == null || rect == null) return null;
    return raycastSegmentAABB(segment.x1, segment.y1, segment.x2, segment.y2, rect);
  }

  /**
   * Finds where a segment enters a rectangle. If it starts inside, that is its start point.
   *
   * @return x, y and the fraction of the segment from 0 to 1, or {@code null} if it misses
   */
  public static double[] raycastSegmentAABB(double sx, double sy, double ex, double ey, Rect r) {
    if (r == null) return null;
    double dx = ex - sx;
    double dy = ey - sy;
    double tmin = 0.0;
    double tmax = 1.0;

    if (dx != 0.0) {
      double tx1 = (r.left() - sx) / dx;
      double tx2 = (r.right() - sx) / dx;
      tmin = Math.max(tmin, Math.min(tx1, tx2));
      tmax = Math.min(tmax, Math.max(tx1, tx2));
    } else if (sx < r.left() || sx > r.right()) {
      return null;
    }

    if (dy != 0.0) {
      double ty1 = (r.top() - sy) / dy;
      double ty2 = (r.bottom() - sy) / dy;
      tmin = Math.max(tmin, Math.min(ty1, ty2));
      tmax = Math.min(tmax, Math.max(ty1, ty2));
    } else if (sy < r.top() || sy > r.bottom()) {
      return null;
    }

    if (tmax >= tmin && tmin >= 0.0 && tmin <= 1.0) {
      return new double[] { sx + tmin * dx, sy + tmin * dy, tmin };
    }
    return null;
  }

  /**
   * Finds where a ray enters a rectangle.
   *
   * @return x, y and the multiple of the ray's direction, or {@code null} if it misses or an argument is
   *     {@code null}
   */
  public static double[] raycastRayAABB(Ray2 ray, Rect rect) {
    if (ray == null || rect == null) return null;
    return raycastRayAABB(ray.x, ray.y, ray.dx, ray.dy, rect);
  }

  /**
   * Finds where a ray enters a rectangle. If it starts inside, that is its origin.
   *
   * @param dx horizontal direction; it doesn't need to be normalized
   * @param dy vertical direction
   * @return x, y and the multiple of the direction, or {@code null} if it misses
   */
  public static double[] raycastRayAABB(double ox, double oy, double dx, double dy, Rect r) {
    if (r == null) return null;
    double tmin = 0.0;
    double tmax = Double.POSITIVE_INFINITY;

    if (dx != 0.0) {
      double tx1 = (r.left() - ox) / dx;
      double tx2 = (r.right() - ox) / dx;
      tmin = Math.max(tmin, Math.min(tx1, tx2));
      tmax = Math.min(tmax, Math.max(tx1, tx2));
    } else if (ox < r.left() || ox > r.right()) {
      return null;
    }

    if (dy != 0.0) {
      double ty1 = (r.top() - oy) / dy;
      double ty2 = (r.bottom() - oy) / dy;
      tmin = Math.max(tmin, Math.min(ty1, ty2));
      tmax = Math.min(tmax, Math.max(ty1, ty2));
    } else if (oy < r.top() || oy > r.bottom()) {
      return null;
    }

    if (tmax >= tmin && tmax >= 0.0) {
      double t = tmin < 0.0 ? 0.0 : tmin;
      return new double[] { ox + t * dx, oy + t * dy, t };
    }
    return null;
  }

  /**
   * Returns whether any part of a segment is in a box, including its edges. It cuts the segment down to the
   * part between the left and right sides and then to the part between the top and bottom, and checks whether
   * something is left.
   */
  private static boolean segmentIntersectsAabb(
      double sx, double sy, double ex, double ey,
      double left, double top, double right, double bottom) {
    double dx = ex - sx;
    double dy = ey - sy;
    double tmin = 0.0;
    double tmax = 1.0;
    if (dx != 0.0) {
      double tx1 = (left - sx) / dx;
      double tx2 = (right - sx) / dx;
      tmin = Math.max(tmin, Math.min(tx1, tx2));
      tmax = Math.min(tmax, Math.max(tx1, tx2));
    } else if (sx < left || sx > right) {
      return false;
    }
    if (dy != 0.0) {
      double ty1 = (top - sy) / dy;
      double ty2 = (bottom - sy) / dy;
      tmin = Math.max(tmin, Math.min(ty1, ty2));
      tmax = Math.min(tmax, Math.max(ty1, ty2));
    } else if (sy < top || sy > bottom) {
      return false;
    }
    return tmax >= tmin && tmin >= 0.0 && tmin <= 1.0;
  }
}
