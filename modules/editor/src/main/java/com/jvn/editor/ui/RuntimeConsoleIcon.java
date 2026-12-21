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
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ToggleButton;

/** Purpose-built vector artwork for the runtime window command strip. */
public final class RuntimeConsoleIcon extends Pane {
  public enum Kind {
    RUN,
    STOP,
    CLEAR,
    COPY,
    BUILD_OUTPUT,
    AUTO_SCROLL,
    WORD_WRAP,
    LAUNCH_OPTIONS
  }

  private static final double SIZE = 24.0;
  private static final Color BRIGHT = Color.web("#f4fbff");
  private final Kind kind;

  private RuntimeConsoleIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.RUN : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("runtime-console-command-icon");

    javafx.scene.Node artwork = switch (kind) {
      case RUN -> CommandArtwork.of(CommandIcon.Kind.PLAY, SIZE);
      case STOP -> CommandArtwork.of(CommandIcon.Kind.STOP, SIZE);
      case CLEAR -> clear();
      case COPY -> CommandArtwork.of(CommandIcon.Kind.COPY, SIZE);
      case BUILD_OUTPUT -> buildOutput();
      case AUTO_SCROLL -> autoScroll();
      case WORD_WRAP -> wordWrap();
      case LAUNCH_OPTIONS -> CommandArtwork.of(CommandIcon.Kind.OPTIONS, SIZE);
    };
    if (artwork instanceof Group) artwork.setEffect(new DropShadow(2.8, 0, 1.1, Color.rgb(0, 0, 0, 0.76)));
    getChildren().setAll(artwork);
  }

  public static RuntimeConsoleIcon of(Kind kind) {
    return new RuntimeConsoleIcon(kind);
  }

  public Kind kind() {
    return kind;
  }

  /**
   * Applies the same icon-owned hover/press treatment used by welcome-chip Aero icons.
   * The surrounding JavaFX button remains visually transparent.
   */
  public void installButtonTreatment(ButtonBase button) {
    if (button == null) return;
    if (!button.getStyleClass().contains("runtime-console-aero-button")) {
      button.getStyleClass().add("runtime-console-aero-button");
    }
    button.hoverProperty().addListener((obs, wasHovered, hovered) -> updateButtonEffect(button));
    button.pressedProperty().addListener((obs, wasPressed, pressed) -> updateButtonEffect(button));
    if (button instanceof ToggleButton toggle) {
      toggle.selectedProperty().addListener((obs, wasSelected, selected) -> updateButtonEffect(button));
    }
    updateButtonEffect(button);
  }

  private void updateButtonEffect(ButtonBase button) {
    Color accent = accentFor(kind);
    boolean selected = button instanceof ToggleButton toggle && toggle.isSelected();
    if (button.isPressed()) {
      setScaleX(0.94);
      setScaleY(0.94);
      setEffect(new DropShadow(4.0, accent.deriveColor(0, 0.85, 0.9, 0.72)));
    } else if (button.isHover()) {
      setScaleX(1.06);
      setScaleY(1.06);
      setEffect(new DropShadow(9.0, accent.deriveColor(0, 1.08, 1.15, 0.92)));
    } else if (selected) {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(new DropShadow(6.0, accent.deriveColor(0, 0.95, 1.05, 0.72)));
    } else {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(null);
    }
  }

  private static Color accentFor(Kind kind) {
    return switch (kind) {
      case RUN -> Color.web("#75e69e");
      case STOP -> Color.web("#f294ac");
      case CLEAR -> Color.web("#79c7e9");
      case COPY, BUILD_OUTPUT, WORD_WRAP -> Color.web("#9ad9ff");
      case AUTO_SCROLL -> Color.web("#70e0c0");
      case LAUNCH_OPTIONS -> Color.web("#f3b963");
    };
  }

  private static Group clear() {
    SVGPath wipedLines = stroked(
        "M2.5 18.6 H8.2 M2.5 21 H11.2",
        Color.web("#6f8794"),
        1.05);
    wipedLines.setOpacity(0.72);

    SVGPath sleeve = filled(
        "M4.4 15.2 L9.7 8.6 L16.3 13.8 L11.2 20.5 H7.4 L4.3 18.1 Q3.2 17.2 4.4 15.2 Z",
        gradient("#79c7e9", "#245b78"));
    sleeve.setStroke(Color.web("#bcecff"));
    sleeve.setStrokeWidth(1.0);
    sleeve.setStrokeLineJoin(StrokeLineJoin.ROUND);

    SVGPath rubber = filled(
        "M9.7 8.6 L13.1 4.3 Q14 3.1 15.2 4 L20.2 7.9 Q21.3 8.8 20.4 10 L16.3 13.8 Z",
        gradient("#ffd4df", "#e36f91"));
    rubber.setStroke(Color.web("#fff0f4"));
    rubber.setStrokeWidth(1.0);
    rubber.setStrokeLineJoin(StrokeLineJoin.ROUND);

    Line band = line(9.7, 8.6, 16.3, 13.8, Color.web("#f7fbff"), 1.1);
    Line shine = line(14.1, 5.3, 18.9, 9.1, Color.rgb(255, 255, 255, 0.48), 0.8);
    Circle crumbOne = new Circle(13.4, 19.4, 0.75, Color.web("#f2a2b6"));
    Circle crumbTwo = new Circle(15.8, 20.7, 0.5, Color.web("#9fd9ef"));
    return new Group(wipedLines, sleeve, rubber, band, shine, crumbOne, crumbTwo);
  }

  private static Group buildOutput() {
    Rectangle console =
        roundedRect(2.4, 3.5, 19.2, 17.0, 2.8, gradient("#34302a", "#141312"), Color.web("#d2b47a"), 1.15);
    SVGPath bricks = stroked(
        "M5.3 8.1 H10.8 M13 8.1 H18.7 M5.3 11.9 H8.4 M10.5 11.9 H18.7 M5.3 15.7 H12.5",
        Color.web("#f5c46b"),
        1.45);
    Circle signal = new Circle(18.0, 16.1, 1.55, Color.web("#7fdfa2"));
    signal.setEffect(new DropShadow(3.0, Color.web("#48cf78")));
    return new Group(console, bricks, signal);
  }

  private static Group autoScroll() {
    Rectangle terminal =
        roundedRect(3.0, 2.8, 18.0, 18.4, 2.8, gradient("#243945", "#111b21"), Color.web("#80bad9"), 1.15);
    Line top = line(6.1, 7.0, 14.8, 7.0, Color.web("#93c9e5"), 1.25);
    Line middle = line(6.1, 10.1, 12.4, 10.1, Color.web("#688ea3"), 1.15);
    SVGPath arrow = stroked("M15.9 9.3 V16.6 M12.9 13.8 L15.9 16.8 L18.9 13.8", BRIGHT, 1.6);
    return new Group(terminal, top, middle, arrow);
  }

  private static Group wordWrap() {
    Rectangle page =
        roundedRect(3.2, 3.0, 17.6, 18.0, 2.5, gradient("#37313d", "#18141d"), Color.web("#c598d4"), 1.1);
    Line first = line(6.1, 7.4, 17.7, 7.4, Color.web("#dfb8ea"), 1.25);
    Line second = line(6.1, 10.8, 15.8, 10.8, Color.web("#b98cc7"), 1.2);
    SVGPath wrap = stroked(
        "M6.1 14.3 H15.8 A2.4 2.4 0 0 1 18.2 16.7 A2.4 2.4 0 0 1 15.8 19.1 H12.8 M14.8 17.1 L12.7 19.1 L14.8 21.1",
        BRIGHT,
        1.35);
    return new Group(page, first, second, wrap);
  }

  private static Circle jewel(double x, double y, double radius, String dark, String bright) {
    Circle circle = new Circle(x, y, radius, gradient(bright, dark));
    circle.setStroke(Color.web(bright).deriveColor(0, 0.68, 1.12, 0.92));
    circle.setStrokeWidth(1.15);
    circle.setEffect(new InnerShadow(2.2, Color.rgb(255, 255, 255, 0.22)));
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

  private static SVGPath stroked(String content, Color color, double width) {
    SVGPath path = new SVGPath();
    path.setContent(content);
    path.setFill(Color.TRANSPARENT);
    path.setStroke(color);
    path.setStrokeWidth(width);
    path.setStrokeLineCap(StrokeLineCap.ROUND);
    path.setStrokeLineJoin(StrokeLineJoin.ROUND);
    return path;
  }

  private static SVGPath filled(String content, javafx.scene.paint.Paint fill) {
    SVGPath path = new SVGPath();
    path.setContent(content);
    path.setFill(fill);
    return path;
  }

  private static Line line(
      double startX, double startY, double endX, double endY, Color color, double width) {
    Line line = new Line(startX, startY, endX, endY);
    line.setStroke(color);
    line.setStrokeWidth(width);
    line.setStrokeLineCap(StrokeLineCap.ROUND);
    return line;
  }

  private static LinearGradient gradient(String top, String bottom) {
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
