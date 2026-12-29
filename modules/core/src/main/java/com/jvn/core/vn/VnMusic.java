package com.jvn.core.vn;

import com.jvn.core.audio.AudioMix;

/**
 * The music that a story is playing. It is part of the story's state, so that a save can bring the music back.
 *
 * @param trackId the track, or an empty string for silence. {@code null} becomes empty.
 * @param loop whether the track repeats
 * @param volume the track's own volume, limited to 0 through 1. It is multiplied by the player's music volume.
 */
public record VnMusic(String trackId, boolean loop, float volume) {
  /** No music, as after the story has stopped it. */
  public static final VnMusic SILENCE = new VnMusic("", false, 1f);

  /** Trims the track and limits the volume. */
  public VnMusic {
    trackId = trackId == null ? "" : trackId.trim();
    volume = AudioMix.clamp(volume);
  }

  /** Returns whether no music is playing. */
  public boolean isSilence() {
    return trackId.isEmpty();
  }
}
