package com.jvn.fx.menu;

import com.jvn.core.menu.MainMenuScene;
import com.jvn.fx.ui.RenderedBoundsListener;
import java.awt.AlphaComposite;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Function;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

/**
 * Draws the main menu of the guided tutorial as a dock of icons, and finds the item under the pointer.
 *
 * <p>The dock itself is painted by {@link GlassDockBar}, which uses Java's older drawing library. This class
 * gives it the items of the {@link MainMenuScene}, turns its picture into one for the JavaFX canvas and
 * translates between the coordinates of both. The picture is twice as large as needed, so that icons stay sharp
 * on dense displays, and is only converted again when something moved.
 *
 * <p>Labels and icons are read once. {@link DockMenuPresentation} asks {@link #matches} and makes a new dock
 * when they are out of date. For use on the JavaFX thread.
 */
final class TutorialDock {
  private final MainMenuScene scene;
  private final String[] labels;
  private final boolean[] enabled;
  private final GlassDockBar dock;
  private final boolean aero;
  private final BufferedImage surface;
  private WritableImage frame;
  private Point pointer;
  private int pointerSelection = -1;

  /**
   * Creates the dock and loads its icons.
   *
   * @param scene menu whose items are shown
   * @param theme decides about icons, accent color and glass style
   * @param loader loads an image by its path and may return {@code null}
   */
  TutorialDock(MainMenuScene scene, MenuTheme theme, Function<String, Image> loader) {
    this.scene = scene;
    aero = theme.usesAeroGlass();
    labels = scene.getDisplayItems();
    enabled = new boolean[labels.length];
    var items = new ArrayList<GlassDockBar.DockItem>();
    for (int i = 0; i < labels.length; i++) {
      var item = scene.getItem(i);
      String original = MenuTheme.tutorialDockIcon(item.id());
      String path = theme.dockIconPath(item.id(), item.iconPath());
      BufferedImage ink = bitmap(loader, path);
      if (ink == null && original != null) ink = bitmap(loader, original);
      BufferedImage wash = original != null && original.equals(path)
          ? bitmap(loader, MenuTheme.tutorialWashIcon(item.id())) : null;
      enabled[i] = scene.isItemEnabled(i);
      items.add(new GlassDockBar.DockItem(labels[i], ink, wash, enabled[i]));
    }
    var color = theme.getDockAccentColor();
    dock = new GlassDockBar(items, new java.awt.Color((float) color.getRed(),
        (float) color.getGreen(), (float) color.getBlue()));
    // Keep icon edges sharp on a high-DPI canvas. Only upload frames that changed.
    surface = new BufferedImage(dock.width * 2, dock.height * 2, BufferedImage.TYPE_INT_ARGB_PRE);
  }

  /**
   * Loads an icon in the form that Java's older drawing library needs, or returns {@code null} if there is
   * none.
   */
  private static BufferedImage bitmap(Function<String, Image> loader, String path) {
    Image image = path == null ? null : loader.apply(path);
    return image == null ? null : SwingFXUtils.fromFXImage(image, null);
  }

  /**
   * Returns whether the dock still shows this menu: the same scene with the same labels and the same enabled
   * items.
   */
  boolean matches(MainMenuScene current) {
    if (current != scene || !Arrays.equals(labels, current.getDisplayItems())) return false;
    for (int i = 0; i < enabled.length; i++) if (enabled[i] != scene.isItemEnabled(i)) return false;
    return true;
  }

  /**
   * Returns how much larger than its natural size the dock is drawn. It fills at most 90 percent of the width
   * and 29 percent of the height.
   */
  private double scale(double w, double h) {
    return Math.max(.01, Math.min(w * .9 / dock.width, h * .29 / dock.height));
  }

  /**
   * Tells the dock where the pointer is.
   *
   * @param w width of the area that the menu is drawn in
   * @param h height of that area
   * @param x horizontal position of the pointer in it
   * @param y vertical position of the pointer in it
   * @return index of the enabled item there, or -1
   */
  int hover(double w, double h, double x, double y) {
    double scale = scale(w, h);
    pointer = new Point((int) Math.floor((x - w / 2) / scale + dock.width / 2.0),
        (int) Math.floor((y - h * .65) / scale));
    pointerSelection = hit();
    return pointerSelection;
  }

  /** Returns the index of the enabled item under the last known pointer position, or -1. */
  private int hit() {
    int index = dock.getItemAtPoint(pointer);
    return index >= 0 && enabled[index] ? index : -1;
  }

  /**
   * Moves the animation on and draws the dock. As long as the pointer is the last thing the player used, the
   * item below it becomes the selected one. After the arrow keys changed the selection, the pointer is ignored
   * until it moves again.
   *
   * @param motion whether icons move smoothly; if not, they are drawn in their final place
   * @param listener told where each item was drawn, for the menu editor; may be {@code null}
   */
  void draw(GraphicsContext gc, double w, double h, boolean motion, RenderedBoundsListener listener) {
    if (pointer != null && scene.getSelected() != pointerSelection) pointer = null;
    int keyboard = pointer == null ? scene.getSelected() : -1;
    boolean changed = dock.advance(System.nanoTime(), pointer, keyboard, motion && frame != null);
    if (pointer != null) {
      pointerSelection = hit();
      scene.setSelected(pointerSelection);
    }
    if (frame == null || changed) {
      var graphics = surface.createGraphics();
      try {
        graphics.setComposite(AlphaComposite.Clear);
        graphics.fillRect(0, 0, surface.getWidth(), surface.getHeight());
        graphics.setComposite(AlphaComposite.SrcOver);
        graphics.scale(2, 2);
        if (aero) paintGlass(graphics);
        dock.paint(graphics);
      } finally {
        graphics.dispose();
      }
      frame = SwingFXUtils.toFXImage(surface, frame);
    }
    double scale = scale(w, h), x = (w - dock.width * scale) / 2, y = h * .65;
    gc.drawImage(frame, x, y, dock.width * scale, dock.height * scale);
    if (listener != null) {
      for (int i = 0; i < labels.length; i++) {
        var b = dock.bounds(i);
        listener.accept(scene.getItem(i).id(), x + scale * b.getX(), y + scale * b.getY(),
            scale * b.getWidth(), scale * b.getHeight(), 0, 0, w, h);
      }
    }
  }

  /**
   * Paints the glass tray and the glass faces behind the icons. All places come from the dock itself, so that
   * picture and pointer always agree. Tray and faces fade with the movement of the icons.
   */
  private void paintGlass(java.awt.Graphics2D g) {
    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
    double half = 0;
    for (int i = 0; i < labels.length; i++) {
      var b = dock.bounds(i);
      half = Math.max(half, Math.abs(b.getCenterX() - dock.width / 2.0) + b.getWidth() / 2);
    }
    int inset = Math.max(1, (int) Math.round(dock.width / 2.0 - half) - 27);
    int width = dock.width - inset * 2;
    // Fade the backing in as the compact tray opens.
    float tray = (float) Math.clamp(1 - inset / 65.0, 0, 1);
    if (tray == 0) return;
    var original = g.getComposite();
    g.setComposite(AlphaComposite.SrcOver.derive(tray));
    int height = dock.height - 26;
    g.setPaint(new java.awt.LinearGradientPaint(0, 0, 0, height, new float[]{0, .46f, .5f, 1},
        new java.awt.Color[]{new java.awt.Color(246,254,255,240), new java.awt.Color(211,237,255,224),
            new java.awt.Color(127,183,229,215), new java.awt.Color(231,250,255,240)}));
    g.fillRoundRect(inset, 1, width, height, 36, 36);
    g.setColor(new java.awt.Color(255,255,255,210));
    g.drawRoundRect(inset, 1, width, height, 36, 36);
    g.setComposite(original);
    for (int i = 0; i < labels.length; i++) {
      var b = dock.bounds(i);
      // Fade the button faces out as the icons return to the compact cluster.
      float reveal = (float) Math.clamp((b.getWidth() - 64) / 8, 0, 1);
      if (reveal == 0) continue;
      boolean focused = scene.getSelected() == i && enabled[i];
      int size = (int) Math.round(b.getWidth());
      int x = (int) Math.round(b.getX()), y = (int) Math.round(b.getY());
      var saved = g.getComposite();
      g.setComposite(AlphaComposite.SrcOver.derive(reveal));
      g.setPaint(new java.awt.LinearGradientPaint(0, y, 0, y + size, new float[]{0, .47f, .51f, 1},
          new java.awt.Color[]{java.awt.Color.WHITE, new java.awt.Color(218,244,255),
              new java.awt.Color(focused ? 0x48bbee : 0x95c7ec), new java.awt.Color(221,250,255)}));
      g.fillRoundRect(x, y, size, size, 20, 20);
      g.setColor(new java.awt.Color(focused ? 0x005cae : 0x648bb1));
      g.setStroke(new java.awt.BasicStroke(focused ? 2f : 1f));
      g.drawRoundRect(x, y, size, size, 20, 20);
      g.setComposite(saved);
    }
  }
}
