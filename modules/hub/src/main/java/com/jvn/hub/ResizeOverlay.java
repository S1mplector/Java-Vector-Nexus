package com.jvn.hub;

import static com.jvn.hub.HubUiScale.*;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

import javax.swing.JComponent;
import javax.swing.JFrame;

/**
 * Shows the size of the window and of its content on top of the Hub while the user resizes it.
 *
 * <p>{@link JvnHub} makes the overlay visible when a resize begins, calls {@link #updateDimensions} for every
 * change and hides it when the resizing stops. The overlay covers the whole window with a tinted background,
 * but does nothing by itself: it has no timer and doesn't listen to the window.
 */
final class ResizeOverlay extends JComponent {
  private final JFrame owner;
  private String windowSize = "";
  private String contentSize = "";

  /** Creates a hidden overlay for the window. */
  ResizeOverlay(JFrame owner) {
    this.owner = owner;
    setOpaque(false);
    setVisible(false);
  }

  /** Reads the current size of the window and its content. */
  void updateDimensions() {
    windowSize = formatWindowPixels(owner.getWidth(), owner.getHeight());
    Component content = owner.getContentPane();
    contentSize = "CONTENT  " + formatWindowPixels(content.getWidth(), content.getHeight());
    repaint();
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    int width = getWidth();
    int height = getHeight();
    if (width <= 0 || height <= 0) return;
    Graphics2D g = (Graphics2D) graphics.create();
    try {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(new Color(30, 14, 2, 112));
      g.fillRect(0, 0, width, height);
      paintCloud(g, width * 0.18f, height * 0.35f, Math.max(width, height) * 0.46f, 86);
      paintCloud(g, width * 0.52f, height * 0.62f, Math.max(width, height) * 0.55f, 72);
      paintCloud(g, width * 0.84f, height * 0.28f, Math.max(width, height) * 0.40f, 64);
      paintCloud(g, width * 0.70f, height * 0.88f, Math.max(width, height) * 0.34f, 52);

      Font dimensionFont = getFont().deriveFont(Font.BOLD, uiFont(34f));
      g.setFont(dimensionFont);
      FontMetrics dimensionMetrics = g.getFontMetrics();
      int dimensionX = (width - dimensionMetrics.stringWidth(windowSize)) / 2;
      int baseline = height / 2 + dimensionMetrics.getAscent() / 3;
      g.setColor(new Color(0, 0, 0, 145));
      g.drawString(windowSize, dimensionX + ui(2), baseline + ui(3));
      g.setColor(Color.decode("#fff4e8"));
      g.drawString(windowSize, dimensionX, baseline);

      Font detailFont = getFont().deriveFont(Font.BOLD, uiFont(10f));
      g.setFont(detailFont);
      FontMetrics detailMetrics = g.getFontMetrics();
      int detailX = (width - detailMetrics.stringWidth(contentSize)) / 2;
      int detailBaseline = baseline + ui(24);
      g.setColor(new Color(255, 210, 168, 225));
      g.drawString(contentSize, detailX, detailBaseline);
    } finally {
      g.dispose();
    }
  }

  /** Draws a soft orange glow. {@code alpha} is its opacity in the center, from 0 to 255. */
  private static void paintCloud(Graphics2D g, float centerX, float centerY, float radius, int alpha) {
    float safeRadius = Math.max(1f, radius);
    g.setPaint(new RadialGradientPaint(
        new Point2D.Float(centerX, centerY),
        safeRadius,
        new float[] {0f, 0.45f, 1f},
        new Color[] {
            new Color(255, 145, 38, alpha),
            new Color(225, 91, 12, alpha / 2),
            new Color(116, 36, 0, 0)
        }));
    g.fill(new Ellipse2D.Float(
        centerX - safeRadius,
        centerY - safeRadius,
        safeRadius * 2f,
        safeRadius * 2f));
  }

  /** Returns a size as text. */
  static String formatWindowPixels(int width, int height) {
    return Math.max(0, width) + " × " + Math.max(0, height) + " px";
  }
}
