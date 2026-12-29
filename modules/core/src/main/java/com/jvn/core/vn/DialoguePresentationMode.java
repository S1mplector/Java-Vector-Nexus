package com.jvn.core.vn;

import java.util.Locale;

/** How dialogue is shown on the screen. Scripts choose a mode by its {@link #token()}. */
public enum DialoguePresentationMode {
  /** One line at a time in a box, usually at the bottom of the screen. */
  STANDARD("standard"),
  /** Lines collect below one another on a page that covers the scene, as in a novel. */
  NVL("nvl"),
  /** Each line in a speech bubble near its speaker, see {@link BubbleAnchor}. */
  BUBBLE("bubble");

  private final String token;

  DialoguePresentationMode(String token) {
    this.token = token;
  }

  /** Returns the lower case name that scripts and story variables use for this mode. */
  public String token() {
    return token;
  }

  /**
   * Reads a mode name. {@code normal}, {@code say} and {@code adv} also mean {@link #STANDARD}. Case doesn't
   * matter.
   *
   * @param raw name from a script; may be {@code null}
   * @return the mode, or {@link #STANDARD} for blank and unknown names
   */
  public static DialoguePresentationMode fromToken(String raw) {
    if (raw == null || raw.isBlank()) return STANDARD;
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "nvl" -> NVL;
      case "bubble" -> BUBBLE;
      case "standard", "normal", "say", "adv" -> STANDARD;
      default -> STANDARD;
    };
  }

  /**
   * Reads a mode from a story variable, which may hold a mode or its name.
   *
   * @param value the variable's value; {@code null} if it isn't set
   * @return the mode, or {@link #STANDARD} if the value names none
   */
  public static DialoguePresentationMode fromVariable(Object value) {
    if (value instanceof DialoguePresentationMode mode) return mode;
    return fromToken(value == null ? null : String.valueOf(value));
  }
}
