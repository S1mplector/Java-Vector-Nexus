package com.jvn.core.menu;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;

/** Decides what happens to the music when a menu opens a story. */
final class MenuAudioLifecycle {
  private MenuAudioLifecycle() {}

  /**
   * Prepares the audio for a story. Music that the engine shares among menus and stories keeps playing, or
   * starts if it isn't. Otherwise the music stops, so that the story can start its own.
   *
   * @param engine may be {@code null}
   * @param audio may be {@code null}; nothing happens then
   */
  static void beginGameplay(Engine engine, AudioFacade audio) {
    if (audio == null) return;
    String sharedTrack = engine != null ? engine.getSharedMenuBgmPath() : null;
    if (sharedTrack == null) audio.stopBgm();
    else audio.ensureBgmPlaying(sharedTrack, true);
  }
}
