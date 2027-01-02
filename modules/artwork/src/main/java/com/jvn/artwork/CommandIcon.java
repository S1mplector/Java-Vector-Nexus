package com.jvn.artwork;

import java.awt.AlphaComposite;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.Icon;

/**
 * Shared watercolor commands. Swing paints the same transparent artwork the editor uses for JavaFX.
 * Keep these resources in the artwork source set so the standalone Hub needs only the JDK.
 */
public final class CommandIcon implements Icon {
  /** The pictures that can be drawn. */
  public enum Kind {
    EDITOR, LAUNCHER, BUILD, SHORTCUT, UPDATE, TESTS, OPTIONS, MORE, CANCEL, QUIT,
    DEVELOPER, DEVELOPER_ACTIVE, SAFE, SAFE_ACTIVE, DIAGNOSTICS, ABOUT, DOCUMENTATION,
    PLAY, EDIT, CHECK, REFRESH, STOP, CLOSE, HELP, WARNING, ERROR, PENDING, RUNNING, IDLE,
    BOX, BOX_CHECKED, RADIO, RADIO_CHECKED, ARROW_UP, ARROW_DOWN, ARROW_LEFT, ARROW_RIGHT,
    DOCUMENT, FOLDER, IMAGE, JAVA, PLUGIN, PLUGIN_DISABLED, PLUGIN_ALERT, INSTALL, COPY, TRASH, SAVE, EXPORT, RECEIPT
  }

  private static final Map<String, List<BufferedImage>> PAINTINGS = new ConcurrentHashMap<>();

  private static List<BufferedImage> load(String name) {
    String resource = "watercolor/" + name + ".png";
    try (InputStream stream = CommandIcon.class.getResourceAsStream(resource)) {
      if (stream == null) throw new IllegalStateException("Missing icon " + resource);
      BufferedImage painting = ImageIO.read(stream);
      if (painting == null) throw new IllegalStateException("Unreadable icon " + resource);
      // Pre-filter once so fine strokes survive at 14px without losing detail on HiDPI screens.
      List<BufferedImage> levels = new ArrayList<>();
      levels.add(painting);
      for (int side = painting.getWidth() / 2; side >= 8; side /= 2) {
        BufferedImage reduced = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = reduced.createGraphics();
        try {
          g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
          g.drawImage(painting, 0, 0, side, side, null);
        } finally {
          g.dispose();
        }
        levels.add(reduced);
        painting = reduced;
      }
      return levels;
    } catch (IOException ex) {
      throw new IllegalStateException("Cannot read icon " + resource, ex);
    }
  }

  private final Kind kind;
  private final int size;

  /** Creates an icon. A size below 1 counts as 1. */
  private CommandIcon(Kind kind, int size) {
    this.kind = kind;
    this.size = Math.max(1, size);
  }

  /**
   * Returns an icon.
   *
   * @param size width and height, at least 1
   */
  public static CommandIcon of(Kind kind, int size) {
    return new CommandIcon(kind, size);
  }

  /**
   * Draws an icon into a new transparent image.
   *
   * @param size width and height of the image, at least 1
   */
  public static BufferedImage image(Kind kind, int size) {
    BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = image.createGraphics();
    try {
      of(kind, size).paintIcon(null, g, 0, 0);
    } finally {
      g.dispose();
    }
    return image;
  }

  /**
   * Returns the icon of a check box or radio button. It follows whether the button that it is drawn on is
   * selected.
   *
   * @param radio whether it is for a radio button
   */
  public static Icon selection(boolean radio, int size) {
    CommandIcon off = of(radio ? Kind.RADIO : Kind.BOX, size);
    CommandIcon on = of(radio ? Kind.RADIO_CHECKED : Kind.BOX_CHECKED, size);
    return new Icon() {
      @Override public int getIconWidth() { return off.getIconWidth(); }
      @Override public int getIconHeight() { return off.getIconHeight(); }
      @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
        boolean selected = component instanceof AbstractButton button && button.isSelected();
        (selected ? on : off).paintIcon(component, graphics, x, y);
      }
    };
  }

  @Override public int getIconWidth() { return size; }
  @Override public int getIconHeight() { return size; }

  @Override
  public void paintIcon(Component component, Graphics graphics, int x, int y) {
    Graphics2D g = (Graphics2D) graphics.create();
    try {
      g.translate(x, y);
      if (component != null && !component.isEnabled() && g.getComposite() instanceof AlphaComposite alpha) {
        g.setComposite(alpha.derive(alpha.getAlpha() * 0.47f));
      }
      Kind artwork = kind == Kind.ARROW_RIGHT && component instanceof javax.swing.JMenu
          && !component.getComponentOrientation().isLeftToRight() ? Kind.ARROW_LEFT : kind;
      paint(g, artwork.name().toLowerCase(Locale.ROOT).replace('_', '-'), size);
    } finally {
      g.dispose();
    }
  }

  private static void paint(Graphics2D g, String name, int size) {
    var transform = g.getTransform();
    double pixels = size * Math.hypot(transform.getScaleX(), transform.getShearY());
    var levels = PAINTINGS.computeIfAbsent(name, CommandIcon::load);
    BufferedImage source = levels.get(0);
    for (BufferedImage level : levels) {
      if (level.getWidth() < pixels) break;
      source = level;
    }
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g.drawImage(source, 0, 0, size, size, null);
  }

  /** Rotate one painted brushstroke through the Hub's original twelve animation frames. */
  public static void paintSpinner(Graphics2D source, int x, int y, int size, int phase) {
    Graphics2D g = (Graphics2D) source.create();
    try {
      g.translate(x, y);
      g.rotate(Math.floorMod(phase, 12) * Math.PI / 6, size / 2.0, size / 2.0);
      paint(g, "spinner", size);
    } finally {
      g.dispose();
    }
  }
}
