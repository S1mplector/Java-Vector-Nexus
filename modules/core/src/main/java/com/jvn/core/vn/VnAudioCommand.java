package com.jvn.core.vn;

/**
 * A step of the story that starts or stops a sound. {@link VnScene} carries it out when it reaches the step.
 *
 * <p>Not every setting applies to every type. Whether to loop only matters for music, and the duration only for
 * fading it out. Instances don't change.
 */
public class VnAudioCommand {
  private final AudioCommandType type;
  private final String trackId;
  private final boolean loop;
  private final float volume;
  private final long durationMs;

  private VnAudioCommand(Builder builder) {
    this.type = builder.type;
    this.trackId = builder.trackId;
    this.loop = builder.loop;
    this.volume = builder.volume;
    this.durationMs = builder.durationMs;
  }

  /** Returns what the command does. */
  public AudioCommandType getType() { return type; }
  /**
   * Returns the music, sound effect or voice recording to play, or {@code null} for commands that stop the
   * music.
   */
  public String getTrackId() { return trackId; }
  /** Returns whether music starts again at its end. Sound effects and voices always play once. */
  public boolean isLoop() { return loop; }
  /**
   * Returns the volume from 0 to 1. {@link VnScene} currently doesn't use it; music played with this command
   * always has full volume of its own.
   */
  public float getVolume() { return volume; }
  /** Returns how long the music fades out in milliseconds. 0 stops it at once. */
  public long getDurationMs() { return durationMs; }

  /** Starts a command of the given type. */
  public static Builder builder(AudioCommandType type) { return new Builder(type); }

  /** Collects the settings of a command. By default, it plays in a loop at full volume without fading. */
  public static class Builder {
    private final AudioCommandType type;
    private String trackId;
    private boolean loop = true;
    private float volume = 1.0f;
    private long durationMs = 0L;

    private Builder(AudioCommandType type) { this.type = type; }

    /** Sets the music, sound effect or voice recording to play. */
    public Builder trackId(String id) { this.trackId = id; return this; }
    /** Sets whether music starts again at its end. It does by default. */
    public Builder loop(boolean loop) { this.loop = loop; return this; }
    /** Sets the volume from 0 to 1. The default is 1. */
    public Builder volume(float volume) { this.volume = volume; return this; }
    /** Sets how long the music fades out in milliseconds. The default 0 stops it at once. */
    public Builder durationMs(long ms) { this.durationMs = ms; return this; }
    public VnAudioCommand build() { return new VnAudioCommand(this); }
  }

  /** What an audio command does. */
  public enum AudioCommandType {
    /** Plays music in place of the current track. */
    PLAY_BGM,
    /** Stops the music at once. */
    STOP_BGM,
    /** Fades the music out within the command's duration. */
    FADE_OUT_BGM,
    /** Plays a sound effect once. */
    PLAY_SFX,
    /** Plays a voice recording once. */
    PLAY_VOICE
  }
}
