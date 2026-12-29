package com.jvn.hub;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.LinearGradientPaint;

import javax.swing.JPanel;

/**
 * A Swing panel with a vertical color gradient as its background.
 *
 * <p>{@link JvnHub} uses it for the window's root and for the footer. The panel reports itself as not opaque,
 * because it paints the gradient itself before Swing draws the rest; Swing therefore also repaints what is
 * behind it. The colors are fixed for the life of the panel.
 */
final class GradientPanel extends JPanel {
  private final Color top;
  private final Color bottom;

  /** Creates a panel that fades from {@code top} to {@code bottom}. */
  GradientPanel(LayoutManager layout, Color top, Color bottom) {
    super(layout);
    this.top = top;
    this.bottom = bottom;
    setOpaque(false);
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setPaint(new LinearGradientPaint(
        0f,
        0f,
        0f,
        Math.max(1f, getHeight()),
        new float[] {0f, 1f},
        new Color[] {top, bottom}));
    g2.fillRect(0, 0, getWidth(), getHeight());
    g2.dispose();
    super.paintComponent(g);
  }
}
