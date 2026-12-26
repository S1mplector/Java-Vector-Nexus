package com.jvn.core.math;

/**
 * Minimal shared contract for hit-testable 2D primitives.
 */
public interface Shape2D {
  /** Returns whether a point is inside the shape. */
  boolean contains(double x, double y);
  /**
   * Returns the smallest rectangle around the shape.
   *
   * @param out receives the result; a new rectangle is made if it is {@code null}
   */
  Rect bounds(Rect out);
}
