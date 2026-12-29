package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertTrue;
import com.jvn.performance.PerformanceChart;
import com.jvn.performance.PerformanceChart.Metric;
import com.jvn.performance.PerformanceChart.Sample;
import java.awt.BorderLayout;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class HubChartTest {
  @Test void graphiteSurfaceKeepsTheInsetShadowAndHighlight() {
    var chart = new PerformanceChart(true);
    var image = new BufferedImage(350, 160, BufferedImage.TYPE_INT_RGB);
    var g = image.createGraphics();
    try { chart.paint(g, 350, 160, -1); } finally { g.dispose(); }
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        int rgb = image.getRGB(x, y);
        assertTrue((rgb & 0xff) == ((rgb >> 8) & 0xff) && (rgb & 0xff) == ((rgb >> 16) & 0xff),
            "Empty graph, grid and labels should be neutral gray");
      }
    }
    int highlight = image.getRGB(5, 14) & 0xff;
    assertTrue(highlight > (image.getRGB(5, 2) & 0xff));
    assertTrue(highlight > (image.getRGB(5, 152) & 0xff));
  }

  @Test void showsSmallLoadsAndKeepsTaskActivityOutOfTheUsagePlot() {
    var chart = new PerformanceChart(true);
    for (int i = 0; i <= 60; i++) {
      if (i > 25 && i < 35) continue;
      chart.add(new Sample(i * 1000L, .005, 10, 4000, i < 45 ? 1 : 0, 1, 0));
    }
    var image = new BufferedImage(350, 78, BufferedImage.TYPE_INT_ARGB);
    var g = image.createGraphics();
    try { chart.paint(g, 350, 78, -1); } finally { g.dispose(); }
    assertTrue(chart.tooltip(350, 142, false).contains("CPU 0.50%"));
    assertTrue(chart.nearest(.5) == null);
    // A half-percent load lands midway up the 1% axis.
    var cpu = new java.awt.Color(image.getRGB(142, 34));
    assertTrue(cpu.getRed() > 200 && cpu.getRed() > cpu.getBlue());
    for (int y = 0; y < 78; y++) {
      var pixel = new java.awt.Color(image.getRGB(142, y));
      if (pixel.getGreen() > pixel.getBlue() && pixel.getGreen() > pixel.getRed()) {
        assertTrue(y > 60, "Task activity must stay below the usage plot");
      }
    }
    assertTrue(new java.awt.Color(image.getRGB(142, 67)).getGreen() > 150);
    assertTrue(new java.awt.Color(image.getRGB(192, 67)).getGreen() < 40);
    assertTrue(new java.awt.Color(image.getRGB(292, 67)).getGreen() < 100);
  }

  @Test void lineFollowsTheMouseWhileDragging() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      var graph = new HubChart();
      graph.setSize(360, 60);
      graph.doLayout();
      for (int i = 0; i <= 60; i++) graph.push(new Sample(i * 1000L, .1, 200, 400, 0, 1, 0));
      var plot = (JComponent) graph.getComponent(0);
      var none = picture(graph);
      drag(plot, 200, 20);
      var inside = picture(graph);
      assertTrue(!java.util.Arrays.equals(none, inside));
      drag(plot, 200, 200);
      assertTrue(java.util.Arrays.equals(none, picture(graph)), "No line while the mouse is outside");
      drag(plot, 200, 20);
      assertTrue(java.util.Arrays.equals(inside, picture(graph)), "Coming back with the button still held");
    });
  }

  private static void drag(JComponent plot, int x, int y) {
    plot.dispatchEvent(new MouseEvent(plot, MouseEvent.MOUSE_DRAGGED, 1, MouseEvent.BUTTON1_DOWN_MASK, x, y, 0, false));
  }

  private static int[] picture(HubChart graph) {
    var image = new BufferedImage(360, 60, BufferedImage.TYPE_INT_ARGB);
    var g = image.createGraphics();
    try { graph.paint(g); } finally { g.dispose(); }
    return image.getRGB(0, 0, 360, 60, null, 0, 360);
  }

  @Test void rendersActivityAndIsolatesHubMetrics() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      var graph = new HubChart();
      var chip = new JPanel(new BorderLayout());
      chip.add(new JLabel("CPU"), BorderLayout.WEST);
      graph.connect(chip, Metric.CPU);
      graph.setSize(360, 60);
      graph.doLayout();
      graph.push(new Sample(0, .1, 200, 400, 0, 1, 0));
      graph.push(new Sample(1000, .3, 160, 400, 1, 1, 2));
      var plot = (JComponent) graph.getComponent(0);
      var hover = new MouseEvent(plot, MouseEvent.MOUSE_MOVED, 1, 0, 352, 20, 0, false);
      assertTrue(plot.getToolTipText(hover).contains("Task Active"));
      assertTrue(plot.getToolTipText(hover).contains("GC +2"));
      chip.getActionMap().get("activate").actionPerformed(null);
      assertTrue(plot.getToolTipText(hover).contains("CPU 30%"));
      assertTrue(!plot.getToolTipText(hover).contains("Heap"));
      chip.getActionMap().get("activate").actionPerformed(null);
      var image = new BufferedImage(360, 60, BufferedImage.TYPE_INT_ARGB);
      var g = image.createGraphics();
      try { graph.paint(g); } finally { g.dispose(); }
      assertTrue(image.getRGB(352, 8) != image.getRGB(1, 1));
    });
  }
}
