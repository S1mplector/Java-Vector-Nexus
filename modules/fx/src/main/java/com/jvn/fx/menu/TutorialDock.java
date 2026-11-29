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

/** Bridges Simjot's Java2D painter to the existing FX canvas and JVN menu actions. */
final class TutorialDock {
  private final MainMenuScene scene;
  private final String[] labels;
  private final boolean[] enabled;
  private final GlassDockBar dock;
  private final BufferedImage surface;
  private WritableImage frame;
  private Point pointer;
  private int pointerSelection = -1;

  TutorialDock(MainMenuScene scene, MenuTheme theme, Function<String, Image> loader) {
    this.scene = scene;
    labels = scene.getDisplayItems();
    enabled = new boolean[labels.length];
    var items = new ArrayList<GlassDockBar.DockItem>();
    for (int i = 0; i < labels.length; i++) {
      var item = scene.getItem(i);
      String original = MenuTheme.tutorialDockIcon(item.id());
      String path = item.iconPath() == null ? original : item.iconPath();
      BufferedImage ink = bitmap(loader, path);
      BufferedImage wash = original != null && original.equals(path)
          ? bitmap(loader, MenuTheme.tutorialWashIcon(item.id())) : null;
      enabled[i] = scene.isItemEnabled(i);
      items.add(new GlassDockBar.DockItem(labels[i], ink, wash, enabled[i]));
    }
    var color = theme.getDockAccentColor();
    dock = new GlassDockBar(items, new java.awt.Color((float) color.getRed(),
        (float) color.getGreen(), (float) color.getBlue()));
    // Keep pencil lines sharp on a high-DPI canvas. Only upload frames that changed.
    surface = new BufferedImage(dock.width * 2, dock.height * 2, BufferedImage.TYPE_INT_ARGB_PRE);
  }

  private static BufferedImage bitmap(Function<String, Image> loader, String path) {
    Image image = path == null ? null : loader.apply(path);
    return image == null ? null : SwingFXUtils.fromFXImage(image, null);
  }

  boolean matches(MainMenuScene current) {
    if (current != scene || !Arrays.equals(labels, current.getDisplayItems())) return false;
    for (int i = 0; i < enabled.length; i++) if (enabled[i] != scene.isItemEnabled(i)) return false;
    return true;
  }

  private double scale(double w, double h) {
    return Math.max(.01, Math.min(w * .9 / dock.width, h * .29 / dock.height));
  }

  int hover(double w, double h, double x, double y) {
    double scale = scale(w, h);
    pointer = new Point((int) Math.floor((x - w / 2) / scale + dock.width / 2.0),
        (int) Math.floor((y - h * .65) / scale));
    pointerSelection = hit();
    return pointerSelection;
  }

  private int hit() {
    int index = dock.getItemAtPoint(pointer);
    return index >= 0 && enabled[index] ? index : -1;
  }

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
}
