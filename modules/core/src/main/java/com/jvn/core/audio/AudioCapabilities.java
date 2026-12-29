package com.jvn.core.audio;

/**
 * Tells which optional features of {@link AudioFacade} a backend has. Calling the others does no harm, but has
 * no or a simpler effect.
 *
 * @param dedicatedVoiceChannel whether voices are separate from sound effects
 * @param overlappingSfx whether several sound effects can play at once
 * @param pauseResume whether music can be paused
 * @param seek whether music can jump to a position
 * @param crossfade whether music can fade over to another track
 * @param fadeOut whether music can fade out
 * @param spectrum whether it provides spectrum data
 * @param lifecycleEvents whether it sends {@link AudioEvent}s
 */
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
