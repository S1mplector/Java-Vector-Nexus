package com.jvn.core.audio;

/** Receives backend lifecycle and diagnostic events. */
@FunctionalInterface
public interface AudioListener {
  /**
   * Called for each event. The backend chooses the thread, so an implementation must not assume that it is
   * the user interface thread.
   */
  void onAudioEvent(AudioEvent event);
}
