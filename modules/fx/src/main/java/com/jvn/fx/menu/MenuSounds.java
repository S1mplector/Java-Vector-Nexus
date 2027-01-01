package com.jvn.fx.menu;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.menu.HistoryMenuScene;
import com.jvn.core.menu.LoadMenuScene;
import com.jvn.core.menu.MainMenuScene;
import com.jvn.core.menu.PauseMenuScene;
import com.jvn.core.menu.SaveMenuScene;
import com.jvn.core.menu.SettingsScene;
import com.jvn.core.menu.config.MenuActionType;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnScene;
import java.util.Properties;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional feedback for user input. Rendering, restoring a selection and opening a menu are silent. */
public final class MenuSounds {
  private static final Logger log = LoggerFactory.getLogger(MenuSounds.class);
  private static final long MOVE_INTERVAL_NS = 80_000_000L;
  private final String move, confirm, back, adjust;
  private final LongSupplier clock;
  private long lastMove;

  MenuSounds(Properties theme, LongSupplier clock) {
    this.clock = clock;
    move = theme.getProperty("menuMoveSfx", "").trim();
    confirm = theme.getProperty("menuConfirmSfx", "").trim();
    back = theme.getProperty("menuBackSfx", "").trim();
    adjust = theme.getProperty("menuAdjustSfx", "").trim();
    lastMove = clock.getAsLong() - MOVE_INTERVAL_NS;
  }

  /** Current keyboard or pointer selection, or -1 if the scene has none. */
  public static int selection(Scene scene) {
    return switch (scene) {
      case MainMenuScene m -> m.getSelected();
      case PauseMenuScene m -> m.getSelected();
      case SettingsScene m -> m.getSelected();
      case LoadMenuScene m -> m.getSelected();
      case SaveMenuScene m -> m.getSelected();
      case VnScene vn -> vn.getState().getFocusedChoiceIndex();
      case null, default -> -1;
    };
  }

  /** A rapid sweep across many rows should not stack a whole chord of sounds. */
  public void moved(Scene scene, int previous) {
    if (move.isEmpty()) return;
    int next = selection(scene);
    if (next < 0 || next == previous) return;
    long now = clock.getAsLong();
    if (now - lastMove < MOVE_INTERVAL_NS) return;
    lastMove = now;
    play(scene, move);
  }

  /** Uses the configured action, so a Resume or Return button sounds like Escape. */
  public void activate(Scene scene, MenuActionType action) {
    switch (action) {
      case BACK, MAIN_MENU -> back(scene);
      case NOOP -> { }
      default -> confirm(scene);
    }
  }

  /** A button or story choice was accepted. */
  public void confirm(Scene scene) { play(scene, confirm); }

  /** The player returned to the previous screen. */
  public void back(Scene scene) { play(scene, back); }

  /** The player changed a control. */
  public void adjust(Scene scene) { play(scene, adjust); }

  private static void play(Scene scene, String path) {
    if (path.isEmpty()) return;
    AudioFacade audio = switch (scene) {
      case MainMenuScene m -> m.getAudioFacade();
      case PauseMenuScene m -> m.getAudioFacade();
      case SettingsScene m -> m.getAudioFacade();
      case LoadMenuScene m -> m.getAudioFacade();
      case SaveMenuScene m -> m.getCurrentVnScene() == null ? null : m.getCurrentVnScene().getAudioFacade();
      case HistoryMenuScene m -> m.getVnScene() == null ? null : m.getVnScene().getAudioFacade();
      case VnScene vn -> vn.getAudioFacade();
      case null, default -> null;
    };
    try {
      if (audio != null && !audio.isMuted() && audio.getSfxVolume() > 0 && audio.getMasterVolume() > 0) {
        audio.playSfx(path);
      }
    } catch (RuntimeException e) {
      log.debug("Could not play menu sound {}", path, e);
    }
  }
}
