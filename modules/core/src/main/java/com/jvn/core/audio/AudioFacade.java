package com.jvn.core.audio;

import java.io.File;

/**
 * Plays the music, sound effects and voices of a game. The engine uses only this interface, and each platform
 * provides a backend.
 *
 * <p>There is one track of music at a time, any number of sound effects that end by themselves, and voices,
 * which count as sound effects if a backend has no channel for them. Tracks are named by their path or id, see
 * {@link com.jvn.core.assets.AudioAssetResolver}.
 *
 * <p>Only {@link #playBgm(String, boolean)}, {@link #stopBgm} and {@link #playSfx(String)} must be implemented.
 * The defaults of the other methods do nothing or something simpler, and {@link #capabilities} tells what a
 * backend really supports.
 */
public interface AudioFacade extends AutoCloseable {

  /** Sets the project folder in which sounds are searched. Backends that don't read files ignore it. */
  default void setProjectRoot(File root) {}

  // ──────────────────────────────────────────────────────────────────────────
  //  Core playback (abstract)
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Start playing background music.
   *
   * @param trackId the asset path or identifier for the music track
   * @param loop    {@code true} to loop indefinitely
   */
  void playBgm(String trackId, boolean loop);

  /**
   * Makes sure that a track is playing. If it is already playing or loading with the same loop setting, nothing
   * changes, and if it is paused, it continues. Otherwise it starts from the beginning.
   *
   * <p>A backend that doesn't report its state in {@link #snapshot} starts the track each time.
   *
   * @param trackId the track; not {@code null}
   */
  default void ensureBgmPlaying(String trackId, boolean loop) {
    AudioSnapshot current = snapshot();
    if (trackId.equals(current.bgmTrackId()) && loop == current.bgmLooping()) {
      switch (current.bgmStatus()) {
        case PLAYING, LOADING -> { return; }
        case PAUSED -> { resumeBgm(); return; }
        default -> { }
      }
    }
    playBgm(trackId, loop);
  }

  /** Stop the currently playing background music. */
  void stopBgm();

  /**
   * Play a one-shot sound effect.
   *
   * @param sfxId the asset path or identifier for the sound effect
   */
  void playSfx(String sfxId);

  // ──────────────────────────────────────────────────────────────────────────
  //  Voice (defaults to SFX channel)
  // ──────────────────────────────────────────────────────────────────────────

  /** Play a voice line. Defaults to {@link #playSfx(String)}. */
  default void playVoice(String voiceId) { playSfx(voiceId); }

  /** Stop the SFX channel. Default is a no-op. */
  default void stopSfx() {}

  /** Stop the voice channel. Defaults to {@link #stopSfx()}. */
  default void stopVoice() { stopSfx(); }

  /** Stop all audio channels (voice, SFX, BGM). */
  default void stopAllAudio() {
    stopVoice();
    stopSfx();
    stopBgm();
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Playback with its own volume
  //
  //  The volume (0 to 1) belongs to this one track or sound and is multiplied by the player's
  //  channel volume, which stays as it is. Backends that don't support it play at the channel volume.
  // ──────────────────────────────────────────────────────────────────────────

  /** Play music at its own volume. */
  default void playBgm(String trackId, boolean loop, float volume) { playBgm(trackId, loop); }

  /** Like {@link #ensureBgmPlaying(String, boolean)}, starting the track at its own volume if it is not playing. */
  default void ensureBgmPlaying(String trackId, boolean loop, float volume) {
    ensureBgmPlaying(trackId, loop, volume, 0);
  }

  /** Fades in a newly started track without restarting a playing, loading or paused one. */
  default void ensureBgmPlaying(String trackId, boolean loop, float volume, long fadeInMs) {
    AudioSnapshot current = snapshot();
    if (trackId.equals(current.bgmTrackId()) && loop == current.bgmLooping()) {
      switch (current.bgmStatus()) {
        case PLAYING, LOADING -> { return; }
        case PAUSED -> { resumeBgm(); return; }
        default -> { }
      }
    }
    if (fadeInMs > 0 && capabilities().crossfade()) crossfadeBgm(trackId, fadeInMs, loop, volume);
    else playBgm(trackId, loop, volume);
  }

  /** Fades from the current music to a new track with its own volume. The default ignores that volume. */
  default void crossfadeBgm(String trackId, long ms, boolean loop, float volume) { crossfadeBgm(trackId, ms, loop); }

  /** Play a sound effect at its own volume. */
  default void playSfx(String sfxId, float volume) { playSfx(sfxId); }

  /** Play a voice clip at its own volume. */
  default void playVoice(String voiceId, float volume) { playVoice(voiceId); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Volume controls
  // ──────────────────────────────────────────────────────────────────────────

  /** Set the BGM volume [0, 1]. */
  default void setBgmVolume(float volume) {}

  /** Set the SFX volume [0, 1]. */
  default void setSfxVolume(float volume) {}

  /** Set the voice volume [0, 1]. */
  default void setVoiceVolume(float volume) {}

  /** Sets the volume that is multiplied with that of every channel, 0 through 1. */
  default void setMasterVolume(float volume) {}

  /** Mute or restore output without discarding configured volume levels. */
  default void setMuted(boolean muted) {}

  /** Returns the volume of all channels together. Always 1 if the backend doesn't report it. */
  default float getMasterVolume() { return 1f; }
  /** Returns the volume of music. Always 1 if the backend doesn't report it. */
  default float getBgmVolume() { return 1f; }
  /** Returns the volume of sound effects. Always 1 if the backend doesn't report it. */
  default float getSfxVolume() { return 1f; }
  /** Returns the volume of voices. Always 1 if the backend doesn't report it. */
  default float getVoiceVolume() { return 1f; }
  /** Returns whether sound is switched off. Always {@code false} if the backend doesn't report it. */
  default boolean isMuted() { return false; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Advanced BGM controls (optional)
  // ──────────────────────────────────────────────────────────────────────────

  /** Pause the current BGM track. */
  default void pauseBgm() {}

  /** Resume a previously paused BGM track. */
  default void resumeBgm() {}

  /** Pauses everything. The default pauses only the music. */
  default void pauseAllAudio() { pauseBgm(); }

  /** Continues everything. The default continues only the music. */
  default void resumeAllAudio() { resumeBgm(); }

  /** Seek the BGM track to the given position in seconds. */
  default void seekBgmSeconds(double seconds) {}

  /**
   * Fades from the current music to a new track. The default does nothing at all, so check
   * {@link AudioCapabilities#crossfade()} first.
   *
   * @param trackId the new track
   * @param ms duration in milliseconds
   * @param loop whether the new track repeats
   */
  default void crossfadeBgm(String trackId, long ms, boolean loop) {}

  /**
   * Fades out the music and then stops it. The default stops it at once.
   *
   * @param ms duration in milliseconds
   */
  default void fadeOutBgm(long ms) { stopBgm(); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Capabilities, state, and lifecycle
  // ──────────────────────────────────────────────────────────────────────────

  /** Stable backend identifier suitable for logs and diagnostics. */
  default String backendId() { return getClass().getName(); }

  /** Explicit feature declaration; callers should consult this before optional operations. */
  default AudioCapabilities capabilities() { return AudioCapabilities.basic(); }

  /** Returns what is playing now and at which volumes. The default always reports that nothing is playing. */
  default AudioSnapshot snapshot() { return AudioSnapshot.unavailable(); }

  /** Registers a listener for playback events. Backends without event support ignore this. */
  default void addListener(AudioListener listener) {}
  /** Removes a listener. The default does nothing. */
  default void removeListener(AudioListener listener) {}

  /** Ends all sounds and releases everything that the backend uses. The default only stops the sounds. */
  @Override
  default void close() { stopAllAudio(); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Spectrum analysis (optional)
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Real-time BGM spectrum magnitudes in dB (typically −60 … 0).
   *
   * @return magnitude array, or {@code null} when unsupported
   */
  default float[] getBgmSpectrumMagnitudes() { return null; }

  /** @return {@code true} if the backend can provide spectrum data */
  default boolean supportsBgmSpectrum() { return false; }

  /**
   * Timestamp of the latest spectrum sample in {@link System#nanoTime()} units.
   *
   * @return nanosecond timestamp, or 0 when unsupported
   */
  default long getBgmSpectrumUpdatedAtNanos() { return 0L; }
}
