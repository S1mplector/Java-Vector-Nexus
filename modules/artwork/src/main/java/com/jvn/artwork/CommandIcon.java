package com.jvn.artwork;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.AbstractButton;
import javax.swing.Icon;

/**
 * The glossy icons of the editor and the Engine Hub, drawn with Java2D at any size.
 *
 * <p>Every icon is painted from shapes on a grid of 24 by 24 units and then scaled, so it stays sharp on
 * screens with any scaling. Buttons and menus of the Hub use it directly as a Swing {@link Icon}; the editor
 * turns {@link #image} into a JavaFX picture. If the component that shows an icon is disabled, the icon is
 * drawn faintly.
 *
 * <p>To add an icon, add a {@link Kind}, a method that draws it and a line in {@link #paint}. The shapes should
 * be built from {@link #surface}, {@link #filled} and {@link #mark}, so that all icons share the same light.
 * This source folder is compiled into both the editor and the Hub.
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

  /**
   * The colors of a glossy surface.
   *
   * @param shine color where the light falls
   * @param color main color
   * @param shade color of the dark side
   * @param edge color of the outline
   */
  private record Finish(Color shine, Color color, Color shade, Color edge) {}

  private static final Finish GLASS = finish(0xecfaff, 0x68cfff, 0x12649b, 0x24485e);
  private static final Finish BLUE = finish(0xbcefff, 0x039cef, 0x003782, 0x193d61);
  private static final Finish SCREEN = finish(0x49779b, 0x204866, 0x10263e, 0x102b42);
  private static final Finish TEAL = finish(0xc5fff6, 0x00c5bf, 0x005667, 0x174d55);
  private static final Finish GREEN = finish(0xe0ffbe, 0x7ccf15, 0x126114, 0x254d2d);
  private static final Finish GOLD = finish(0xffedb0, 0xffcb42, 0xcc7410, 0x79481b);
  private static final Finish ORANGE = finish(0xffe9b0, 0xf49b50, 0xb6532c, 0x743827);
  private static final Finish RED = finish(0xffd3be, 0xff4426, 0x960618, 0x732832);
  private static final Finish VIOLET = finish(0xeee1ff, 0xa17df5, 0x4d2794, 0x3d365c);
  private static final Finish SILVER = finish(0xf5fcff, 0xa6bccb, 0x627783, 0x3c505e);
  private static final Finish PAPER = finish(0xffffff, 0xe8f4fb, 0xb9d2e4, 0x56778f);
  private static final Finish SLATE = finish(0xb1bfca, 0x758694, 0x43515e, 0x283743);
  private static final Color WHITE = Color.WHITE;
  private static final Color INK = color(0x233f56);
  private static final Color LIGHT_INK = color(0x54819b);
  private static final Color GLINT = new Color(255, 255, 255, 175);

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
      prepare(g, x, y, size);
      if (component != null && !component.isEnabled() && g.getComposite() instanceof AlphaComposite alpha) {
        g.setComposite(alpha.derive(alpha.getAlpha() * 0.47f));
      }
      Kind artwork = kind == Kind.ARROW_RIGHT && component instanceof javax.swing.JMenu
          && !component.getComponentOrientation().isLeftToRight() ? Kind.ARROW_LEFT : kind;
      paint(g, artwork);
    } finally {
      g.dispose();
    }
  }

  /**
   * Draws one step of the progress animation.
   *
   * @param phase number of the step; the animation repeats after 12
   */
  public static void paintSpinner(Graphics2D source, int x, int y, int size, int phase) {
    Graphics2D g = (Graphics2D) source.create();
    try {
      prepare(g, x, y, size);
      surface(g, oval(2.5, 2.5, 19, 19), SCREEN);
      for (int i = 0; i < 12; i++) {
        double angle = Math.toRadians(i * 30 - 90);
        double dx = Math.cos(angle);
        double dy = Math.sin(angle);
        int age = Math.floorMod(phase - i, 12);
        Color glow = new Color(173, 234, 255, 255 - age * 18);
        line(g, glow, age == 0 ? 2.25f : 1.65f,
            12 + dx * 5.2, 12 + dy * 5.2, 12 + dx * 7.4, 12 + dy * 7.4);
      }
    } finally {
      g.dispose();
    }
  }

  /**
   * Moves and scales the graphics so that an icon can be drawn with coordinates from 0 to 24, and turns on
   * smooth edges.
   */
  private static void prepare(Graphics2D g, int x, int y, int size) {
    g.translate(x, y);
    g.scale(size / 24.0, size / 24.0);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
  }

  /** Draws one icon on the grid of 24 by 24 units. */
  private static void paint(Graphics2D g, Kind kind) {
    switch (kind) {
      case EDITOR -> editor(g);
      case LAUNCHER -> rocket(g);
      case BUILD -> build(g);
      case SHORTCUT -> shortcut(g);
      case UPDATE -> transfer(g, false);
      case REFRESH -> refresh(g);
      case TESTS -> clipboard(g);
      case OPTIONS -> settings(g);
      case MORE -> more(g);
      case CANCEL -> stopSign(g, false);
      case STOP -> stopSign(g, true);
      case QUIT -> power(g);
      case DEVELOPER, DEVELOPER_ACTIVE -> terminal(g, kind == Kind.DEVELOPER_ACTIVE);
      case SAFE, SAFE_ACTIVE -> shield(g, kind == Kind.SAFE_ACTIVE);
      case DIAGNOSTICS -> diagnostics(g);
      case ABOUT, HELP, CHECK, ERROR, PLAY, RUNNING, PENDING, IDLE -> jewel(g, kind);
      case DOCUMENTATION -> book(g);
      case EDIT -> pencil(g);
      case CLOSE -> close(g);
      case WARNING -> warning(g);
      case BOX, BOX_CHECKED -> box(g, kind == Kind.BOX_CHECKED);
      case RADIO, RADIO_CHECKED -> radio(g, kind == Kind.RADIO_CHECKED);
      case ARROW_UP -> chevron(g, 0);
      case ARROW_RIGHT -> chevron(g, Math.PI / 2);
      case ARROW_DOWN -> chevron(g, Math.PI);
      case ARROW_LEFT -> chevron(g, -Math.PI / 2);
      case DOCUMENT -> page(g);
      case FOLDER -> folder(g);
      case IMAGE -> picture(g);
      case JAVA -> java(g);
      case PLUGIN, PLUGIN_DISABLED, PLUGIN_ALERT -> plugin(g, kind);
      case INSTALL -> transfer(g, true);
      case COPY -> copy(g);
      case TRASH -> trash(g);
      case SAVE -> disk(g);
      case EXPORT -> export(g);
      case RECEIPT -> receipt(g);
    }
  }

  /** Draws a screen with a pencil. */
  private static void editor(Graphics2D g) {
    surface(g, polygon(9, 14, 14, 14, 15, 20, 7, 20), SLATE);
    surface(g, oval(4, 18.5, 14, 3), SILVER);
    surface(g, rounded(1.7, 2.6, 20, 14.8, 2.4), SILVER);
    surface(g, rounded(3, 4, 17.4, 11.4, .9), BLUE);
    Path2D wave = path(3.5, 13);
    wave.curveTo(10, 14, 11, 8, 19.8, 8);
    draw(g, wave, GLINT, 1);
    badge(g, 3.2, 3.4, 20.5, CommandIcon::stylus);
  }

  /** Draws a rocket that flies to the upper right. */
  private static void rocket(Graphics2D g) {
    surface(g, polygon(7, 13, 2, 21.7, 11.8, 17), ORANGE);
    filled(g, polygon(8, 14, 4.5, 19.5, 10.4, 16.8), color(0xfffc92));
    surface(g, polygon(3, 10, 12, 7, 17, 12, 14, 21, 12, 21, 11, 16, 8, 13, 3, 12), RED);
    Path2D hull = path(6.6, 13);
    hull.curveTo(10, 5, 15, 2.6, 21.6, 2.1);
    hull.curveTo(21.3, 9, 18.5, 14, 10.8, 17.3);
    hull.closePath();
    surface(g, hull, PAPER);
    surface(g, polygon(15.7, 3.5, 21.5, 2.2, 20.4, 8.1), RED);
    surface(g, oval(11.4, 7.3, 5.2, 5.2), BLUE);
    line(g, SLATE.shade(), 1.6f, 6.7, 13.7, 10.2, 17.2);
  }

  /** Draws a red toolbox with a hammer. */
  private static void build(Graphics2D g) {
    draw(g, rounded(5.7, 6.5, 8.5, 5, 2), SILVER.color(), 2);
    surface(g, rounded(2, 10, 17.5, 11.2, 2), RED);
    surface(g, rounded(2, 9, 17.5, 5.2, 2), RED);
    line(g, RED.edge(), .85f, 3, 14.3, 18, 14.3);
    for (int x : new int[]{5, 13}) {
      surface(g, rounded(x, 12.6, 2.9, 4.2, .8), SILVER);
      line(g, INK, .65f, x + .9, 15.3, x + 2, 15.3);
    }
    surface(g, polygon(12, 7, 15, 5, 22, 16.6, 19, 18.7), GOLD);
    Path2D hammer = path(7, 8);
    hammer.quadTo(8, 4, 16, 2);
    hammer.lineTo(19, 6.1);
    hammer.lineTo(16.2, 8);
    hammer.lineTo(15, 7.4);
    hammer.lineTo(11, 10);
    hammer.closePath();
    surface(g, hammer, SILVER);
  }

  /** Draws a folder with the bent arrow of a shortcut. */
  private static void shortcut(Graphics2D g) {
    folder(g);
    surface(g, rounded(1.8, 10.6, 11.8, 11, 2), PAPER);
    Path2D arrow = path(3.8, 19.9);
    arrow.quadTo(3.8, 14, 8.4, 14);
    arrow.lineTo(8.4, 12);
    arrow.lineTo(12, 15.4);
    arrow.lineTo(8.4, 18.6);
    arrow.lineTo(8.4, 16.6);
    arrow.quadTo(5.6, 16.4, 3.8, 19.9);
    filled(g, arrow, BLUE.shade());
  }

  /**
   * Draws an arrow that points down into a tray.
   *
   * @param install whether the arrow is blue, for installing, instead of green, for updating
   */
  private static void transfer(Graphics2D g, boolean install) {
    surface(g, polygon(2, 15, 5, 11.8, 19, 11.8, 22, 15, 21, 20.5, 3, 20.5), SLATE);
    surface(g, rounded(2, 14, 20, 7, 2.4), SILVER);
    surface(g, rounded(3.6, 15.6, 16.8, 3.6, 1.7), SCREEN);
    filled(g, oval(17.7, 16.6, 1.7, 1.7), color(0xadf189));
    surface(g, polygon(8.3, 2.1, 15.7, 2.1, 15.7, 9.5, 20, 9.5,
        12, 17.2, 4, 9.5, 8.3, 9.5), install ? BLUE : GREEN);
  }

  /** Two glass arrows, with the light falling from above on both halves. */
  private static void refresh(Graphics2D g) {
    Path2D sky = path(1.97, 10.52);
    sky.curveTo(3.17, 2.38, 12.0, -1.35, 18.85, 4.65);
    sky.lineTo(21.52, 2.74);
    sky.quadTo(22.12, 2.33, 22, 3.1);
    sky.lineTo(20.92, 10.75);
    sky.quadTo(20.85, 11.34, 20.25, 11.22);
    sky.lineTo(12.78, 9.51);
    sky.quadTo(12.08, 9.35, 12.68, 8.93);
    sky.lineTo(15.18, 7.15);
    sky.curveTo(10.85, 4.37, 5.35, 6.37, 2.54, 10.72);
    sky.quadTo(1.8, 11.74, 1.97, 10.52);
    sky.closePath();
    Shape leaf = AffineTransform.getRotateInstance(Math.PI, 12, 12).createTransformedShape(sky);

    glassArrow(g, sky, 1.9f, color(0x06447f),
        new Color[]{color(0x61eeff), color(0x009ff4), color(0x0046b1), color(0x00cdff)});
    glassArrow(g, leaf, 12.8f, color(0x216029),
        new Color[]{color(0xd7ff5f), color(0x87db00), color(0x198200), color(0xc3ff20)});

    // Curved reflections follow the bend of the two ribbons.
    Path2D upper = path(3.26, 7.55);
    upper.curveTo(5.69, 1.36, 13.36, .06, 18.8, 5.14);
    upper.lineTo(21.6, 3.22);
    upper.lineTo(21.15, 6.49);
    upper.curveTo(14.14, 6.04, 9.4, 2.04, 3.26, 7.55);
    Path2D lower = path(3.5, 13.24, 11.03, 14.95, 8.17, 16.95);
    lower.curveTo(11.93, 19.71, 18.47, 19.1, 21.39, 13.67);
    lower.curveTo(17.75, 22.13, 8.82, 16.18, 2.99, 17.75);
    shine(g, upper, 2, 8);
    shine(g, lower, 13, 19);

    // Narrow highlights inside the bevel, independent of the background.
    Path2D skyLight = path(5.0, 5.32);
    skyLight.curveTo(7.63, 1.99, 12.29, 1.06, 16.29, 3.7);
    skyLight.curveTo(11.83, 1.99, 8.03, 2.98, 5.0, 5.32);
    filled(g, skyLight, WHITE);
    Path2D leafLight = path(3.9, 13.68, 9.32, 14.94, 5.36, 14.6);
    leafLight.quadTo(3.92, 14.44, 3.36, 16.03);
    leafLight.lineTo(3.61, 13.88);
    leafLight.quadTo(3.64, 13.62, 3.9, 13.68);
    filled(g, leafLight, WHITE);
    Path2D glint = path(9.21, 20.86);
    glint.curveTo(12.58, 21.95, 16.63, 21.2, 19.41, 17.94);
    glint.curveTo(17.17, 21.51, 12.61, 22.46, 9.21, 20.86);
    filled(g, glint, GLINT);
  }

  private static void glassArrow(Graphics2D g, Shape arrow, float top, Color edge, Color[] glass) {
    g.translate(0, .37);
    draw(g, arrow, new Color(0, 22, 42, 39), 1.11f);
    g.translate(0, -.37);
    draw(g, arrow, edge, .91f);
    g.setPaint(new LinearGradientPaint(0, top, 0, top + 9.25f,
        new float[]{0, .32f, .66f, 1}, glass));
    g.fill(arrow);
    g.setPaint(new LinearGradientPaint(0, top, 0, top + 9.25f,
        new float[]{0, .32f, .68f, 1}, new Color[]{WHITE, new Color(235, 255, 255, 188),
            new Color(224, 255, 253, 75), new Color(230, 255, 255, 202)}));
    g.setStroke(stroke(.35f));
    g.draw(arrow);
  }

  private static void shine(Graphics2D g, Shape reflection, float top, float bottom) {
    g.setPaint(new LinearGradientPaint(0, top, 0, bottom, new float[]{0, .58f, 1},
        new Color[]{new Color(255, 255, 255, 186), new Color(255, 255, 255, 100), new Color(255, 255, 255, 0)}));
    g.fill(reflection);
  }

  /** Draws a clipboard with two ticked lines. */
  private static void clipboard(Graphics2D g) {
    surface(g, rounded(4, 3.8, 16, 18, 2.5), GOLD);
    surface(g, rounded(6, 5, 12, 15, 1.2), PAPER);
    surface(g, rounded(8, 2, 8, 4.5, 2), SILVER);
    draw(g, path(8.1, 10, 9.5, 11.7, 12.1, 8.9), GREEN.shade(), 1.45f);
    draw(g, path(8.1, 15.7, 9.5, 17.4, 12.1, 14.6), GREEN.shade(), 1.45f);
    line(g, LIGHT_INK, 1.1f, 13.6, 10.6, 16.5, 10.6);
    line(g, LIGHT_INK, 1.1f, 13.6, 16.3, 16.5, 16.3);
  }

  /** Draws a gear. */
  private static void settings(Graphics2D g) {
    Path2D gear = new Path2D.Double();
    for (int i = 0; i < 32; i++) {
      double angle = (i - .5) * Math.PI / 16;
      double radius = i % 4 < 2 ? 10.3 : 7.8;
      double x = 12 + radius * Math.cos(angle);
      double y = 12 + radius * Math.sin(angle);
      if (i == 0) gear.moveTo(x, y);
      else gear.lineTo(x, y);
    }
    gear.closePath();
    surface(g, gear, SILVER);
    surface(g, oval(5.8, 5.8, 12.4, 12.4), SLATE);
    surface(g, oval(7.5, 7.5, 9, 9), BLUE);
    for (int i = 0; i < 4; i++) {
      double angle = Math.PI / 4 + i * Math.PI / 2;
      filled(g, oval(11.45 + 5.4 * Math.cos(angle), 11.45 + 5.4 * Math.sin(angle), 1.1, 1.1), WHITE);
    }
  }

  /** Draws a button with three dots. */
  private static void more(Graphics2D g) {
    surface(g, rounded(1.8, 5, 20.4, 14, 5), SILVER);
    surface(g, rounded(3, 6.2, 18, 11.6, 3.5), BLUE);
    for (int x : new int[]{7, 12, 17}) {
      filled(g, oval(x - 1.45, 11.2, 2.9, 2.9), INK);
      filled(g, oval(x - 1.45, 10.5, 2.9, 2.9), WHITE);
    }
  }

  /**
   * Draws an octagonal sign.
   *
   * @param stop whether it is orange with a square, for stopping, instead of red with a cross, for canceling
   */
  private static void stopSign(Graphics2D g, boolean stop) {
    surface(g, polygon(7, 2.3, 17, 2.3, 21.7, 7, 21.7, 17, 17, 21.7, 7, 21.7, 2.3, 17, 2.3, 7),
        stop ? ORANGE : RED);
    if (stop) filled(g, rounded(8.1, 8.1, 7.8, 7.8, 1.5), WHITE);
    else cross(g, 7.7, 16.3, 2.5f);
  }

  /** Draws a red power button. */
  private static void power(Graphics2D g) {
    surface(g, oval(1.9, 1.9, 20.2, 20.2), SLATE);
    surface(g, oval(3, 3, 18, 18), RED);
    mark(g, new Arc2D.Double(6.9, 7.2, 10.2, 10.2, 125, 290, Arc2D.OPEN), 2.05f);
    mark(g, path(12, 5.6, 12, 11.4), 2.05f);
  }

  /**
   * Draws a command line window.
   *
   * @param active whether it is violet with a green light, for developer mode being on
   */
  private static void terminal(Graphics2D g, boolean active) {
    surface(g, rounded(2, 3.9, 20, 16, 3), active ? VIOLET : SLATE);
    surface(g, rounded(3.7, 6.3, 16.6, 11.7, 1.5), active ? SCREEN : BLUE);
    mark(g, path(7, 9.3, 10.5, 12.2, 7, 15.1), 1.8f);
    line(g, WHITE, 1.55f, 12.6, 15.2, 16.8, 15.2);
    if (active) surface(g, oval(16.5, 2, 5.4, 5.4), GREEN);
  }

  /**
   * Draws a shield with a check mark.
   *
   * @param active whether it is gold instead of glass, for safe mode being on
   */
  private static void shield(Graphics2D g, boolean active) {
    Path2D outline = path(12, 2, 21.5, 5, 20.2, 13.5);
    outline.quadTo(18.9, 18.5, 12, 22);
    outline.quadTo(5.1, 18.5, 3.8, 13.5);
    outline.lineTo(2.5, 5);
    outline.closePath();
    surface(g, outline, active ? GOLD : GLASS);
    draw(g, path(5.7, 7, 12, 4.9, 18.3, 7), GLINT, 0.9f);
    mark(g, path(7.5, 11.8, 10.6, 15, 16.6, 8.7), 2.35f);
  }

  /** Draws a monitor with a measuring curve. */
  private static void diagnostics(Graphics2D g) {
    surface(g, rounded(1.6, 3.5, 20.8, 17, 3), TEAL);
    surface(g, rounded(3.7, 5.6, 16.6, 12.3, 1.6), SCREEN);
    line(g, color(0x4d7894), 0.7f, 5.2, 9, 18.8, 9);
    line(g, color(0x4d7894), 0.7f, 5.2, 14.5, 18.8, 14.5);
    draw(g, path(5.3, 12.2, 8.1, 12.2, 10.2, 8, 13.1, 15.7, 15.1, 10.9, 18.7, 10.9),
        color(0xb1ff9d), 1.6f);
  }

  /**
   * Draws a round button with a sign in it. The color and the sign depend on the kind.
   *
   * @throws IllegalArgumentException if the kind isn't one of the round icons
   */
  private static void jewel(Graphics2D g, Kind kind) {
    Finish finish = switch (kind) {
      case CHECK, PLAY -> GREEN;
      case ERROR -> RED;
      case PENDING -> SLATE;
      case RUNNING -> TEAL;
      case IDLE -> SILVER;
      default -> BLUE;
    };
    surface(g, oval(1.9, 1.9, 20.2, 20.2), SILVER);
    surface(g, oval(3, 3, 18, 18), finish);
    switch (kind) {
      case ABOUT -> {
        filled(g, oval(10.65, 6, 2.7, 2.7), WHITE);
        mark(g, path(12, 11.15, 12, 17.25), 2.55f);
      }
      case HELP -> {
        Path2D question = path(8.7, 9.1);
        question.curveTo(8.9, 5.2, 15.7, 5.5, 15.3, 9.5);
        question.curveTo(15.1, 11.5, 12, 11.8, 12, 14);
        mark(g, question, 2.25f);
        filled(g, oval(10.85, 16, 2.3, 2.3), WHITE);
      }
      case CHECK -> mark(g, path(6.9, 12.1, 10.5, 15.6, 17.1, 8.3), 2.45f);
      case ERROR -> cross(g, 8.1, 15.9, 2.75f);
      case PLAY -> filled(g, polygon(9.3, 6.9, 17.4, 12, 9.3, 17.1), WHITE);
      case RUNNING -> filled(g, polygon(9.5, 7.9, 16.1, 12, 9.5, 16.1), WHITE);
      case PENDING -> line(g, color(0xe1edf5), 2.2f, 8.5, 12, 15.5, 12);
      case IDLE -> mark(g, path(12, 7.4, 12, 12, 15.8, 14), 1.8f);
      default -> throw new IllegalArgumentException("Not a jewel icon: " + kind);
    }
  }

  /** Draws an open book with a bookmark. */
  private static void book(Graphics2D g) {
    surface(g, rounded(1.5, 5.2, 21, 15, 2.3), BLUE);
    Path2D left = path(3, 4);
    left.quadTo(8.6, 2.4, 12, 5.5);
    left.lineTo(12, 19.1);
    left.quadTo(8, 16.1, 3, 17.7);
    left.closePath();
    Path2D right = path(12, 5.5);
    right.quadTo(16.4, 2.4, 21, 4);
    right.lineTo(21, 17.7);
    right.quadTo(16, 16.2, 12, 19.1);
    right.closePath();
    surface(g, left, PAPER);
    surface(g, right, PAPER);
    for (int y : new int[] {8, 11, 14}) {
      line(g, LIGHT_INK, 1, 5, y, 9.5, y + 0.65);
      line(g, LIGHT_INK, 1, 14.4, y + 0.65, 18.6, y);
    }
    surface(g, polygon(16.6, 6.5, 19.6, 5.9, 19.6, 21.1, 18, 19.1, 16.6, 20.4), ORANGE);
  }

  /** Draws a page with a pencil. */
  private static void pencil(Graphics2D g) {
    page(g);
    stylus(g);
  }

  /** Draws only the pencil, which is also part of other icons. */
  private static void stylus(Graphics2D g) {
    surface(g, polygon(7.2, 20.3, 8.4, 15.6, 18.8, 5.2, 22.1, 8.5, 11.7, 19), GOLD);
    surface(g, polygon(16.9, 7.1, 19.3, 4.7, 22.6, 8, 20.2, 10.4), RED);
    filled(g, polygon(7.2, 20.3, 8, 17.5, 10, 19.4), INK);
    line(g, GLINT, 0.9f, 9.9, 15.8, 17.8, 7.9);
  }

  /** Draws a red button with a cross. */
  private static void close(Graphics2D g) {
    surface(g, rounded(3.6, 3.6, 16.8, 16.8, 4), RED);
    cross(g, 7.5, 16.5, 2.3f);
  }

  /** Draws a yellow triangle with an exclamation mark. */
  private static void warning(Graphics2D g) {
    Path2D plate = path(10.65, 3.2);
    plate.quadTo(12, .9, 13.35, 3.2);
    plate.lineTo(22, 18.6);
    plate.quadTo(23.1, 20.8, 20.4, 20.8);
    plate.lineTo(3.6, 20.8);
    plate.quadTo(.9, 20.8, 2, 18.6);
    plate.closePath();
    surface(g, plate, GOLD);
    draw(g, polygon(12, 4.8, 20.2, 19.1, 3.8, 19.1), GLINT, .65f);
    line(g, INK, 2.3f, 12, 8.4, 12, 13.3);
    filled(g, oval(10.9, 15.1, 2.2, 2.2), INK);
  }

  /** Draws a check box. */
  private static void box(Graphics2D g, boolean selected) {
    surface(g, rounded(3.4, 3.4, 17.2, 17.2, 3.7), selected ? BLUE : SILVER);
    if (selected) mark(g, path(7.1, 12.3, 10.4, 15.4, 17.1, 8.5), 2.6f);
    else surface(g, rounded(6, 6, 12, 12, 2), SCREEN);
  }

  /** Draws a radio button. */
  private static void radio(Graphics2D g, boolean selected) {
    surface(g, oval(3, 3, 18, 18), selected ? BLUE : SILVER);
    surface(g, oval(6, 6, 12, 12), SCREEN);
    if (selected) surface(g, oval(7.7, 7.7, 8.6, 8.6), BLUE);
  }

  /**
   * Draws an arrowhead.
   *
   * @param angle rotation in radians, clockwise from pointing up
   */
  private static void chevron(Graphics2D g, double angle) {
    g.rotate(angle, 12, 12);
    surface(g, polygon(2.8, 16, 12, 5.8, 21.2, 16, 16.4, 16, 12, 11.5, 7.6, 16), SILVER);
  }

  /** Draws a page with a folded corner and lines of text. */
  private static void page(Graphics2D g) {
    surface(g, polygon(4.8, 2.4, 14.4, 2.4, 19.5, 7.4, 19.5, 21.4, 4.8, 21.4), PAPER);
    surface(g, polygon(14.4, 2.4, 19.5, 7.4, 14.4, 7.4), GLASS);
    for (int y : new int[] {10, 13, 16}) {
      line(g, LIGHT_INK, 1.05f, 7.5, y, y == 16 ? 13.2 : 16.5, y);
    }
  }

  /** Draws a folder. */
  private static void folder(Graphics2D g) {
    surface(g, polygon(2, 6, 3.5, 4.5, 9.1, 4.5, 11, 6.6, 20.7, 6.6, 20.7, 18.6, 2, 18.6), GOLD);
    filled(g, rounded(4, 8, 15.8, 8.5, 1.2), PAPER.color());
    surface(g, polygon(4.6, 10, 22.2, 10, 19.6, 20, 2, 20), GOLD);
    line(g, GLINT, 0.9f, 5.1, 11.6, 20.5, 11.6);
  }

  /** Draws a picture frame with mountains and the sun. */
  private static void picture(Graphics2D g) {
    surface(g, rounded(2, 3.9, 20, 16.3, 2.4), SILVER);
    surface(g, rounded(4.2, 6.1, 15.6, 11.9, 1), GLASS);
    filled(g, oval(14, 7.4, 3.8, 3.8), color(0xffcf72));
    filled(g, polygon(4.7, 17.5, 9.8, 10.8, 13.1, 14.9, 15.8, 12.8, 19.3, 17.5), GREEN.shade());
    draw(g, path(5, 17, 9.8, 11.3, 13.1, 15.2), GREEN.shine(), 0.8f);
  }

  /** Draws a steaming cup of coffee. */
  private static void java(Graphics2D g) {
    surface(g, oval(2.5, 15.4, 18.1, 5.5), SILVER);
    draw(g, new Arc2D.Double(14.2, 8.6, 6.5, 6, -98, 193, Arc2D.OPEN), BLUE.shade(), 2);
    Path2D cup = path(4.5, 8.7, 17, 8.7, 16.1, 14);
    cup.quadTo(15.3, 18.3, 10.7, 18.3);
    cup.quadTo(6.1, 18.3, 5.3, 14);
    cup.closePath();
    surface(g, cup, PAPER);
    surface(g, oval(4.5, 7.4, 12.5, 3), SILVER);
    filled(g, oval(5.4, 8.2, 10.7, 1.8), color(0x5a2f14));
    Path2D steam = path(10.7, 6.3);
    steam.curveTo(7.1, 4.1, 13.6, 3.7, 11.8, 1.7);
    draw(g, steam, ORANGE.color(), 1.4f);
  }

  /** Draws a chip with a small sign in the corner: a check mark, a dash if the plugin is disabled, or a warning. */
  private static void plugin(Graphics2D g, Kind kind) {
    Finish base = kind == Kind.PLUGIN_DISABLED ? SLATE : VIOLET;
    surface(g, rounded(3, 3, 14, 17, 2.8), base);
    surface(g, rounded(6.5, 6.5, 7, 7.6, 1.55), SCREEN);
    for (int y : new int[] {7, 11, 15}) {
      line(g, SILVER.shine(), 1.3f, 1.6, y, 4, y);
      line(g, SILVER.shine(), 1.3f, 16.2, y, 19.1, y);
    }
    Kind badge = switch (kind) {
      case PLUGIN_DISABLED -> Kind.PENDING;
      case PLUGIN_ALERT -> Kind.WARNING;
      default -> Kind.CHECK;
    };
    badge(g, 11, 11, 13, art -> paint(art, badge));
  }

  /** Draws two pages, one in front of the other. */
  private static void copy(Graphics2D g) {
    surface(g, rounded(2.7, 2.7, 13.4, 16, 2), GLASS);
    badge(g, 3.9, 3.2, 20.4, CommandIcon::page);
  }

  /** Draws a trash can. */
  private static void trash(Graphics2D g) {
    surface(g, polygon(5.4, 7.7, 18.6, 7.7, 17.3, 21, 6.7, 21), RED);
    surface(g, rounded(4, 5.7, 16, 3.2, 1.7), SILVER);
    surface(g, rounded(8, 3, 8, 2.9, 1.5), SILVER);
    line(g, GLINT, 1, 9.2, 10.3, 9.8, 18.2);
    line(g, GLINT, 1, 14.8, 10.3, 14.2, 18.2);
  }

  /** Draws a floppy disk. */
  private static void disk(Graphics2D g) {
    surface(g, polygon(3, 2.7, 17.3, 2.7, 21, 6.5, 21, 21.3, 3, 21.3), BLUE);
    surface(g, rounded(7, 3.4, 9.5, 6.7, 1), SILVER);
    filled(g, rounded(12.8, 4.5, 2.5, 4.5, 0.7), INK);
    surface(g, rounded(6, 12.4, 12, 8.1, 1.6), PAPER);
    line(g, LIGHT_INK, 1, 8.8, 15.3, 15.2, 15.3);
    line(g, LIGHT_INK, 1, 8.8, 17.3, 13.9, 17.3);
  }

  /** Draws a folder with an arrow that points up. */
  private static void export(Graphics2D g) {
    folder(g);
    badge(g, 9, -0.3, 15, art -> surface(art,
        polygon(8.2, 13, 8.2, 21, 15.8, 21, 15.8, 13, 20.6, 13, 12, 3.5, 3.4, 13), TEAL));
  }

  /** Draws a page with a check mark. */
  private static void receipt(Graphics2D g) {
    page(g);
    badge(g, 11, 12, 11.5, art -> jewel(art, Kind.CHECK));
  }

  /**
   * Draws something smaller inside an icon, for example a sign in its corner.
   *
   * @param x left edge on the grid of the icon
   * @param y upper edge on the grid of the icon
   * @param size width and height on that grid
   * @param render draws on a grid of 24 by 24 units of its own
   */
  private static void badge(Graphics2D g, double x, double y, double size,
                            java.util.function.Consumer<Graphics2D> render) {
    Graphics2D badge = (Graphics2D) g.create();
    try {
      badge.translate(x, y);
      badge.scale(size / 24, size / 24);
      render.accept(badge);
    } finally {
      badge.dispose();
    }
  }

  /**
   * Draws a glossy shape: its shadow, a dark edge, the color, a reflection of the sky from above and a thin
   * bright line around it.
   *
   * <p>Round shapes are lit like a lens, with light gathering at the bottom, and silver and slate like metal.
   * {@link #PAPER} and very flat shapes have no reflection.
   */
  private static void surface(Graphics2D g, Shape shape, Finish finish) {
    Rectangle2D bounds = shape.getBounds2D();
    float top = (float) bounds.getMinY();
    float bottom = (float) bounds.getMaxY();
    float center = (float) bounds.getCenterX();
    Graphics2D layer = (Graphics2D) g.create();
    try {
      layer.translate(0, .95);
      filled(layer, shape, new Color(0, 0, 0, 168));
      layer.translate(0, -.95);
      draw(layer, shape, finish.edge(), 1.6f);
      boolean lens = shape instanceof Ellipse2D && bounds.getHeight() >= bounds.getWidth() * .8;
      if (lens) {
        // Light pools at the foot of the lens, opposite the reflected sky.
        layer.setPaint(new RadialGradientPaint(center, bottom, (bottom - top) * .94f,
            new float[]{0, .42f, .8f, 1},
            new Color[]{finish.shine(), finish.color(), finish.shade(), finish.color()}));
      } else if (finish == SILVER || finish == SLATE) {
        layer.setPaint(new LinearGradientPaint(0, top, 0, bottom, new float[]{0, .44f, .5f, .94f, 1},
            new Color[]{finish.shine(), finish.color(), finish.shade(), finish.color(), finish.shine()}));
      } else {
        layer.setPaint(new LinearGradientPaint((float) bounds.getMinX(), top, center, bottom,
            new float[]{0, .52f, 1}, new Color[]{finish.shine(), finish.color(), finish.shade()}));
      }
      layer.fill(shape);
      layer.clip(shape);
      float height = bottom - top;
      double span = bounds.getWidth() * .72;
      if (finish != PAPER && height > 4) {
        layer.setPaint(new LinearGradientPaint(0, top, 0, bottom, new float[]{0, .32f, 1},
            new Color[]{new Color(255, 255, 255, 190), new Color(255, 255, 255, 62),
                new Color(255, 255, 255, 0)}));
        layer.fill(oval(center - span, top - height * .63, span * 2, height * 1.07));
      }
      layer.setPaint(new LinearGradientPaint(0, top, 0, bottom, new float[]{0, .52f, 1},
          new Color[]{WHITE, new Color(255, 255, 255, 38), GLINT}));
      layer.setStroke(stroke(height > 6 ? 1.45f : .7f));
      layer.draw(shape);
    } finally {
      layer.dispose();
    }
  }

  /**
   * Draws a white cross.
   *
   * @param low upper left end of both lines, for x and y
   * @param high lower right end of both lines, for x and y
   */
  private static void cross(Graphics2D g, double low, double high, float width) {
    mark(g, path(low, low, high, high), width);
    mark(g, path(high, low, low, high), width);
  }

  /** Draws a white line with a dark outline, so that it can be seen on every color. */
  private static void mark(Graphics2D g, Shape path, float width) {
    draw(g, path, new Color(12, 22, 30, 185), width + 1.05f);
    draw(g, path, WHITE, width);
  }

  /** Draws a straight line with round ends. */
  private static void line(Graphics2D g, Color color, float width, double x1, double y1, double x2, double y2) {
    draw(g, path(x1, y1, x2, y2), color, width);
  }

  /** Draws the outline of a shape in one color. */
  private static void draw(Graphics2D g, Shape shape, Color color, float width) {
    g.setColor(color);
    g.setStroke(stroke(width));
    g.draw(shape);
  }

  /** Fills a shape with one color, without any gloss. */
  private static void filled(Graphics2D g, Shape shape, Color color) {
    g.setColor(color);
    g.fill(shape);
  }

  /** Returns a line style with round ends and corners. */
  private static BasicStroke stroke(float width) {
    return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
  }

  /**
   * Returns a rectangle with rounded corners.
   *
   * @param round diameter of the corners
   */
  private static Shape rounded(double x, double y, double width, double height, double round) {
    return new RoundRectangle2D.Double(x, y, width, height, round, round);
  }

  /** Returns an ellipse by the rectangle around it. */
  private static Shape oval(double x, double y, double width, double height) {
    return new Ellipse2D.Double(x, y, width, height);
  }

  /** Returns an open line through points, given as x and y in turn. */
  private static Path2D path(double... points) {
    Path2D path = new Path2D.Double();
    path.moveTo(points[0], points[1]);
    for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
    return path;
  }

  /** Returns a closed shape through points, given as x and y in turn. */
  private static Shape polygon(double... points) {
    Path2D polygon = path(points);
    polygon.closePath();
    return polygon;
  }

  /** Creates a {@link Finish} from colors written as {@code 0xRRGGBB}. */
  private static Finish finish(int shine, int color, int shade, int edge) {
    return new Finish(color(shine), color(color), color(shade), color(edge));
  }

  /** Turns {@code 0xRRGGBB} into an opaque color. */
  private static Color color(int rgb) {
    return new Color(rgb);
  }
}
