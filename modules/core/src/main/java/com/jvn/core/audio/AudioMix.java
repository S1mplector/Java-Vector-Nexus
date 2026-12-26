package com.jvn.core.audio;

/** Thread-safe master/channel gain model shared by audio backends. */
public final class AudioMix {
  private volatile float master = 1f;
  private volatile float bgm = 0.7f;
  private volatile float sfx = 0.8f;
  private volatile float voice = 1f;
  private volatile boolean muted;

  public float masterVolume() { return master; }
  public float bgmVolume() { return bgm; }
  public float sfxVolume() { return sfx; }
  public float voiceVolume() { return voice; }
  public boolean muted() { return muted; }

  public void setMasterVolume(float value) { master = clamp(value); }
  public void setBgmVolume(float value) { bgm = clamp(value); }
  public void setSfxVolume(float value) { sfx = clamp(value); }
  public void setVoiceVolume(float value) { voice = clamp(value); }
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

  /** Limits a volume to 0 through 1. A value that isn't finite becomes 0. */
  public static float clamp(float value) {
    if (!Float.isFinite(value) || value <= 0f) return 0f;
    return Math.min(1f, value);
  }
}
