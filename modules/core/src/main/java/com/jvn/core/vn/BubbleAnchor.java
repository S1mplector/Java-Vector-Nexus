package com.jvn.core.vn;

import java.util.Locale;

/**
 * Side of the screen or character at which a speech bubble is placed. Scripts name an anchor by its
 * {@link #token()}, and story variables may hold either the name or the constant, see {@link #fromVariable}.
 */
public enum BubbleAnchor {
  /** The renderer chooses the side itself. Also stands for blank and unknown names. */
  AUTO("auto"),
  LEFT("left"),
  CENTER("center"),
  RIGHT("right");

  private final String token;

  BubbleAnchor(String token) {
    this.token = token;
  }

  /** Returns the lower case name that scripts and story variables use for this anchor. */
  public String token() {
    return token;
  }

  /**
   * Reads an anchor name or one of its short forms, such as {@code l}, {@code centre} or {@code far_right}. The
   * far positions count as plain left and right. Case doesn't matter.
   *
   * @param raw name from a script; may be {@code null}
   * @return the anchor, or {@link #AUTO} for blank and unknown names
   */
  public static BubbleAnchor fromToken(String raw) {
    if (raw == null || raw.isBlank()) return AUTO;
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "left", "l", "far_left", "farleft" -> LEFT;
      case "center", "centre", "c", "middle" -> CENTER;
      case "right", "r", "far_right", "farright" -> RIGHT;
      default -> AUTO;
    };
  }

  /**
   * Reads an anchor from a story variable, which may hold an anchor or its name.
   *
   * @param value the variable's value; {@code null} if it isn't set
   * @return the anchor, or {@link #AUTO} if the value names none
   */
  public static BubbleAnchor fromVariable(Object value) {
    if (value instanceof BubbleAnchor anchor) return anchor;
    return fromToken(value == null ? null : String.valueOf(value));
  }
}
