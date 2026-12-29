package com.jvn.core.scene2d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Describes a text to lay out: its parts with their styles, the limits, and how lines are wrapped and aligned.
 * Create it with {@link #builder()} and pass it to {@link Blitter2D#layoutText}. It can't be changed.
 */
public final class TextLayoutRequest {
  private final List<TextSpan2D> spans;
  private final double maxWidth;
  private final int maxLines;
  private final double lineHeightMultiplier;
  private final TextWrapMode wrapMode;
  private final TextHorizontalAlign alignment;
  private final TextDirection direction;
  private final Locale locale;
  private final String ellipsis;

  /**
   * Checks and copies the settings of a builder.
   *
   * @throws IllegalArgumentException if there is no text or a limit isn't positive
   */
  private TextLayoutRequest(Builder builder) {
    if (builder.spans.isEmpty()) throw new IllegalArgumentException("At least one text span is required");
    if ((!Double.isFinite(builder.maxWidth) && builder.maxWidth != Double.POSITIVE_INFINITY)
        || builder.maxWidth <= 0.0) {
      throw new IllegalArgumentException("maxWidth must be positive");
    }
    if (builder.maxLines <= 0) throw new IllegalArgumentException("maxLines must be positive");
    if (!Double.isFinite(builder.lineHeightMultiplier) || builder.lineHeightMultiplier <= 0.0) {
      throw new IllegalArgumentException("lineHeightMultiplier must be positive and finite");
    }
    this.spans = List.copyOf(builder.spans);
    this.maxWidth = builder.maxWidth;
    this.maxLines = builder.maxLines;
    this.lineHeightMultiplier = builder.lineHeightMultiplier;
    this.wrapMode = builder.wrapMode;
    this.alignment = builder.alignment;
    this.direction = builder.direction;
    this.locale = builder.locale;
    this.ellipsis = builder.ellipsis;
  }

  /** Returns a new builder with the default settings. */
  public static Builder builder() { return new Builder(); }

  /** Returns the parts of the text in their order. */
  public List<TextSpan2D> spans() { return spans; }
  /** Returns the width at which lines wrap. It is infinite if there is no limit. */
  public double maxWidth() { return maxWidth; }
  /** Returns the largest number of lines. */
  public int maxLines() { return maxLines; }
  /** Returns the factor for the normal line height. */
  public double lineHeightMultiplier() { return lineHeightMultiplier; }
  /** Returns where lines may wrap. */
  public TextWrapMode wrapMode() { return wrapMode; }
  /** Returns how lines are aligned. */
  public TextHorizontalAlign alignment() { return alignment; }
  /** Returns the reading direction. */
  public TextDirection direction() { return direction; }
  /** Returns the locale of the text. */
  public Locale locale() { return locale; }
  /** Returns the text that marks where a text was cut off. */
  public String ellipsis() { return ellipsis; }

  /**
   * Collects the settings of a request. By default, text wraps at words, is aligned to the left and has no
   * size limits.
   */
  public static final class Builder {
    private final List<TextSpan2D> spans = new ArrayList<>();
    private double maxWidth = Double.POSITIVE_INFINITY;
    private int maxLines = Integer.MAX_VALUE;
    private double lineHeightMultiplier = 1.0;
    private TextWrapMode wrapMode = TextWrapMode.WORD;
    private TextHorizontalAlign alignment = TextHorizontalAlign.LEFT;
    private TextDirection direction = TextDirection.AUTO;
    private Locale locale = Locale.ROOT;
    private String ellipsis = "…";

    /** Replaces the whole text. */
    public Builder text(String text, TextStyle2D style) {
      spans.clear();
      spans.add(new TextSpan2D(text, style));
      return this;
    }

    /** Adds text in its own style after the text so far. */
    public Builder addSpan(String text, TextStyle2D style) {
      spans.add(new TextSpan2D(text, style));
      return this;
    }

    /** Sets the width at which lines wrap. It must be above 0; infinity means no limit. */
    public Builder maxWidth(double value) { maxWidth = value; return this; }
    /** Sets the largest number of lines, which must be above 0. */
    public Builder maxLines(int value) { maxLines = value; return this; }
    /** Sets the factor for the normal line height, which must be above 0. */
    public Builder lineHeightMultiplier(double value) { lineHeightMultiplier = value; return this; }
    /** Sets where lines may wrap. */
    public Builder wrapMode(TextWrapMode value) { wrapMode = Objects.requireNonNull(value); return this; }
    /** Sets how lines are aligned. */
    public Builder alignment(TextHorizontalAlign value) { alignment = Objects.requireNonNull(value); return this; }
    /** Sets the reading direction. */
    public Builder direction(TextDirection value) { direction = Objects.requireNonNull(value); return this; }
    /** Sets the locale of the text. */
    public Builder locale(Locale value) { locale = Objects.requireNonNull(value); return this; }
    /** Sets the mark that ends a text that was cut off by the line limit. It may be empty. */
    public Builder ellipsis(String value) { ellipsis = Objects.requireNonNull(value); return this; }
    /**
     * Creates the request.
     *
     * @throws IllegalArgumentException if there is no text, or a limit or the line height isn't positive
     */
    public TextLayoutRequest build() { return new TextLayoutRequest(this); }
  }
}
