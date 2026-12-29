package com.jvn.fx.ui;

/**
 * Is told where a renderer has drawn something, so that an editor can show handles there.
 *
 * <p>Menus and dialogue compute their layout while drawing. The editor's previews therefore can't know where a
 * button or box ended up, and get it from this listener instead. In a running game there usually is none. All
 * numbers are pixels of the game's picture. The listener is called while drawing, for every element in every
 * frame, so it should only store what it gets.
 */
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
