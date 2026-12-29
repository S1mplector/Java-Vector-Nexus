package com.jvn.hub;

import com.jvn.performance.PerformanceChart;
import com.jvn.performance.PerformanceChart.Metric;
import com.jvn.performance.PerformanceChart.Range;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import javax.swing.*;

/** Swing adapter for the same chart used in the editor and game inspector. */
final class HubChart extends JPanel {
  private final PerformanceChart chart = new PerformanceChart(true);
  private final Plot compact = new Plot();
  private final EnumMap<Metric, JLabel> labels = new EnumMap<>(Metric.class);
  private final EnumMap<Metric, JToggleButton> toggles = new EnumMap<>(Metric.class);
  private final JLabel stats = new JLabel();
  private JDialog window;

  HubChart() {
    super(new BorderLayout());
    add(compact);
    compact.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    compact.addMouseListener(new MouseAdapter() {
      @Override public void mouseClicked(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) expand();
      }
    });
    bind(compact, this::expand);
  }

  private static void bind(JComponent target, Runnable action) {
    target.setFocusable(true);
    target.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "activate");
    target.getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "activate");
    target.getActionMap().put("activate", new AbstractAction() {
      @Override public void actionPerformed(java.awt.event.ActionEvent event) { action.run(); }
    });
  }

  JPanel connect(JPanel chip, Metric metric) {
    JLabel label = (JLabel) ((BorderLayout) chip.getLayout()).getLayoutComponent(BorderLayout.WEST);
    labels.put(metric, label);
    label.setForeground(metric.color);
    chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    chip.setToolTipText("Click to isolate " + metric.label + " or restore all traces");
    chip.addMouseListener(new MouseAdapter() {
      @Override public void mouseClicked(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) isolate(metric);
      }
    });
    bind(chip, () -> isolate(metric));
    return chip;
  }

  private void isolate(Metric metric) {
    chart.isolate(metric);
    toggles.forEach((key, toggle) -> toggle.setSelected(chart.visible(key)));
    labels.forEach((key, label) -> label.setForeground(chart.visible(key) ? key.color : Color.GRAY));
    refresh();
  }

  void push(PerformanceChart.Sample sample) {
    chart.add(sample);
    refresh();
  }

  private void refresh() {
    compact.repaint();
    if (window != null && window.isShowing()) {
      stats.setText(chart.summary());
      window.repaint();
    }
  }

  JPanel buildControls() {
    var controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 8));
    controls.setBackground(HubTheme.PANEL_BG);
    for (Metric metric : new Metric[]{Metric.CPU, Metric.HEAP, Metric.TASK}) {
      var toggle = HubButtons.flatToggle(metric.label, chart.visible(metric), metric.color);
      toggle.addActionListener(e -> isolate(metric));
      toggles.put(metric, toggle);
      controls.add(toggle);
    }
    controls.add(Box.createHorizontalStrut(8));
    var group = new ButtonGroup();
    for (Range range : Range.values()) {
      var toggle = HubButtons.flatToggle(range.toString(), chart.range() == range);
      toggle.addActionListener(e -> { chart.setRange(range); refresh(); });
      group.add(toggle);
      controls.add(toggle);
    }
    return controls;
  }

  private void expand() {
    if (window == null) {
      window = new JDialog(SwingUtilities.getWindowAncestor(this), "Hub performance");
      window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
      var controls = buildControls();
      var footer = new JPanel(new BorderLayout());
      footer.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
      footer.add(stats, BorderLayout.NORTH);
      footer.setBackground(HubTheme.PANEL_BG);
      stats.setForeground(new Color(0xf0f0f0));
      var key = new JLabel("○ Peak    ▾ Garbage collection    ·    Green strip: active task    ·    Scale: CPU and JVM heap %");
      key.setForeground(new Color(0xc5c5c5));
      footer.add(key);
      window.add(controls, BorderLayout.NORTH);
      window.add(new Plot());
      window.add(footer, BorderLayout.SOUTH);
      int width = Math.max(620, controls.getPreferredSize().width + 16);
      window.setMinimumSize(new Dimension(width, 310));
      window.setSize(Math.max(760, width), 380);
      window.setLocationRelativeTo(this);
    }
    window.setVisible(true);
    window.toFront();
    refresh();
  }

  void closeDetails() { if (window != null) window.dispose(); }

  @Override public void removeNotify() {
    closeDetails();
    super.removeNotify();
  }

  private final class Plot extends JComponent {
    private int mouse = -1;
    Plot() {
      setToolTipText("Click for details");
      var listener = new MouseAdapter() {
        @Override public void mouseMoved(MouseEvent e) { mouse = contains(e.getPoint()) ? e.getX() : -1; repaint(); }
        @Override public void mouseDragged(MouseEvent e) { mouseMoved(e); }
        @Override public void mouseExited(MouseEvent e) { mouse = -1; repaint(); }
      };
      addMouseMotionListener(listener);
      addMouseListener(listener);
    }
    @Override public String getToolTipText(MouseEvent e) { return chart.tooltip(getWidth(), e.getX(), this != compact); }
    @Override protected void paintComponent(Graphics graphics) {
      var g = (Graphics2D) graphics.create();
      try { chart.paint(g, getWidth(), getHeight(), mouse); }
      finally { g.dispose(); }
    }
  }
}
