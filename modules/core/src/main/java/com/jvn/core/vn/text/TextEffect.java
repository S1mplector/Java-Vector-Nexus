package com.jvn.core.vn.text;

/**
 * How a piece of dialogue is drawn. {@link TextParser} chooses the effect from tags such as {@code {shake}}. A
 * piece of text has only one effect, so bold text can't also shake.
 */
public enum TextEffect {
  NONE,       // No effect
  SHAKE,      // Text shakes/vibrates
  WAVE,       // Text moves in a wave pattern
  BOUNCE,     // Text bounces up and down
  FADE_IN,    // Text fades in
  RAINBOW,    // Text cycles through colors
  BOLD,       // Bold text (render thicker)
  ITALIC,     // Italic text (render slanted)
  TYPEWRITER  // Extra delay between characters
}
