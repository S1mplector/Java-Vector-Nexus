package com.jvn.fx.vn;

/**
 * Where an on-screen button is drawn and can be clicked, in scene pixels.
 *
 * @param x left edge
 * @param y top edge
 * @param width width
 * @param height height
 */
record VnButtonGeometry(double x, double y, double width, double height) {
  /**
   * Returns whether a point is on the button, including its edges. For NaN, which stands for no mouse, this is
   * {@code false}.
   */
  boolean contains(double px, double py) {
    return px >= x && px <= x + width && py >= y && py <= y + height;
  }
}
