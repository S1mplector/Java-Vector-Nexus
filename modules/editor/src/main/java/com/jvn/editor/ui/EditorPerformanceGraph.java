package com.jvn.editor.ui;

import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Live CPU, heap, and FPS history for the editor toolbar. */
public final class EditorPerformanceGraph extends Region {
  public enum Series {
    CPU("#ffbd74"), HEAP("#6bcdf6"), FPS("#8ce381");

    private final Color color;

    Series(String color) {
      this.color = Color.web(color);
    }

    public Circle legendMarker() {
      Circle marker = new Circle(3.25, color);
      marker.getStyleClass().add("editor-perf-marker");
      marker.setMouseTransparent(true);
      return marker;
    }
  }

  private static final int HISTORY_SIZE = 240;
  private static final Color GRID_LINE = Color.web("#cedfff", 0.09);
  private static final Color GRID_AXIS = Color.web("#cedfff", 0.2);
  private static final Color SCALE_TEXT = Color.web("#a4b4c3");
  private static final Font SCALE_FONT = Font.font(9);
  private static final Color FACE_SHADOW = Color.web("#10161c");
  private static final LinearGradient FACE = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
      new Stop(0, Color.web("#101419")), new Stop(0.12, Color.web("#19222a")),
      new Stop(1, Color.web("#12181f")));
  private static final LinearGradient HEAP_FILL = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
      new Stop(0, Color.web("#6bcdf6", 0.19)), new Stop(1, Color.web("#6bcdf6", 0.015)));
  private static final Color GUIDE = Color.web("#e4f3ff", 0.78);
  private final Tooltip readings = new Tooltip();
  private double pointerX = Double.NaN;
  private int inspected = -1;
  private final Canvas canvas = new Canvas();
  private final double[] cpu = new double[HISTORY_SIZE];
  private final double[] heap = new double[HISTORY_SIZE];
  private final double[] fps = new double[HISTORY_SIZE];
  private int nextSample;
  private int sampleCount;

  public EditorPerformanceGraph() {
    getStyleClass().add("editor-perf-graph");
    setMinSize(160, USE_PREF_SIZE);
    setPrefSize(320, 70);
    setMaxHeight(USE_PREF_SIZE);
    canvas.setManaged(false);
    canvas.setMouseTransparent(true);
    getChildren().add(canvas);

    String description = "Recent CPU and heap use. FPS is plotted as a percentage of the editor's frame-rate target. "
        + "Latest samples are on the right.";
    setAccessibleText(description);
    readings.setText(description);
    readings.setShowDelay(javafx.util.Duration.millis(120));
    readings.setShowDuration(javafx.util.Duration.INDEFINITE);
    Tooltip.install(this, readings);
    setOnMouseMoved(event -> {
      pointerX = event.getX() - canvas.getLayoutX();
      int index = sampleAt(pointerX);
      if (index != inspected) redraw();
    });
    setOnMouseExited(event -> {
      pointerX = Double.NaN;
      if (inspected != -1) redraw();
    });
  }

  private double plotLeft() {
    return canvas.getWidth() >= 230 ? 34.5 : 7.5;
  }

  private double plotRight() {
    return Math.floor(canvas.getWidth()) - 8.5;
  }

  int sampleAt(double x) {
    if (!Double.isFinite(x) || x < plotLeft() || plotRight() <= plotLeft()) return -1;
    int age = (int) Math.round((plotRight() - x) * (HISTORY_SIZE - 1) / (plotRight() - plotLeft()));
    return age >= sampleCount ? -1 : (nextSample - 1 - Math.max(0, age) + HISTORY_SIZE) % HISTORY_SIZE;
  }

  public void pushSample(double cpuRatio, double heapRatio, double fpsRatio) {
    cpu[nextSample] = normalize(cpuRatio);
    heap[nextSample] = normalize(heapRatio);
    fps[nextSample] = normalize(fpsRatio);
    nextSample = (nextSample + 1) % HISTORY_SIZE;
    sampleCount = Math.min(sampleCount + 1, HISTORY_SIZE);
    redraw();
  }

  @Override
  protected void layoutChildren() {
    Insets insets = getInsets();
    canvas.relocate(insets.getLeft(), insets.getTop());
    canvas.setWidth(Math.max(0, getWidth() - insets.getLeft() - insets.getRight()));
    canvas.setHeight(Math.max(0, getHeight() - insets.getTop() - insets.getBottom()));
    redraw();
  }

  private void redraw() {
    double width = canvas.getWidth();
    double height = canvas.getHeight();
    if (width < 54 || height < 22) return;
    GraphicsContext g = canvas.getGraphicsContext2D();
    g.setFill(FACE);
    g.fillRect(0, 0, width, height);

    double left = plotLeft();
    double right = plotRight();
    double top = 8.5;
    double bottom = Math.floor(height) - 8.5;
    drawGrid(g, left, right, top, bottom);
    if (sampleCount == 0) return;

    double step = (right - left) / (HISTORY_SIZE - 1);
    double start = right - (sampleCount - 1) * step;
    inspected = sampleAt(pointerX);
    int index = inspected >= 0 ? inspected : (nextSample - 1 + HISTORY_SIZE) % HISTORY_SIZE;
    int age = (nextSample - 1 - index + HISTORY_SIZE) % HISTORY_SIZE;
    double x = right - age * step;
    if (inspected >= 0) {
      g.setStroke(GUIDE);
      g.strokeLine(x, top, x, bottom);
      readings.setText("CPU " + Math.round(cpu[inspected] * 100) + "%    Heap "
          + Math.round(heap[inspected] * 100) + "%    FPS "
          + Math.round(fps[inspected] * 100) + "% of target");
    } else {
      readings.setText(getAccessibleText());
    }
    drawTrace(g, heap, Series.HEAP.color, start, step, top, bottom, true);
    drawTrace(g, fps, Series.FPS.color, start, step, top, bottom, false);
    drawTrace(g, cpu, Series.CPU.color, start, step, top, bottom, false);
    drawMarker(g, x, bottom - fps[index] * (bottom - top), Series.FPS.color);
    drawMarker(g, x, bottom - heap[index] * (bottom - top), Series.HEAP.color);
    drawMarker(g, x, bottom - cpu[index] * (bottom - top), Series.CPU.color);
  }

  private static void drawMarker(GraphicsContext g, double x, double y, Color color) {
    g.setFill(FACE_SHADOW);
    g.fillOval(x - 3.5, y - 3.5, 7, 7);
    g.setFill(color);
    g.fillOval(x - 2.5, y - 2.5, 5, 5);
    g.setFill(Color.WHITE);
    g.fillOval(x - 1, y - 1, 2, 2);
  }

  private static void drawGrid(GraphicsContext g, double left, double right, double top, double bottom) {
    g.setLineWidth(1);
    g.setLineCap(StrokeLineCap.BUTT);
    g.setStroke(GRID_LINE);
    for (int column = 1; column <= 6; column++) {
      double x = Math.floor(left + (right - left) * column / 6) + 0.5;
      g.strokeLine(x, top, x, bottom);
    }
    for (int row = 0; row <= 4; row++) {
      double y = Math.floor(top + (bottom - top) * row / 4) + 0.5;
      g.setStroke(row % 2 == 0 ? GRID_AXIS : GRID_LINE);
      g.strokeLine(left, y, right, y);
    }
    if (left > 30) {
      g.setFont(SCALE_FONT);
      g.setTextAlign(TextAlignment.RIGHT);
      g.setFill(SCALE_TEXT);
      g.fillText("100%", left - 5, top + 3);
      g.fillText("50%", left - 5, (top + bottom) / 2 + 3);
      g.fillText("0%", left - 5, bottom + 3);
    }
  }

  private void drawTrace(GraphicsContext g, double[] samples, Color color,
                         double start, double step, double top, double bottom, boolean fill) {
    int oldest = (nextSample - sampleCount + HISTORY_SIZE) % HISTORY_SIZE;
    double range = bottom - top;
    g.beginPath();
    g.moveTo(start, bottom - samples[oldest] * range);
    for (int offset = 1; offset < sampleCount; offset++) {
      int index = (oldest + offset) % HISTORY_SIZE;
      g.lineTo(start + offset * step, bottom - samples[index] * range);
    }
    g.setLineCap(StrokeLineCap.ROUND);
    g.setLineJoin(StrokeLineJoin.ROUND);
    g.setStroke(color);
    g.setGlobalAlpha(0.14);
    g.setLineWidth(4);
    g.stroke();
    g.setGlobalAlpha(1);
    g.setLineWidth(1.5);
    g.stroke();

    if (fill && sampleCount > 1) {
      g.lineTo(plotRight(), bottom);
      g.lineTo(start, bottom);
      g.closePath();
      g.setFill(HEAP_FILL);
      g.fill();
    }
  }

  private static double normalize(double ratio) {
    return Double.isFinite(ratio) ? Math.clamp(ratio, 0, 1) : 0;
  }
}
