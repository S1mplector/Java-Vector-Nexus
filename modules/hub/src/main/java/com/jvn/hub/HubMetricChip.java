package com.jvn.hub;

import static com.jvn.hub.HubTheme.BG_TOP;
import static com.jvn.hub.HubTheme.BORDER_NEUTRAL;
import static com.jvn.hub.HubTheme.FOCUS_RING;
import static com.jvn.hub.HubTheme.PANEL_BG_TOP;
import static com.jvn.hub.HubTheme.TEXT_MUTED;
import static com.jvn.hub.HubTheme.chromePaint;
import static com.jvn.hub.HubUiScale.ui;
import static com.jvn.hub.HubUiScale.uiFont;
import static com.jvn.hub.HubUiScale.uiPadding;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * A small box of the performance panel with a name at the left and its current value at the right.
 *
 * <p>{@link JvnHub} shows a row of them below the performance graph, for the processor, the Java heap, the
 * threads and the running task. The box has no value of its own: the caller keeps the label it passes in and
 * changes its text. Some boxes are connected to a line of the graph through {@link HubChart}; that isn't done
 * here.
 */
final class HubMetricChip extends JPanel {
  /**
   * Creates a box. A value that is too long for it ends in "..." and never covers the name.
   *
   * @param name short name of the value, which never changes
   * @param value label that shows the value; it becomes part of the box and is aligned to the right
   */
  HubMetricChip(String name, JLabel value) {
    super(new BorderLayout(ui(6), 0));
    setOpaque(false);
    setBorder(uiPadding(2, 7, 2, 7));
    JLabel label = new JLabel(name);
    label.setForeground(TEXT_MUTED);
    label.setFont(label.getFont().deriveFont(Font.BOLD, uiFont(8f)));
    add(label, BorderLayout.WEST);
    value.setHorizontalAlignment(SwingConstants.RIGHT);
    add(value, BorderLayout.CENTER);
  }

  /** Shortens a status such as "Running: Run Editor (Developer Mode)" to the name of the task. */
  static String taskName(String status) {
    return status.replaceFirst("^Running: ", "").replaceFirst(" \\((Developer|Safe|Developer \\+ Safe) Mode\\)$", "");
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    Graphics2D g = (Graphics2D) graphics.create();
    try {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setPaint(chromePaint(getHeight(), PANEL_BG_TOP, BG_TOP));
      g.fillRoundRect(0, 0, getWidth(), getHeight(), ui(5), ui(5));
      g.setColor(isFocusOwner() ? FOCUS_RING : BORDER_NEUTRAL);
      g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ui(5), ui(5));
    } finally {
      g.dispose();
    }
  }
}
