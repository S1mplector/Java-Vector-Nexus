package com.jvn.fx.vn;

/**
 * Where a sprite is drawn, in scene pixels.
 *
 * @param x left edge
 * @param y top edge
 * @param width width
 * @param height height
 */
record VnSpriteBox(double x, double y, double width, double height) {
  /**
   * Returns a box of the same size at another place.
   *
   * @param x new left edge
   * @param y new top edge
   */
  VnSpriteBox at(double x, double y) {
    return new VnSpriteBox(x, y, width, height);
  }
}
