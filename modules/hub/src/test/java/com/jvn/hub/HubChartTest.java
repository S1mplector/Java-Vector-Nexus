package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertTrue;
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
