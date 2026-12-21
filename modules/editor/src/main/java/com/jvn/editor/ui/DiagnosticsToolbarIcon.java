package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.CacheHint;
import javafx.scene.Group;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** Compact Aero-style vector artwork for the diagnostics command buttons. */
public final class DiagnosticsToolbarIcon extends Pane {
  public enum Kind {
    RESCAN,
    OPEN,
    PREVIOUS,
    NEXT,
    COPY_REPORT,
    CLEAR_FILTER,
    SORT_LINE,
    SORT_SEVERITY
  }

  private static final double SIZE = 20.0;
  private static final Color WHITE = Color.web("#f7fcff");
  private final Kind kind;

  private DiagnosticsToolbarIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.RESCAN : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("vns-diagnostics-command-icon");

    javafx.scene.Node artwork = switch (kind) {
      case RESCAN -> CommandArtwork.of(CommandIcon.Kind.REFRESH, SIZE);
      case OPEN -> CommandArtwork.of(CommandIcon.Kind.FOLDER, SIZE);
      case PREVIOUS -> CommandArtwork.of(CommandIcon.Kind.ARROW_LEFT, SIZE);
      case NEXT -> CommandArtwork.of(CommandIcon.Kind.ARROW_RIGHT, SIZE);
      case COPY_REPORT -> CommandArtwork.of(CommandIcon.Kind.COPY, SIZE);
      case CLEAR_FILTER -> clearFilter();
      case SORT_LINE -> sortLine();
      case SORT_SEVERITY -> sortSeverity();
    };
    if (artwork instanceof Group) artwork.setEffect(new DropShadow(2.2, 0, 1.0, Color.rgb(0, 0, 0, 0.52)));
    getChildren().setAll(artwork);
  }

  public static DiagnosticsToolbarIcon of(Kind kind) {
    return new DiagnosticsToolbarIcon(kind);
  }

  public Kind kind() {
    return kind;
  }

  private static Group clearFilter() {
    SVGPath funnel = filled(
        "M2.4 3.2 H17.1 L12.3 8.7 V14.2 L8.3 16.8 V8.7 Z",
        gradient("#dff4ff", "#5b9dc2"));
    funnel.setStroke(Color.web("#356b89"));
    funnel.setStrokeWidth(1.0);
    funnel.setStrokeLineJoin(StrokeLineJoin.ROUND);
    Line shine = line(4.3, 4.7, 14.7, 4.7, Color.rgb(255, 255, 255, 0.72), 0.8);
    Circle badge = new Circle(15.5, 14.8, 3.6, gradient("#ffb0ad", "#b83c42"));
    badge.setStroke(Color.web("#ffe7e6"));
    badge.setStrokeWidth(0.8);
    SVGPath x = stroked("M13.7 13 L17.3 16.6 M17.3 13 L13.7 16.6", WHITE, 1.35);
    return new Group(funnel, shine, badge, x);
  }

  private static Group sortLine() {
    Rectangle plate = roundedRect(
        2.2, 2.1, 15.6, 15.8, 2.1, gradient("#f3fbff", "#9bc5dc"), Color.web("#527b93"), 1.0);
    Line one = line(8.2, 6.1, 15.1, 6.1, Color.web("#416a82"), 1.15);
    Line two = line(8.2, 10.0, 13.6, 10.0, Color.web("#416a82"), 1.15);
    Line three = line(8.2, 13.9, 12.2, 13.9, Color.web("#416a82"), 1.15);
    Circle dotOne = new Circle(5.2, 6.1, 1.25, gradient("#9ad8f2", "#2b789e"));
    Circle dotTwo = new Circle(5.2, 10.0, 1.25, gradient("#9ad8f2", "#2b789e"));
    Circle dotThree = new Circle(5.2, 13.9, 1.25, gradient("#9ad8f2", "#2b789e"));
    return new Group(plate, one, two, three, dotOne, dotTwo, dotThree);
  }

  private static Group sortSeverity() {
    Rectangle plate = roundedRect(
        2.2, 2.1, 15.6, 15.8, 2.1, gradient("#f3fbff", "#9bc5dc"), Color.web("#527b93"), 1.0);
    Circle error = new Circle(5.3, 6.0, 1.7, gradient("#ffaca9", "#b8373f"));
    Circle warning = new Circle(5.3, 10.1, 1.7, gradient("#ffe39a", "#bd8420"));
    Circle info = new Circle(5.3, 14.2, 1.7, gradient("#9cdbf4", "#367ca2"));
    Line one = line(8.5, 6.0, 15.0, 6.0, Color.web("#557a8e"), 1.1);
    Line two = line(8.5, 10.1, 13.6, 10.1, Color.web("#557a8e"), 1.1);
    Line three = line(8.5, 14.2, 12.3, 14.2, Color.web("#557a8e"), 1.1);
    return new Group(plate, error, warning, info, one, two, three);
  }

  private static Circle jewel(double x, double y, double radius, String dark, String bright) {
    Circle circle = new Circle(x, y, radius, gradient(bright, dark));
    circle.setStroke(Color.web(bright).deriveColor(0, 0.72, 1.08, 0.9));
    circle.setStrokeWidth(1.0);
    circle.setEffect(new InnerShadow(2.0, Color.rgb(255, 255, 255, 0.2)));
    return circle;
  }

  private static Rectangle roundedRect(
      double x,
      double y,
      double width,
      double height,
      double radius,
      javafx.scene.paint.Paint fill,
      Color stroke,
      double strokeWidth) {
    Rectangle rectangle = new Rectangle(x, y, width, height);
    rectangle.setArcWidth(radius * 2);
    rectangle.setArcHeight(radius * 2);
    rectangle.setFill(fill);
    rectangle.setStroke(stroke);
    rectangle.setStrokeWidth(strokeWidth);
    return rectangle;
  }

  private static Line line(double x1, double y1, double x2, double y2, Color color, double width) {
    Line line = new Line(x1, y1, x2, y2);
    line.setStroke(color);
    line.setStrokeWidth(width);
    line.setStrokeLineCap(StrokeLineCap.ROUND);
    return line;
  }

  private static SVGPath filled(String path, javafx.scene.paint.Paint fill) {
    SVGPath shape = new SVGPath();
    shape.setContent(path);
    shape.setFill(fill);
    return shape;
  }

  private static SVGPath stroked(String path, Color color, double width) {
    SVGPath shape = new SVGPath();
    shape.setContent(path);
    shape.setFill(Color.TRANSPARENT);
    shape.setStroke(color);
    shape.setStrokeWidth(width);
    shape.setStrokeLineCap(StrokeLineCap.ROUND);
    shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
    return shape;
  }

  private static LinearGradient gradient(String top, String bottom) {
    return new LinearGradient(
        0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
        new Stop(0, Color.web(top)),
        new Stop(0.46, Color.web(top).deriveColor(0, 0.9, 1.08, 1)),
        new Stop(1, Color.web(bottom)));
  }
}
