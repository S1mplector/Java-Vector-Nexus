package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.performance.PerformanceChart;
import com.jvn.performance.PerformanceChart.Metric;
import com.jvn.performance.PerformanceChart.Range;
import com.jvn.performance.PerformanceChart.Sample;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import java.nio.file.Path;
import java.util.Optional;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.transform.Scale;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class EditorPerformanceGraphFxTest {
  @Test
  void rangesUseElapsedTimeAndIndependentPeaks() {
    var chart = new PerformanceChart(false);
    for (int i = 0; i <= 1200; i++) {
      chart.add(new Sample(i * 300L, i == 0 ? 1 : i == 300 ? .9 : i == 1050 ? .8 : .2,
          i, 2048, 60, 60, i % 100 == 0 ? 1 : 0));
    }
    assertEquals(.8, chart.peak(Metric.CPU).cpu());
    assertEquals(1200, chart.peak(Metric.HEAP).heapMiB());
    assertTrue(chart.summary().contains("GC 3"));
    chart.setRange(Range.SHORT);
    assertEquals(.2, chart.peak(Metric.CPU).cpu());
    assertEquals(330000, chart.nearest(0).time());
    chart.setRange(Range.LONG);
    assertEquals(.9, chart.peak(Metric.CPU).cpu());
    assertEquals(60000, chart.nearest(0).time());
    chart.clear();
    assertNull(chart.nearest(1));
    chart.add(new Sample(0, -1, 200, -1, 60, 60, -1));
    assertNull(chart.peak(Metric.CPU));
    assertTrue(chart.summary().contains("GC —"));
  }

  @Test
  void keyboardOpensLiveDetailAndChipsStayInSync() throws Exception {
    FxToolkit.runFx(() -> {
      var graph = new EditorPerformanceGraph("Game");
      new Scene(graph, 320, 70);
      var cpu = new Label("CPU");
      var heap = new Label("Heap");
      graph.connect(cpu, heap, new Label("FPS"));
      try {
        graph.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
        var window = javafx.stage.Window.getWindows().stream().filter(w -> w instanceof Stage stage
            && "Game performance".equals(stage.getTitle())).findFirst().orElseThrow();
        var controls = window.getScene().getRoot().lookupAll(".toggle-button");
        var five = controls.stream().map(ToggleButton.class::cast)
            .filter(b -> b.getText().equals("5 min")).findFirst().orElseThrow();
        five.fire();
        assertTrue(five.isSelected());
        cpu.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.SPACE, false, false, false, false));
        assertEquals(.5, heap.getOpacity());
        cpu.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.SPACE, false, false, false, false));
        assertEquals(1, heap.getOpacity());
        for (int i = 0; i <= 300; i++) {
          double spike = Math.pow(Math.max(0, Math.sin(i * 0.14)), 16);
          graph.pushSample(new Sample(i * 1000L, 0.2 + 0.06 * Math.sin(i * 0.8) + 0.42 * spike,
              410 + (i % 112) * 2, 1000, 58 - 12 * spike, 60, i > 0 && i % 112 == 0 ? 1 : 0));
        }
        String output = System.getenv("JVN_GRAPH_DETAIL");
        if (output != null) {
          var preview = window.getScene().snapshot(null);
          ImageIO.write(SwingFXUtils.fromFXImage(preview, null), "png", Path.of(output).toFile());
        }
        assertTrue(window.getScene().getRoot().lookupAll(".label").stream()
            .anyMatch(node -> node instanceof Label l && l.getText().contains("GC 2")));
      } finally {
        graph.closeDetails();
      }
      return null;
    });
  }

  @Test
  void rendersHistoryAtToolbarWidth() throws Exception {
    FxToolkit.runFx(() -> {
      var graph = new EditorPerformanceGraph();
      var scene = new Scene(graph, 320, 70);
      scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/editor.css").toExternalForm());
      for (int i = 0; i < 240; i++) {
        double spike = Math.pow(Math.max(0, Math.sin(i * 0.14)), 16);
        graph.pushSample(new Sample(i * 250L, 0.19 + 0.06 * Math.sin(i * 0.8) + 0.42 * spike,
            400 + (i % 68) * 4, 1000, 60 * (0.97 - 0.19 * spike), 60, i > 0 && i % 68 == 0 ? 1 : 0));
      }
      var parameters = new SnapshotParameters();
      parameters.setTransform(new Scale(2, 2));
      var image = graph.snapshot(parameters, null);
      assertEquals(640, image.getWidth());
      assertEquals(140, image.getHeight());
      assertTrue(image.getPixelReader().getColor(320, 70).isOpaque());
      String output = System.getenv("JVN_GRAPH_PREVIEW");
      if (output != null) ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", Path.of(output).toFile());
      return null;
    });
  }

  /** The hover text used to stay where it first appeared, and nothing followed a drag. */
  @Test
  void hoverTextFollowsTheMouseAlsoWhileDragging() throws Exception {
    var stage = new Stage[1];
    try {
      var plot = FxToolkit.runFx(() -> {
        var graph = new EditorPerformanceGraph();
        for (int i = 0; i <= 60; i++) graph.pushSample(new Sample(i * 1000L, .2, 100, 1000, 60, 60, 0));
        stage[0] = new Stage();
        stage[0].setScene(new Scene(graph, 640, 70));
        stage[0].setX(100);
        stage[0].setY(100);
        stage[0].show();
        return graph.getChildrenUnmodifiable().get(0);
      });
      var first = hover(plot, MouseEvent.MOUSE_MOVED, 200);
      var second = hover(plot, MouseEvent.MOUSE_MOVED, 300);
      assertEquals(100, second.x() - first.x(), 1);
      assertNotEquals(first.text(), second.text());
      var dragged = hover(plot, MouseEvent.MOUSE_DRAGGED, 400);
      assertEquals(200, dragged.x() - first.x(), 1);
      assertNotEquals(second.text(), dragged.text());
      FxToolkit.runFx(() -> {
        plot.fireEvent(mouse(plot, MouseEvent.MOUSE_EXITED, 700));
        plot.fireEvent(mouse(plot, MouseEvent.MOUSE_DRAGGED, 700));
        assertTrue(shownTooltip().isEmpty());
        return null;
      });
      var back = hover(plot, MouseEvent.MOUSE_DRAGGED, 300);
      assertEquals(second.text(), back.text(), "Coming back with the button still held");
    } finally {
      FxToolkit.runFx(() -> {
        if (stage[0] != null) stage[0].close();
        return null;
      });
    }
  }

  @Test
  void hoverTextMovesToTheOtherSideAtTheEndOfTheScreen() {
    assertEquals(116, MouseReadout.beside(100, 200, 1000));
    assertEquals(684, MouseReadout.beside(900, 200, 1000));
  }

  private record Hover(double x, String text) {}

  /** Moves the mouse over the graph and returns the hover text, waiting for a delayed one. */
  private static Hover hover(Node plot, EventType<MouseEvent> type, double x) throws Exception {
    FxToolkit.runFx(() -> {
      plot.fireEvent(mouse(plot, type, x));
      return null;
    });
    for (int i = 0; i < 40; i++) {
      Thread.sleep(25);
      var found = FxToolkit.runFx(() -> {
        plot.getScene().getRoot().layout();
        return shownTooltip().map(tip -> new Hover(tip.getAnchorX(), tip.getText()));
      });
      if (found.isPresent()) return found.get();
    }
    throw new AssertionError("No hover text at " + x);
  }

  private static Optional<Tooltip> shownTooltip() {
    return Window.getWindows().stream().filter(Tooltip.class::isInstance).map(Tooltip.class::cast).findFirst();
  }

  private static MouseEvent mouse(Node plot, EventType<MouseEvent> type, double x) {
    var screen = plot.localToScreen(x, 30);
    boolean pressed = type == MouseEvent.MOUSE_DRAGGED;
    return new MouseEvent(type, x, 30, screen.getX(), screen.getY(), pressed ? MouseButton.PRIMARY : MouseButton.NONE,
        0, false, false, false, false, pressed, false, false, false, false, false, null);
  }
}
