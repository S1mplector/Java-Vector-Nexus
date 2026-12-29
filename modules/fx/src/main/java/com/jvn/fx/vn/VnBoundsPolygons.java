package com.jvn.fx.vn;

import java.util.List;

import com.jvn.core.ui.BoundsPointCodec;
import com.jvn.fx.ui.CanvasClips;

import javafx.scene.canvas.GraphicsContext;

/**
 * Custom outlines that UI styles give to boxes and buttons, so that these don't have to be rectangles. The
 * corners are fractions of the element's rectangle: 0, 0 is its top left and 1, 1 its bottom right corner. An
 * outline needs at least three corners; anything less means that the rectangle itself is used.
 */
final class VnBoundsPolygons {
  private VnBoundsPolygons() {}

  /**
   * Reads an outline from the text in a style.
   *
   * @param raw corners in the format of {@link BoundsPointCodec}; may be {@code null}
   * @return the corners, or an empty list if there are fewer than three
   */
  static List<BoundsPointCodec.Point> parseBoundsPoints(String raw) {
    List<BoundsPointCodec.Point> parsed = BoundsPointCodec.parse(raw);
    return parsed.size() >= 3 ? parsed : List.of();
  }

  /** Returns whether an element has an outline of its own. */
  static boolean hasPolygon(List<BoundsPointCodec.Point> points) {
    return points != null && points.size() >= 3;
  }

  /**
   * Limits everything drawn next to an outline. Without a valid outline, nothing changes.
   *
   * @param gc context to change; the caller saves it before and restores it after drawing
   * @param localPoints corners as fractions of the rectangle
   * @param rectX left edge of the element in pixels
   * @param rectY top edge of the element in pixels
   * @param rectW width of the element in pixels
   * @param rectH height of the element in pixels
   */
  static void clipToLocalPolygon(GraphicsContext gc, List<BoundsPointCodec.Point> localPoints, double rectX, double rectY, double rectW, double rectH) {
    if (!hasPolygon(localPoints)) return;
    gc.beginPath();
    for (int i = 0; i < localPoints.size(); i++) {
      BoundsPointCodec.Point point = localPoints.get(i);
      double x = rectX + rectW * point.x();
      double y = rectY + rectH * point.y();
      if (i == 0) gc.moveTo(x, y);
      else gc.lineTo(x, y);
    }
    gc.closePath();
    CanvasClips.clipPath(gc);
  }

  /**
   * Draws the line of an outline with the current stroke. Without a valid outline, nothing is drawn.
   *
   * @param gc context to draw on
   * @param localPoints corners as fractions of the rectangle
   * @param rectX left edge of the element in pixels
   * @param rectY top edge of the element in pixels
   * @param rectW width of the element in pixels
   * @param rectH height of the element in pixels
   */
  static void strokeLocalPolygon(GraphicsContext gc, List<BoundsPointCodec.Point> localPoints, double rectX, double rectY, double rectW, double rectH) {
    if (!hasPolygon(localPoints)) return;
    gc.beginPath();
    for (int i = 0; i < localPoints.size(); i++) {
      BoundsPointCodec.Point point = localPoints.get(i);
      double x = rectX + rectW * point.x();
      double y = rectY + rectH * point.y();
      if (i == 0) gc.moveTo(x, y);
      else gc.lineTo(x, y);
    }
    gc.closePath();
    gc.stroke();
  }
}
