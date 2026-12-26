package com.jvn.core.audio;

/** Feature declaration for an {@link AudioFacade} implementation. */
public record AudioCapabilities(
    boolean dedicatedVoiceChannel,
    boolean overlappingSfx,
    boolean pauseResume,
    boolean seek,
    boolean crossfade,
    boolean fadeOut,
    boolean spectrum,
    boolean lifecycleEvents
) {
  /** Returns the capabilities of a backend that supports no optional features. */
  public static AudioCapabilities basic() {
    return new AudioCapabilities(false, false, false, false, false, false, false, false);
  }

  /**
   * Returns the capabilities of a backend that supports every feature.
   *
   * @param spectrum whether it also provides spectrum data
   */
  public static AudioCapabilities full(boolean spectrum) {
    return new AudioCapabilities(true, true, true, true, true, true, spectrum, true);
  }
}
