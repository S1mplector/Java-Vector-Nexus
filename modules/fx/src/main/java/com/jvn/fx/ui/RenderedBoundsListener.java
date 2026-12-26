package com.jvn.fx.ui;

/** Receives painted element bounds and their authoring coordinate space in game pixels. */
@FunctionalInterface
public interface RenderedBoundsListener {
  /**
   * Receives the bounds of one element.
   *
   * @param id name of the element
   * @param x left edge
   * @param y top edge
   * @param width width
   * @param height height
   * @param originX left edge of the area that the element's coordinates refer to
   * @param originY top edge of that area
   * @param spaceWidth width of that area
   * @param spaceHeight height of that area
   */
  void accept(String id, double x, double y, double width, double height,
              double originX, double originY, double spaceWidth, double spaceHeight);
}
