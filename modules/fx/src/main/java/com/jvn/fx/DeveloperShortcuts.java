package com.jvn.fx;

import com.jvn.core.demo.Example2DScene;
import com.jvn.core.scene.Scene;
import java.util.function.Consumer;
import javafx.scene.input.KeyCode;

/**
 * Keys in the game window that help while a game is being made: Shift+R loads all project files again, and F10 opens a
 * demonstration of 2D scenes.
 *
 * <p>In a packaged game they are off, as they would throw players out of the story. The keys then reach the game like any
 * other. {@link FxLauncher} asks this class first and only handles a key itself if {@link #handle} returns {@code false}.
 * The performance display on F3 isn't one of these keys; it also helps players who report a problem.
 */
final class DeveloperShortcuts {
  private final boolean enabled;
  private final Runnable reload;
  private final Consumer<Scene> open;

  /**
   * Creates the shortcuts of a game window.
   *
   * @param enabled whether the keys do anything
   * @param reload loads scripts, menus, images and other project files again
   * @param open shows a scene on top of the current one
   */
  DeveloperShortcuts(boolean enabled, Runnable reload, Consumer<Scene> open) {
    this.enabled = enabled;
    this.reload = reload;
    this.open = open;
  }

  /**
   * Carries out the shortcut for a key, if it is one.
   *
   * @param code the key that was pressed
   * @param shift whether Shift is held
   * @return whether the key was used and must not do anything else
   */
  boolean handle(KeyCode code, boolean shift) {
    if (!enabled) return false;
    if (shift && code == KeyCode.R) {
      reload.run();
      return true;
    }
    if (code == KeyCode.F10) {
      open.accept(new Example2DScene());
      return true;
    }
    return false;
  }
}
