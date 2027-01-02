package com.jvn.hub;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.Icon;

/** The same painted wordmark as the editor, also available to the standalone JDK launcher. */
final class JvnLogoIcon implements Icon {
  private static final BufferedImage LOGO = loadLogo();
  private final int width;
  private final int height;

  JvnLogoIcon(int width, int height) {
    this.width = width;
    this.height = height;
  }

  private static BufferedImage loadLogo() {
    try (var stream = JvnLogoIcon.class.getResourceAsStream("/com/jvn/artwork/jvn_logo.png")) {
      if (stream == null) throw new IllegalStateException("Missing JVN wordmark");
      return ImageIO.read(stream);
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read JVN wordmark", e);
    }
  }

  @Override public int getIconWidth() { return width; }
  @Override public int getIconHeight() { return height; }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2 = (Graphics2D) g.create();
    try {
      g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      int w = Math.min(width, height * 2);
      int h = w / 2;
      g2.drawImage(LOGO, x + (width - w) / 2, y + (height - h) / 2, w, h, null);
    } finally {
      g2.dispose();
    }
  }
}
