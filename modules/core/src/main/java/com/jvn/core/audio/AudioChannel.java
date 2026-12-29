package com.jvn.core.audio;

/** The kinds of sound, each with its own volume. */
public enum AudioChannel {
  /** Background music, one track at a time. */
  BGM,
  /** Sound effects. */
  SFX,
  /** Spoken lines. */
  VOICE,
  /** All kinds together. Its volume is multiplied with that of the others. */
  MASTER
}
