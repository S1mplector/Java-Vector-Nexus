package com.jvn.core.audio;

/**
 * The state of an audio backend at one moment. It is used for diagnostics and to find out whether a track is
 * already playing.
 *
 * @param backendId name of the backend; {@code unknown} if it doesn't tell
 * @param bgmStatus what the music is doing
 * @param bgmTrackId the current track; empty if there is none
 * @param bgmLooping whether the track repeats
 * @param bgmPositionSeconds position in the track in seconds
 * @param bgmDurationSeconds length of the track in seconds; 0 if unknown
 * @param masterVolume volume of all channels together, 0 through 1
 * @param bgmVolume volume of music, 0 through 1
 * @param sfxVolume volume of sound effects, 0 through 1
 * @param voiceVolume volume of voices, 0 through 1
 * @param muted whether sound is switched off
 * @param activeSfxCount sound effects that are playing
 * @param activeVoiceCount voices that are playing
 * @param lastError message of the last error; empty if there is none
 */
public record AudioSnapshot(
    String backendId,
    AudioPlaybackStatus bgmStatus,
    String bgmTrackId,
    boolean bgmLooping,
    double bgmPositionSeconds,
    double bgmDurationSeconds,
    float masterVolume,
    float bgmVolume,
    float sfxVolume,
    float voiceVolume,
    boolean muted,
    int activeSfxCount,
    int activeVoiceCount,
    String lastError
) {
  /** Replaces {@code null} values with defaults, and negative or non-finite positions and counts with 0. */
  public AudioSnapshot {
    backendId = backendId == null || backendId.isBlank() ? "unknown" : backendId;
    bgmStatus = bgmStatus == null ? AudioPlaybackStatus.STOPPED : bgmStatus;
    bgmTrackId = bgmTrackId == null ? "" : bgmTrackId;
    lastError = lastError == null ? "" : lastError;
    bgmPositionSeconds = finiteNonNegative(bgmPositionSeconds);
    bgmDurationSeconds = finiteNonNegative(bgmDurationSeconds);
    activeSfxCount = Math.max(0, activeSfxCount);
    activeVoiceCount = Math.max(0, activeVoiceCount);
  }

  /** Returns the snapshot of a backend that doesn't report its state: stopped, at full volume. */
  public static AudioSnapshot unavailable() {
    return new AudioSnapshot(
        "unknown", AudioPlaybackStatus.STOPPED, "", false, 0, 0,
        1f, 1f, 1f, 1f, false, 0, 0, "");
  }

  /** Returns the value, or 0 if it is negative or not finite. */
  private static double finiteNonNegative(double value) {
    return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
  }
}
