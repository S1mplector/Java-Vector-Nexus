package com.jvn.core.audio;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reusable state/event component for platform audio adapters.
 *
 * <p>Backend callbacks may arrive on media, JavaFX, or scheduler threads, so all published state is
 * volatile and listener storage is copy-on-write. Listener failures never break playback.</p>
 */
public final class AudioStateTracker {
  private final String backendId;
  private final AudioCapabilities capabilities;
  private final AudioMix mix = new AudioMix();
  private final List<AudioListener> listeners = new CopyOnWriteArrayList<>();
  private volatile AudioPlaybackStatus bgmStatus = AudioPlaybackStatus.STOPPED;
  private volatile String bgmTrackId = "";
  private volatile boolean bgmLooping;
  private volatile String lastError = "";

  /**
   * Creates a tracker for a stopped backend. A blank id becomes {@code unknown}, and {@code null}
   * capabilities become {@link AudioCapabilities#basic()}.
   */
  public AudioStateTracker(String backendId, AudioCapabilities capabilities) {
    this.backendId = backendId == null || backendId.isBlank() ? "unknown" : backendId;
    this.capabilities = capabilities == null ? AudioCapabilities.basic() : capabilities;
  }

  /** Returns the id of the audio backend. */
  public String backendId() { return backendId; }
  /** Returns what the audio backend supports. */
  public AudioCapabilities capabilities() { return capabilities; }
  /** Returns the volumes. Changing them changes this tracker's state. */
  public AudioMix mix() { return mix; }

  /** Adds a listener. {@code null} is ignored. */
  public void addListener(AudioListener listener) {
    if (listener != null) listeners.add(listener);
  }

  /** Removes a listener if it was added. */
  public void removeListener(AudioListener listener) {
    listeners.remove(listener);
  }

  /** Records that background music is being loaded and tells the listeners. */
  public void loading(String trackId, boolean loop) {
    bgmTrackId = normalize(trackId);
    bgmLooping = loop;
    bgmStatus = AudioPlaybackStatus.LOADING;
    emit(AudioEvent.Type.LOADING, AudioChannel.BGM, trackId, "");
  }

  /**
   * Records that a track started and tells the listeners. Background music becomes the current track and
   * clears the last error.
   */
  public void started(AudioChannel channel, String trackId) {
    if (channel == AudioChannel.BGM) {
      if (trackId != null && !trackId.isBlank()) bgmTrackId = trackId;
      bgmStatus = AudioPlaybackStatus.PLAYING;
      lastError = "";
    }
    emit(AudioEvent.Type.STARTED, channel, trackId, "");
  }

  /** Records that background music was paused. Listeners are told even if none was playing. */
  public void paused() {
    if (bgmStatus == AudioPlaybackStatus.PLAYING) bgmStatus = AudioPlaybackStatus.PAUSED;
    emit(AudioEvent.Type.PAUSED, AudioChannel.BGM, bgmTrackId, "");
  }

  /** Records that background music continues. Listeners are told even if there is no track. */
  public void resumed() {
    if (!bgmTrackId.isBlank()) bgmStatus = AudioPlaybackStatus.PLAYING;
    emit(AudioEvent.Type.RESUMED, AudioChannel.BGM, bgmTrackId, "");
  }

  /**
   * Records that a track was stopped and tells the listeners. For background music, the current track is
   * forgotten.
   */
  public void stopped(AudioChannel channel, String trackId) {
    if (channel == AudioChannel.BGM) {
      bgmStatus = AudioPlaybackStatus.STOPPED;
      bgmTrackId = "";
      bgmLooping = false;
    }
    emit(AudioEvent.Type.STOPPED, channel, trackId, "");
  }

  /** Records that a track played to its end. Looping background music stays in the playing state. */
  public void completed(AudioChannel channel, String trackId) {
    if (channel == AudioChannel.BGM && !bgmLooping) bgmStatus = AudioPlaybackStatus.STOPPED;
    emit(AudioEvent.Type.COMPLETED, channel, trackId, "");
  }

  /** Tells the listeners that the volume of a channel changed. */
  public void mixChanged(AudioChannel channel) {
    emit(AudioEvent.Type.MIX_CHANGED, channel, bgmTrackId, "");
  }

  /**
   * Records an error message and tells the listeners. Only an error on the music channel changes the playback
   * state.
   */
  public void error(AudioChannel channel, String trackId, String message) {
    lastError = normalize(message);
    if (channel == AudioChannel.BGM) bgmStatus = AudioPlaybackStatus.ERROR;
    emit(AudioEvent.Type.ERROR, channel, trackId, lastError);
  }

  /** Records that the backend was closed, tells the listeners and then removes them all. */
  public void closed() {
    bgmStatus = AudioPlaybackStatus.CLOSED;
    emit(AudioEvent.Type.CLOSED, AudioChannel.MASTER, "", "");
    listeners.clear();
  }

  /**
   * Returns the current state.
   *
   * @param position place in the background music, in seconds
   * @param duration length of the background music, in seconds
   * @param sfxCount sound effects playing now
   * @param voiceCount voices playing now
   */
  public AudioSnapshot snapshot(double position, double duration, int sfxCount, int voiceCount) {
    return new AudioSnapshot(
        backendId, bgmStatus, bgmTrackId, bgmLooping, position, duration,
        mix.masterVolume(), mix.bgmVolume(), mix.sfxVolume(), mix.voiceVolume(), mix.muted(),
        sfxCount, voiceCount, lastError);
  }

  /** Sends an event to all listeners. An exception from one is ignored, so that it can't disturb the playback. */
  private void emit(AudioEvent.Type type, AudioChannel channel, String trackId, String message) {
    AudioEvent event = new AudioEvent(type, channel, trackId, message, System.nanoTime());
    for (AudioListener listener : listeners) {
      try {
        listener.onAudioEvent(event);
      } catch (RuntimeException ignored) {
        // Observers are diagnostic consumers and must not affect audio playback.
      }
    }
  }

  /** Returns the text, or an empty one for {@code null}. */
  private static String normalize(String value) {
    return value == null ? "" : value;
  }
}
