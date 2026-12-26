package com.jvn.core.math;

/**
 * Mutable 2D ray defined by an origin and direction vector.
 */
public class Ray2 {
  public double x;
  public double y;
  public double dx;
  public double dy;

  /** Creates a ray at the origin without a direction. */
  public Ray2() {
    this(0, 0, 0, 0);
  }

  /** Creates a ray with a start and a direction, which needn't have length 1. */
  public Ray2(double x, double y, double dx, double dy) {
    this.x = x;
    this.y = y;
    this.dx = dx;
    this.dy = dy;
  }

  /** Sets the start and direction, and returns this ray. */
  public Ray2 set(double x, double y, double dx, double dy) {
    this.x = x;
    this.y = y;
    this.dx = dx;
    this.dy = dy;
    return this;
  }

  /**
   * Replaces the origin and direction; {@code null} means zero.
   *
   * @return this ray
   */
  public Ray2 set(Vec2 origin, Vec2 direction) {
    double ox = origin == null ? 0.0 : origin.x;
    double oy = origin == null ? 0.0 : origin.y;
    double vx = direction == null ? 0.0 : direction.x;
    double vy = direction == null ? 0.0 : direction.y;
    return set(ox, oy, vx, vy);
  }

  /** Moves the start and returns this ray. */
  public Ray2 translate(double dx, double dy) {
    this.x += dx;
    this.y += dy;
    return this;
  }

  /** Returns an independent copy. */
  public Ray2 copy() {
    return new Ray2(x, y, dx, dy);
  }

  /** Returns the squared length of the direction, which is faster than {@link #directionLength()}. */
  public double directionLengthSquared() {
    return dx * dx + dy * dy;
  }

  /** Returns the length of the direction. */
  public double directionLength() {
    return Math.sqrt(directionLengthSquared());
  }

  /** Returns whether the direction is close to zero. */
  public boolean isDegenerate() {
    return Scalars.approxEquals(dx, 0.0) && Scalars.approxEquals(dy, 0.0);
  }

  /**
   * Makes the direction one unit long. A direction of zero stays as it is.
   *
   * @return this ray
   */
  public Ray2 normalizeDirection() {
    double len = directionLength();
    if (len > 0.0) {
      dx /= len;
      dy /= len;
    }
    return this;
  }

  /**
   * Returns the origin.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 origin(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(x, y);
  }

  /**
   * Returns the direction.
   *
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 direction(Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(dx, dy);
  }

  /**
   * Returns the point at a multiple of the direction.
   *
   * @param t the multiple; it is a distance only if the direction is normalized
   * @param out receives the result; a new vector is made if it is {@code null}
   */
  public Vec2 pointAt(double t, Vec2 out) {
    Vec2 target = out == null ? new Vec2() : out;
    return target.set(x + dx * t, y + dy * t);
  }
}
