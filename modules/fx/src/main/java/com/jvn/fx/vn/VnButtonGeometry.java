package com.jvn.fx.vn;

/** Where an on-screen button is drawn and can be clicked. */
record VnButtonGeometry(double x, double y, double width, double height) {
  boolean contains(double px, double py) {
    return px >= x && px <= x + width && py >= y && py <= y + height;
  }
}
