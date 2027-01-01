package com.jvn.core.audio;

/** Thread-safe master/channel gain model shared by audio backends. */
public final class AudioMix {
  private volatile float master = 1f;
  private volatile float bgm = 0.7f;
  private volatile float sfx = 0.8f;
  private volatile float voice = 1f;
  private volatile boolean muted;

  /** Returns the volume that applies to all channels, 0 through 1. */
  public float masterVolume() { return master; }
  /** Returns the volume of music, 0 through 1. */
  public float bgmVolume() { return bgm; }
  /** Returns the volume of sound effects, 0 through 1. */
  public float sfxVolume() { return sfx; }
  /** Returns the volume of voices, 0 through 1. */
  public float voiceVolume() { return voice; }
  /** Returns whether everything is silent. */
  public boolean muted() { return muted; }

  /** Sets the volume that applies to all channels, limited to 0 through 1. */
  public void setMasterVolume(float value) { master = clamp(value); }
  /** Sets the volume of music, limited to 0 through 1. */
  public void setBgmVolume(float value) { bgm = clamp(value); }
  /** Sets the volume of sound effects, limited to 0 through 1. */
  public void setSfxVolume(float value) { sfx = clamp(value); }
  /** Sets the volume of voices, limited to 0 through 1. */
  public void setVoiceVolume(float value) { voice = clamp(value); }
  /** Sets whether everything is silent. The volumes are kept. */
  public void setMuted(boolean value) { muted = value; }

  /**
   * Returns the gain to play a channel with: its own volume times the master volume, or 0 while muted. For
   * {@link AudioChannel#MASTER} or {@code null}, this is the master volume.
   */
  public double effective(AudioChannel channel) {
    if (muted) return 0.0;
    float channelGain = switch (channel == null ? AudioChannel.MASTER : channel) {
      case BGM -> bgm;
      case SFX -> sfx;
      case VOICE -> voice;
      case MASTER -> 1f;
    };
    return (double) master * channelGain;
  }

  /**
   * Equal-power crossfade with a gentle start and finish. The outgoing track uses the same curve
   * in reverse, so the sum of the two squared gains stays at one.
   */
  public static double fadeGain(double progress) {
    double t = Math.clamp(progress, 0.0, 1.0);
    double eased = t * t * (3.0 - 2.0 * t);
    return Math.sin(eased * Math.PI / 2.0);
  }

  /** Limits a volume to 0 through 1. A value that isn't finite becomes 0. */
  public static float clamp(float value) {
    if (!Float.isFinite(value) || value <= 0f) return 0f;
    return Math.min(1f, value);
  }
}
