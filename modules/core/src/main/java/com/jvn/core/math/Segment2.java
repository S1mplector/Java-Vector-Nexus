package com.jvn.core.math;

/**
 * Mutable 2D line segment defined by a start and end point.
 */
public class Segment2 {
  public double x1;
  public double y1;
  public double x2;
  public double y2;

  /** Creates a segment without length at the origin. */
  public Segment2() {
    this(0, 0, 0, 0);
  }

  /** Creates a segment between two points. */
  public Segment2(double x1, double y1, double x2, double y2) {
    this.x1 = x1;
    this.y1 = y1;
    this.x2 = x2;
    this.y2 = y2;
  }

  /** Sets both ends and returns this segment. */
  public Segment2 set(double x1, double y1, double x2, double y2) {
    this.x1 = x1;
    this.y1 = y1;
    this.x2 = x2;
    this.y2 = y2;
    return this;
  }

  /**
   * Replaces the end points; {@code null} means the origin.
   *
   * @return this segment
   */
  public Segment2 set(Vec2 start, Vec2 end) {
    double sx = start == null ? 0.0 : start.x;
    double sy = start == null ? 0.0 : start.y;
    double ex = end == null ? 0.0 : end.x;
    double ey = end == null ? 0.0 : end.y;
    return set(sx, sy, ex, ey);
  }

  /** Moves both ends and returns this segment. */
  public Segment2 translate(double dx, double dy) {
    this.x1 += dx;
    this.y1 += dy;
    this.x2 += dx;
    this.y2 += dy;
    return this;
  }

  /** Returns an independent copy. */
  public Segment2 copy() {
    return new Segment2(x1, y1, x2, y2);
  }

  /** Returns the horizontal distance from the first to the second end. */
  public double dx() {
    return x2 - x1;
  }

  /** Returns the vertical distance from the first to the second end. */
  public double dy() {
    return y2 - y1;
  }

  /** Returns the squared length, which is faster than {@link #length()}. */
  public double lengthSquared() {
    double dx = dx();
    double dy = dy();
    return dx * dx + dy * dy;
  }

  /** Returns the length. */
  public double length() {
    return Math.sqrt(lengthSquared());
  }

  /**
   * Returns the start point.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 start(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(x1, y1);
  }

  /**
   * Returns the end point.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 end(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(x2, y2);
  }

  /**
   * Returns the vector from start to end.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 delta(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(dx(), dy());
  }

  /**
   * Returns the point halfway between the ends.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 midpoint(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set((x1 + x2) * 0.5, (y1 + y2) * 0.5);
  }

  /**
   * Returns the point at a fraction of the way from start to end. The fraction isn't limited, so the point
   * can be beyond the ends.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 pointAt(double t, Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(
        x1 + (x2 - x1) * t,
        y1 + (y2 - y1) * t);
  }

  /**
   * Returns the smallest rectangle around the segment.
   *
   * @param out receives the result; a new rectangle is made if it is {@code null}
   */
  public Rect bounds(Rect out) {
    Rect target = out == null ? new Rect() : out;
    double minX = Math.min(x1, x2);
    double minY = Math.min(y1, y2);
    double maxX = Math.max(x1, x2);
    double maxY = Math.max(y1, y2);
    target.x = minX;
    target.y = minY;
    target.w = maxX - minX;
    target.h = maxY - minY;
    return target;
  }
}
