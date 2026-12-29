package com.jvn.fx.menu;

import com.jvn.core.scene.Scene;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ObjDoubleConsumer;

/**
 * Fades the menus of the guided tutorial into one another while their common background stays in place.
 *
 * <p>It remembers which menus are still visible and how strongly. {@link MenuRenderer} calls {@link #show} with
 * the current menu in every frame and then {@link #draw}, which hands back each visible menu with its opacity.
 * The class draws nothing itself. All times are in nanoseconds from the same clock.
 */
final class TutorialMenuTransition {
  /** Duration of a fade, 0.42 seconds. */
  private static final long DURATION_NS = 420_000_000L;
  /** The visible menus with their fades, drawn in the order in which they were first shown. */
  private final Map<Scene, Fade> layers = new LinkedHashMap<>();
  /** The current menu, or {@code null} before the first one. */
  private Scene active;
  /** Time of the last drawing. The pointer is judged by what the player saw then. */
  private long renderedAt;

  /** Returns the menu that was shown last, or {@code null} if there is none. */
  Scene active() { return active; }

  /**
   * Makes a menu the current one. Nothing happens if it already is, so this can be called in every frame.
   *
   * @param now current time
   * @param keepOutgoing whether the menus shown so far fade out; otherwise they disappear at once
   * @param fadeIn whether the new menu fades in; otherwise it is fully visible at once
   */
  void show(Scene scene, long now, boolean keepOutgoing, boolean fadeIn) {
    if (scene == active) return;
    if (keepOutgoing) {
      layers.replaceAll((layer, fade) -> new Fade(fade.opacity(now), 0.0, now));
    } else {
      layers.clear();
    }
    Fade existing = layers.get(scene);
    double startOpacity = existing == null ? 0.0 : existing.from();
    if (!fadeIn) startOpacity = 1.0;
    layers.put(scene, new Fade(startOpacity, 1.0, now));
    active = scene;
  }

  /** Passes each visible menu to {@code render} with its opacity, and forgets those that have faded out. */
  void draw(long now, ObjDoubleConsumer<Scene> render) {
    renderedAt = now;
    layers.entrySet().removeIf(entry -> entry.getValue().opacity(now) == 0.0 && entry.getKey() != active);
    layers.forEach((scene, fade) -> {
      double opacity = fade.opacity(now);
      if (opacity > 0.0) render.accept(scene, opacity);
    });
  }

  /**
   * Returns whether a menu may react to the pointer. Only the current one may, and only once it is completely
   * visible, so that nobody clicks on something that is still appearing.
   */
  boolean acceptsPointer(Scene scene) {
    Fade fade = layers.get(scene);
    return scene == active && fade != null && fade.opacity(renderedAt) == 1.0;
  }

  /** Forgets all menus, so that the next one starts without a fade from the last. */
  void reset() {
    active = null;
    layers.clear();
  }

  /**
   * A change of opacity.
   *
   * @param from opacity at the start
   * @param to opacity at the end
   * @param started time of the start
   */
  private record Fade(double from, double to, long started) {
    /** Returns the opacity at a time. The change begins and ends slowly. */
    double opacity(long now) {
      double t = Math.clamp((now - started) / (double) DURATION_NS, 0.0, 1.0);
      if (t == 1.0) return to;
      double ease = t * t * (3.0 - 2.0 * t);
      return from + (to - from) * ease;
    }
  }
}
