package com.jvn.core.scene2d;

import java.util.Objects;

/**
 * A piece of text in one style, as part of a {@link TextLayoutRequest}. Neither value may be {@code null}.
 *
 * @param text the text, which may contain line breaks
 * @param style its font, size and color
 */
public record TextSpan2D(String text, TextStyle2D style) {
  public TextSpan2D {
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(style, "style");
  }
}
