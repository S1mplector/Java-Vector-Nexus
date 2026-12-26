package com.jvn.core.vn;

import com.jvn.core.audio.AudioMix;

/**
 * The music a story is playing. It is saved with the game so that loading can bring it back.
 *
 * @param trackId the track, or an empty string for silence
 * @param loop whether the track repeats
 * @param volume the track's own volume from 0 to 1, multiplied by the player's music volume
 */
public record VnMusic(String trackId, boolean loop, float volume) {
  /** The story has stopped its music. */
  public static final VnMusic SILENCE = new VnMusic("", false, 1f);

  public VnMusic {
    trackId = trackId == null ? "" : trackId.trim();
    volume = AudioMix.clamp(volume);
  }

  /** Returns whether no music is playing. */
  public boolean isSilence() {
    return trackId.isEmpty();
  }
}
