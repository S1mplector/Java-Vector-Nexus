package com.jvn.editor.ui;

import com.jvn.performance.PerformanceChart;
import com.jvn.performance.PerformanceChart.Metric;
import com.jvn.performance.PerformanceChart.Range;
import com.jvn.performance.PerformanceChart.Sample;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

/**
 * A graph of processor load, memory and frame rate, for the editor and the run console. A click opens a larger
 * one in a window of its own, where a range of time can be chosen. Both show the same measurements, which the
 * owner passes to {@link #pushSample(double, double, double, double, double, long)} regularly.
 *
 * <p>{@link PerformanceChart} does the drawing with AWT. Use this class only on the JavaFX thread.
 */
public final class EditorPerformanceGraph extends Region {
  private final PerformanceChart chart = new PerformanceChart(false);
  private final Plot compact = new Plot();
  private final EnumMap<Metric, Label> chips = new EnumMap<>(Metric.class);
  /** Name of the measured program for titles, {@code Editor} or {@code Game}. */
  private final String process;
  /** The window with the large graph and its controls, or {@code null} while it is closed. */
  private Stage window;
  private Plot detail;
  private Label stats;
  private final EnumMap<Metric, ToggleButton> toggles = new EnumMap<>(Metric.class);
  private final EnumMap<Range, ToggleButton> ranges = new EnumMap<>(Range.class);

  /** Creates a graph for the editor itself. */
  public EditorPerformanceGraph() { this("Editor"); }

  /**
   * Creates a graph for a program.
   *
   * @param process name for titles
   */
  EditorPerformanceGraph(String process) {
    this.process = process;
    getStyleClass().add("editor-perf-graph");
    setMinSize(120, USE_PREF_SIZE);
    setPrefSize(320, 70);
    setMaxHeight(USE_PREF_SIZE);
    compact.setManaged(false);
    setAccessibleText(process + " performance history");
    getChildren().add(compact);
    activate(this, "Open " + process + " performance history and choose a time range", this::expand);
  }

  /**
   * Makes a node work like a button for mouse and keyboard.
   *
   * @param node the node
   * @param help explanation for screen readers
   * @param action what a click, Enter or Space does
   */
  private static void activate(Region node, String help, Runnable action) {
    node.setCursor(javafx.scene.Cursor.HAND);
    node.setFocusTraversable(true);
    node.setAccessibleHelp(help);
    node.setOnMouseClicked(e -> {
      if (e.getButton() == MouseButton.PRIMARY && e.isStillSincePress()) action.run();
    });
    node.setOnKeyPressed(e -> {
      if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
        action.run();
        e.consume();
      }
    });
  }

  /**
   * Connects labels with current values that are shown elsewhere. Each gets the color of its curve, and a click
   * on it shows only that curve or all of them again.
   */
  public void connect(Label cpu, Label heap, Label fps) {
    chips.put(Metric.CPU, cpu);
    chips.put(Metric.HEAP, heap);
    chips.put(Metric.FPS, fps);
    chips.forEach((metric, chip) -> {
      chip.setGraphic(new Circle(3.25, Color.rgb(metric.color.getRed(), metric.color.getGreen(), metric.color.getBlue())));
      activate(chip, "Isolate " + metric.label + " or restore all traces", () -> isolate(metric));
    });
  }

  /** Shows only one curve, or all of them if it is already the only one. */
  private void isolate(Metric metric) {
    chart.isolate(metric);
    chips.forEach((key, chip) -> chip.setOpacity(chart.visible(key) ? 1 : 0.5));
    refresh();
  }

  /**
   * Adds a measurement with the current time and draws the graph.
   *
   * @param cpu processor load, 0 through 1
   * @param heapMiB memory in use in mebibytes
   * @param maxMiB memory limit in mebibytes
   * @param fps frames per second
   * @param target frame rate that should be reached
   * @param gc garbage collections since the last measurement; a negative number means unknown
   */
  public void pushSample(double cpu, double heapMiB, double maxMiB, double fps, double target, long gc) {
    pushSample(new Sample(PerformanceChart.now(), cpu, heapMiB, maxMiB, fps, target, gc));
  }

  /** Adds a measurement and draws the graph. */
  void pushSample(Sample sample) {
    chart.add(sample);
    refresh();
  }

  /** Removes all measurements, for example before another run. */
  void clear() {
    chart.clear();
    refresh();
  }

  /** Draws the small graph and, if it is open, the large one with its text and buttons. */
  private void refresh() {
    compact.draw();
    if (detail == null) return;
    detail.draw();
    stats.setText(chart.summary());
    toggles.forEach((metric, button) -> button.setSelected(chart.visible(metric)));
    ranges.forEach((range, button) -> button.setSelected(chart.range() == range));
  }

  /** Closes the window with the large graph, if it is open. */
  void closeDetails() {
    if (window != null) window.close();
  }

  /** Opens the window with the large graph, or brings it to the front. */
  private void expand() {
    compact.leave();
    if (window != null) {
      window.setIconified(false);
      window.toFront();
      return;
    }
    window = new Stage();
    if (getScene() != null) window.initOwner(getScene().getWindow());
    window.setTitle(process + " performance");
    detail = new Plot();
    detail.expanded = true;
    detail.setMinSize(240, 150);
    VBox.setVgrow(detail, Priority.ALWAYS);
    stats = new Label();
    var bar = new HBox(6);
    for (Metric metric : Metric.values()) {
      if (metric == Metric.TASK) continue;
      var button = new ToggleButton(metric.label);
      button.setGraphic(new Circle(4, Color.rgb(metric.color.getRed(), metric.color.getGreen(), metric.color.getBlue())));
      button.setOnAction(e -> isolate(metric));
      toggles.put(metric, button);
      bar.getChildren().add(button);
    }
    var space = new Region();
    HBox.setHgrow(space, Priority.ALWAYS);
    bar.getChildren().add(space);
    for (Range range : Range.values()) {
      var button = new ToggleButton(range.toString());
      button.setOnAction(e -> { chart.setRange(range); refresh(); });
      ranges.put(range, button);
      bar.getChildren().add(button);
    }
    var key = new Label("○ Peak     ▾ Garbage collection     ·     Select a metric to isolate it. Select it again to restore all.");
    key.getStyleClass().add("sidebar-tool-subtitle");
    var scale = new Label(process.equals("Game")
        ? "CPU usage   ·   Heap / JVM limit (visible peak on older games)   ·   FPS / 60"
        : "CPU usage   ·   Heap / JVM limit   ·   FPS / editor target");
    scale.getStyleClass().add("sidebar-tool-subtitle");
    scale.setWrapText(true);
    key.setWrapText(true);
    var root = new VBox(10, bar, detail, stats, key, scale);
    root.setPadding(new Insets(14));
    root.getStyleClass().addAll("sidebar-tool-root", "performance-detail");
    var scene = new Scene(root, 760, 380);
    EditorTheme.apply(scene);
    window.setScene(scene);
    window.setMinWidth(570);
    window.setMinHeight(330);
    window.setOnHidden(e -> {
      detail = null;
      window = null;
      stats = null;
      toggles.clear();
      ranges.clear();
    });
    refresh();
    window.show();
  }

  @Override protected void layoutChildren() {
    var insets = getInsets();
    compact.resizeRelocate(insets.getLeft(), insets.getTop(),
        Math.max(0, getWidth() - insets.getLeft() - insets.getRight()),
        Math.max(0, getHeight() - insets.getTop() - insets.getBottom()));
  }

  /** Draws the chart into a picture and shows the values under the mouse. */
  private final class Plot extends Region {
    private final ImageView view = new ImageView();
    private final MouseReadout readout = new MouseReadout();
    /** The picture, which is reused until the size changes. */
    private BufferedImage buffer;
    private WritableImage pixels;
    /** Horizontal position of the mouse within the plot, or -1. */
    private double mouse = -1;
    /** Whether this is the plot in the large window. */
    private boolean expanded;

    /** Creates a plot that follows the mouse. */
    Plot() {
      view.setManaged(false);
      getChildren().add(view);
      setOnMouseMoved(this::follow);
      setOnMouseDragged(this::follow);
      setOnMouseExited(e -> leave());
    }

    /** Selects the sample under the mouse. A drag also reports positions outside of the graph. */
    private void follow(MouseEvent e) {
      if (!contains(e.getX(), e.getY())) {
        leave();
        return;
      }
      mouse = e.getX();
      draw();
      readout.follow(this, e);
    }

    /** Ends the selection of a sample. */
    private void leave() {
      mouse = -1;
      readout.hide();
      requestLayout();
    }

    @Override protected void layoutChildren() { draw(); }

    /**
     * Draws the chart. On screens with a scale above 100 percent, it is painted at twice the size so that it
     * stays sharp. Very small plots stay empty.
     */
    void draw() {
      int w = (int) getWidth(), h = (int) getHeight();
      if (w < 54 || h < 22) return;
      int scale = getScene() != null && getScene().getWindow() != null
          && getScene().getWindow().getOutputScaleX() > 1 ? 2 : 1;
      if (buffer == null || buffer.getWidth() != w * scale || buffer.getHeight() != h * scale) {
        buffer = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB_PRE);
        pixels = null;
      }
      var g = buffer.createGraphics();
      try {
        g.scale(scale, scale);
        chart.paint(g, w, h, mouse);
      } finally {
        g.dispose();
      }
      pixels = SwingFXUtils.toFXImage(buffer, pixels);
      view.setImage(pixels);
      view.setFitWidth(w);
      view.setFitHeight(h);
      readout.setText(chart.tooltip(w, mouse, expanded));
    }
  }
}
