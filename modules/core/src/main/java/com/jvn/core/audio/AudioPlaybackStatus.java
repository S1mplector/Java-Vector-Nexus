package com.jvn.core.audio;

/** What the background music is doing. */
public enum AudioPlaybackStatus {
  /** No music. */
  STOPPED,
  /** A track was requested but doesn't play yet. */
  LOADING,
  /** A track is playing. */
  PLAYING,
  /** A track is paused and can be continued. */
  PAUSED,
  /** The last track couldn't be played. */
  ERROR,
  /** The backend was closed and plays nothing anymore. */
  CLOSED
}
