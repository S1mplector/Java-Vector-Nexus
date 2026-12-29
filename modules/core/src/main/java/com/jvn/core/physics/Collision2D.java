package com.jvn.core.physics;

import com.jvn.core.math.Circle;
import com.jvn.core.math.Geometry2D;
import com.jvn.core.math.Ray2;
import com.jvn.core.math.Rect;
import com.jvn.core.math.Segment2;

/**
 * Collision tests and raycasts for the shapes of {@link RigidBody2D}, which are rectangles and circles. The
 * work is done by {@link Geometry2D}, which also has tests for other shapes.
 *
 * <p>The methods don't change their arguments. Shapes that merely touch count as overlapping.
 * {@link PhysicsWorld2D} moves bodies and reacts to collisions.
 *
 * @see PhysicsWorld2D
 * @see RigidBody2D
 */
public final class Collision2D {

  /** Non-instantiable utility class. */
  private Collision2D() {}

  /**
   * Returns whether two rectangles overlap or touch.
   *
   * @param a the first rectangle, not {@code null}
   * @param b the second rectangle, not {@code null}
   */
  public static boolean intersects(Rect a, Rect b) {
    return a.intersects(b);
  }

  /** Returns whether two circles overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Circle a, Circle b) {
    return Geometry2D.intersects(a, b);
  }

  /** Returns whether a circle and a rectangle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Circle circle, Rect rect) {
    return Geometry2D.intersects(circle, rect);
  }

  /** Returns whether a rectangle and a circle overlap or touch; {@code false} if either is {@code null}. */
  public static boolean intersects(Rect rect, Circle circle) {
    return intersects(circle, rect);
  }

  /**
   * Finds where a line segment enters a rectangle. If it starts inside, that is its start point.
   *
   * @param sx horizontal start of the segment
   * @param sy vertical start of the segment
   * @param ex horizontal end of the segment
   * @param ey vertical end of the segment
   * @param r the rectangle
   * @return x, y and the fraction of the segment from 0 through 1, or {@code null} if it misses or the
   *     rectangle is {@code null}
   */
  public static double[] raycastSegmentAABB(double sx, double sy, double ex, double ey, Rect r) {
    return Geometry2D.raycastSegmentAABB(sx, sy, ex, ey, r);
  }

  /**
   * Raycast a typed line segment against an axis-aligned bounding box.
   *
   * @param segment the segment to test
   * @param r the AABB to test against
   * @return a 3-element array {@code [intersectX, intersectY, t]} or {@code null}
   */
  public static double[] raycastSegmentAABB(Segment2 segment, Rect r) {
    if (segment == null || r == null) return null;
    return raycastSegmentAABB(segment.x1, segment.y1, segment.x2, segment.y2, r);
  }

  /**
   * Finds where a ray without an end enters a rectangle. If it starts inside, that is its origin.
   *
   * @param ox horizontal origin
   * @param oy vertical origin
   * @param dx horizontal direction; it doesn't need to have the length 1
   * @param dy vertical direction
   * @param r the rectangle
   * @return x, y and the multiple of the direction, at least 0, or {@code null} if it misses or the rectangle
   *     is {@code null}
   */
  public static double[] raycastRayAABB(double ox, double oy, double dx, double dy, Rect r) {
    return Geometry2D.raycastRayAABB(ox, oy, dx, dy, r);
  }

  /**
   * Raycast a typed ray against an axis-aligned bounding box.
   *
   * @param ray the ray to test
   * @param r the AABB to test against
   * @return a 3-element array {@code [intersectX, intersectY, t]} or {@code null}
   */
  public static double[] raycastRayAABB(Ray2 ray, Rect r) {
    if (ray == null || r == null) return null;
    return raycastRayAABB(ray.x, ray.y, ray.dx, ray.dy, r);
  }
}
