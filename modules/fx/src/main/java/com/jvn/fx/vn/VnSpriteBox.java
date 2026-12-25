package com.jvn.fx.vn;

/** Where a sprite is drawn, in scene pixels. */
record VnSpriteBox(double x, double y, double width, double height) {
  VnSpriteBox at(double x, double y) {
    return new VnSpriteBox(x, y, width, height);
  }
}
