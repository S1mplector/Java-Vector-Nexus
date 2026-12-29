package com.jvn.core.audio;

/**
 * Something that happened in an audio backend, sent to its {@link AudioListener}s.
 *
 * @param type what happened
 * @param channel the kind of sound; {@link AudioChannel#MASTER} if it concerns all
 * @param trackId the track or sound; empty if there is none
 * @param message details, mainly for errors; may be empty
 * @param emittedAtNanos time in the units of {@link System#nanoTime()}
 */
public record AudioEvent(
    Type type,
    AudioChannel channel,
    String trackId,
    String message,
    long emittedAtNanos
) {
  /** What happened. */
  public enum Type {
    /** A track is being loaded. */
    LOADING,
    /** A sound started to play. */
    STARTED,
    /** The music was paused. */
    PAUSED,
    /** The music continues after a pause. */
    RESUMED,
    /** A sound was ended before its end. */
    STOPPED,
    /** A sound played to its end. */
    COMPLETED,
    /** Something went wrong; the message explains it. */
    ERROR,
    /** A volume changed, or sound was switched on or off. */
    MIX_CHANGED,
    /** The backend was closed. */
    CLOSED
  }

  /**
   * Replaces missing values: a {@code null} type becomes {@code ERROR}, a {@code null} channel becomes {@code
   * MASTER}, and a time of zero or less becomes the current {@link System#nanoTime()}.
   */
  public AudioEvent {
    type = type == null ? Type.ERROR : type;
    channel = channel == null ? AudioChannel.MASTER : channel;
    trackId = trackId == null ? "" : trackId;
    message = message == null ? "" : message;
    if (emittedAtNanos <= 0L) emittedAtNanos = System.nanoTime();
  }
}
