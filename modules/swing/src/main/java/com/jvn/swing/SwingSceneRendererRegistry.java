package com.jvn.swing;

import com.jvn.core.scene.Scene;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Knows how to draw each type of scene in the Swing window.
 *
 * <p>{@link SwingLauncher} registers the renderers and asks for the current scene in every frame. A new type of
 * scene can be supported by registering another one, without changing how the window draws.
 */
public class SwingSceneRendererRegistry {
  /**
   * What a renderer needs to draw a scene.
   *
   * @param g2 graphics to draw on
   * @param blitter renderer for 2D scenes on the same graphics
   * @param width width in pixels
   * @param height height in pixels
   */
  public record RenderContext(Graphics2D g2, SwingBlitter2D blitter, double width, double height) {}

  /** A renderer and the type of scene that it draws. */
  private static class Entry<T extends Scene> {
    final Class<T> type;
    final BiConsumer<T, RenderContext> renderer;
    /** Creates an entry. */
    Entry(Class<T> type, BiConsumer<T, RenderContext> renderer) {
      this.type = type;
      this.renderer = renderer;
    }
  }

  private final List<Entry<?>> renderers = new ArrayList<>();

  /**
   * Registers the renderer for a type of scene and its subtypes. If several fit, the first one is used.
   * Ignored if an argument is {@code null}.
   *
   * @param <T> type of the scene
   */
  public <T extends Scene> void register(Class<T> type, BiConsumer<T, RenderContext> renderer) {
    if (type == null || renderer == null) return;
    renderers.add(new Entry<>(type, renderer));
  }

  /**
   * Draws a scene.
   *
   * @return whether there was a renderer for it
   */
  public boolean render(Scene scene, RenderContext ctx) {
    if (scene == null) return false;
    for (Entry<?> e : renderers) {
      if (e.type.isInstance(scene)) {
        @SuppressWarnings("unchecked")
        Entry<Scene> entry = (Entry<Scene>) e;
        entry.renderer.accept(scene, ctx);
        return true;
      }
    }
    return false;
  }
}
