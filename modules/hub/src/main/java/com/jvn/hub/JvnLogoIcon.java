package com.jvn.hub;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;

import javax.swing.Icon;

/**
 * Vector logomark for the JVN engine, fully painted with no PNG dependency.
 * Renders "JVN" in bold sans-serif with the same white-to-gray treatment used
 * by the editor and launcher wordmark.
 */
final class JvnLogoIcon implements Icon {
  private static final Color WORDMARK_TOP = Color.decode("#ffffff");
  private static final Color WORDMARK_HIGH = Color.decode("#cfd8df");
  private static final Color WORDMARK_DARK = Color.decode("#7c8791");
  private static final Color WORDMARK_FLASH = Color.decode("#f9fbfc");
  private static final Color WORDMARK_MID = Color.decode("#9da8b2");
  private static final Color WORDMARK_LOW = Color.decode("#eef3f7");
  private static final Color WORDMARK_BOTTOM = Color.decode("#59636d");

  private final int width;
  private final int height;

  /** Creates the logo in this size. */
  JvnLogoIcon(int width, int height) {
    this.width = width;
    this.height = height;
  }

  @Override public int getIconWidth()  { return width; }
  @Override public int getIconHeight() { return height; }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    g2.translate(x, y);

    int jvnSize = Math.max(18, Math.round(height * 0.72f));
    Font jvnFont = new Font(Font.SANS_SERIF, Font.BOLD, jvnSize);
    g2.setFont(jvnFont);
    String jvn = "JVN";
    GlyphVector glyphs = jvnFont.createGlyphVector(g2.getFontRenderContext(), jvn);
    Rectangle bounds = glyphs.getPixelBounds(g2.getFontRenderContext(), 0, 0);
    double tx = (width - bounds.getWidth()) / 2.0 - bounds.getX();
    double ty = (height - bounds.getHeight()) / 2.0 - bounds.getY() - Math.max(1.0, height * 0.03);
    Shape wordmark = AffineTransform.getTranslateInstance(tx, ty).createTransformedShape(glyphs.getOutline());
    Rectangle shapeBounds = wordmark.getBounds();

    paintBrushSwipe(g2, width, height);

    g2.setColor(new Color(0, 0, 0, 95));
    g2.translate(0, Math.max(1, height * 0.05));
    g2.fill(wordmark);
    g2.translate(0, -Math.max(1, height * 0.05));

    LinearGradientPaint gradient = new LinearGradientPaint(
        0f, (float) shapeBounds.getMinY(),
        0f, (float) shapeBounds.getMaxY(),
        new float[] {0f, 0.14f, 0.27f, 0.42f, 0.58f, 0.76f, 1f},
        new Color[] {
            WORDMARK_TOP,
            WORDMARK_HIGH,
            WORDMARK_DARK,
            WORDMARK_FLASH,
            WORDMARK_MID,
            WORDMARK_LOW,
            WORDMARK_BOTTOM
        });
    g2.setPaint(gradient);
    g2.fill(wordmark);

    g2.dispose();
  }

  /** Draws the orange brush stroke. */
  private static void paintBrushSwipe(Graphics2D g2, int width, int height) {
    Path2D main = new Path2D.Double();
    main.moveTo(width * 0.08, height * 0.76);
    main.curveTo(
        width * 0.24, height * 0.58,
        width * 0.47, height * 0.66,
        width * 0.88, height * 0.44);
    g2.setPaint(new LinearGradientPaint(
        0f, 0f,
        (float) width, 0f,
        new float[] {0f, 0.18f, 0.56f, 0.84f, 1f},
        new Color[] {
            new Color(255, 122, 26, 15),
            new Color(255, 143, 36, 118),
            new Color(242, 106, 33, 148),
            new Color(255, 179, 71, 78),
            new Color(255, 122, 26, 10)
        }));
    g2.setStroke(new BasicStroke(
        Math.max(7f, height * 0.22f),
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND));
    g2.draw(main);

    Path2D highlight = new Path2D.Double();
    highlight.moveTo(width * 0.17, height * 0.84);
    highlight.curveTo(
        width * 0.36, height * 0.70,
        width * 0.56, height * 0.74,
        width * 0.80, height * 0.58);
    g2.setColor(new Color(255, 179, 71, 55));
    g2.setStroke(new BasicStroke(
        Math.max(1.8f, height * 0.045f),
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND));
    g2.draw(highlight);

    Path2D texture = new Path2D.Double();
    texture.moveTo(width * 0.12, height * 0.64);
    texture.curveTo(
        width * 0.33, height * 0.50,
        width * 0.57, height * 0.55,
        width * 0.92, height * 0.32);
    g2.setColor(new Color(243, 107, 33, 40));
    g2.setStroke(new BasicStroke(
        Math.max(2.4f, height * 0.07f),
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND));
    g2.draw(texture);
  }
}
