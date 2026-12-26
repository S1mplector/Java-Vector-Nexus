package com.jvn.core.audio;

/** Lifecycle notification emitted by audio backends. */
public record AudioEvent(
    Type type,
    AudioChannel channel,
    String trackId,
    String message,
    long emittedAtNanos
) {
  /** What happened. */
  public enum Type {
    LOADING,
    STARTED,
    PAUSED,
    RESUMED,
    STOPPED,
    COMPLETED,
    ERROR,
    MIX_CHANGED,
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
