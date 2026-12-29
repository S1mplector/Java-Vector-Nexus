package com.jvn.core.vn.text;

/**
 * A piece of dialogue text whose characters share the same style. {@link TextParser} creates it, and the
 * renderers draw it. It can't be changed.
 */
public class TextSpan {
  private final String text;
  private final TextEffect effect;
  private final String colorHex; // e.g., "#FF0000" for red
  private final float speedMultiplier; // 1.0 = normal, 0.5 = half speed, 2.0 = double speed
  private final int delayMs; // pause before this span
  private final String rubyText; // Furigana or ruby text to display above

  /** Creates a piece without any style. */
  public TextSpan(String text) {
    this(text, TextEffect.NONE, null, 1.0f, 0, null);
  }

  /** Creates a piece without ruby text. */
  public TextSpan(String text, TextEffect effect, String colorHex, float speedMultiplier, int delayMs) {
    this(text, effect, colorHex, speedMultiplier, delayMs, null);
  }

  /**
   * Creates a piece of text.
   *
   * @param text the text without tags
   * @param effect how it is drawn, {@link TextEffect#NONE} for normal text
   * @param colorHex color such as {@code #FF0000}, or {@code null} for the usual one
   * @param speedMultiplier how fast it appears; 1 is normal and 2 twice as fast
   * @param delayMs pause before it in milliseconds
   * @param rubyText small text shown above it, or {@code null}
   */
  public TextSpan(String text, TextEffect effect, String colorHex, float speedMultiplier, int delayMs, String rubyText) {
    this.text = text;
    this.effect = effect;
    this.colorHex = colorHex;
    this.speedMultiplier = speedMultiplier;
    this.delayMs = delayMs;
    this.rubyText = rubyText;
  }

  public String getText() { return text; }
  public TextEffect getEffect() { return effect; }
  /** The color as written in the tag, or {@code null} for the usual one. It isn't checked. */
  public String getColorHex() { return colorHex; }
  /** How fast the text appears: 1 is normal and 2 twice as fast. */
  public float getSpeedMultiplier() { return speedMultiplier; }
  /** The pause before the text in milliseconds. */
  public int getDelayMs() { return delayMs; }
  /** The small text shown above, or {@code null}. */
  public String getRubyText() { return rubyText; }

  public boolean hasEffect() { return effect != TextEffect.NONE; }
  public boolean hasColor() { return colorHex != null && !colorHex.isEmpty(); }
  public boolean hasSpeedChange() { return speedMultiplier != 1.0f; }
  public boolean hasDelay() { return delayMs > 0; }
  public boolean hasRubyText() { return rubyText != null && !rubyText.isEmpty(); }

  /** Returns the number of characters, without ruby text. */
  public int length() { return text != null ? text.length() : 0; }

  @Override
  public String toString() {
    return "TextSpan{" + text + ", effect=" + effect + ", color=" + colorHex + ", speed=" + speedMultiplier + ", ruby=" + rubyText + "}";
  }
}
