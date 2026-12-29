package com.jvn.editor.ui;

import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** Shapes shared by the vector icons. */
final class IconShapes {
  private IconShapes() {}

  /**
   * Creates a rectangle with round corners.
   *
   * @param radius radius of the corners, not the diameter that JavaFX expects
   */
  static Rectangle roundedRect(
      double x,
      double y,
      double width,
      double height,
      double radius,
      Paint fill,
      Paint stroke,
      double strokeWidth) {
    Rectangle rectangle = new Rectangle(x, y, width, height);
    rectangle.setArcWidth(radius * 2);
    rectangle.setArcHeight(radius * 2);
    rectangle.setFill(fill);
    rectangle.setStroke(stroke);
    rectangle.setStrokeWidth(strokeWidth);
    return rectangle;
  }

  /** Creates a line with round ends. */
  static Line line(double startX, double startY, double endX, double endY, Paint color, double width) {
    Line line = new Line(startX, startY, endX, endY);
    line.setStroke(color);
    line.setStrokeWidth(width);
    line.setStrokeLineCap(StrokeLineCap.ROUND);
    return line;
  }

  /**
   * Creates a path that is only drawn as a line, with round ends and corners.
   *
   * @param content the path in the form of SVG
   */
  static SVGPath stroked(String content, Paint color, double width) {
    SVGPath path = new SVGPath();
    path.setContent(content);
    path.setFill(Color.TRANSPARENT);
    path.setStroke(color);
    path.setStrokeWidth(width);
    path.setStrokeLineCap(StrokeLineCap.ROUND);
    path.setStrokeLineJoin(StrokeLineJoin.ROUND);
    return path;
  }

  /**
   * Creates a path with round ends and corners. The caller sets its colors.
   *
   * @param content the path in the form of SVG
   */
  static SVGPath roundedPath(String content) {
    SVGPath path = new SVGPath();
    path.setContent(content);
    path.setStrokeLineCap(StrokeLineCap.ROUND);
    path.setStrokeLineJoin(StrokeLineJoin.ROUND);
    return path;
  }

  /** Creates a gradient from top to bottom between two web colors. */
  static LinearGradient verticalGradient(String top, String bottom) {
    return new LinearGradient(
        0,
        0,
        0,
        1,
        true,
        CycleMethod.NO_CYCLE,
        new Stop(0, Color.web(top)),
        new Stop(1, Color.web(bottom)));
  }
}
