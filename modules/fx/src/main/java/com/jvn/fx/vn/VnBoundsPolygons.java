package com.jvn.fx.vn;

import java.util.List;

import com.jvn.core.ui.BoundsPointCodec;
import com.jvn.fx.ui.CanvasClips;

import javafx.scene.canvas.GraphicsContext;

/** Custom outlines that UI styles give to boxes and buttons, as fractions of the element's rectangle. */
final class VnBoundsPolygons {
  private VnBoundsPolygons() {}

  static List<BoundsPointCodec.Point> parseBoundsPoints(String raw) {
    List<BoundsPointCodec.Point> parsed = BoundsPointCodec.parse(raw);
    return parsed.size() >= 3 ? parsed : List.of();
  }

  static boolean hasPolygon(List<BoundsPointCodec.Point> points) {
    return points != null && points.size() >= 3;
  }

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
