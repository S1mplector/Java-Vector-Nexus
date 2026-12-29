package com.jvn.core.vn;

import java.util.Locale;

/**
 * Settings of the audio visualizer, which draws bars that move with the music.
 *
 * <p>The settings are story variables, so that saves and rollback keep them. Script commands set them, and the
 * renderer reads them on each frame. This class holds the names of these variables, their limits and defaults,
 * and the rules for reading their values, so that both sides agree. A variable that isn't set means its
 * default.
 */
public final class VnAudioVisualizerConfig {
  private VnAudioVisualizerConfig() {
  }

  /** Variable that switches the visualizer on, read with {@link #isTruthy}. */
  public static final String VAR_ENABLED = "ui.audioVisualizer";
  /** Variable with the number of bars, see {@link #clampBars}. */
  public static final String VAR_BARS = "ui.audioVisualizerBars";
  /** Variable with the color of the bars, or {@link #AUTO}. */
  public static final String VAR_COLOR = "ui.audioVisualizerColor";
  /** Variable with the second color, or {@link #AUTO}. */
  public static final String VAR_ACCENT = "ui.audioVisualizerAccent";
  /** Variable with the opacity, see {@link #clampAlpha}. */
  public static final String VAR_ALPHA = "ui.audioVisualizerAlpha";
  /** Variable that switches the glow around the bars off. */
  public static final String VAR_GLOW = "ui.audioVisualizerGlow";
  /** Variable with the style, see {@link #normalizeStyle}. */
  public static final String VAR_STYLE = "ui.audioVisualizerStyle";
  /** Variable with the height, see {@link #clampHeight}. */
  public static final String VAR_HEIGHT = "ui.audioVisualizerHeight";
  /** Variable with the drawing order. */
  public static final String VAR_Z = "ui.audioVisualizerZ";

  public static final int MIN_BARS = 8;
  public static final int MAX_BARS = 96;
  public static final int DEFAULT_BARS = 48;

  public static final double MIN_ALPHA = 0.10;
  public static final double MAX_ALPHA = 1.00;
  public static final double DEFAULT_ALPHA = 0.86;

  public static final double MIN_HEIGHT = 0.20;
  public static final double MAX_HEIGHT = 1.00;
  public static final double DEFAULT_HEIGHT = 0.84;

  /** Drawing order if the variable isn't set. */
  public static final int DEFAULT_Z = -100;

  public static final String STYLE_DYNAMIC = "dynamic";
  public static final String STYLE_MINIMAL = "minimal";
  public static final String DEFAULT_STYLE = STYLE_DYNAMIC;

  /** Value that leaves a setting to the engine, see {@link #isAutoToken}. */
  public static final String AUTO = "auto";
  /**
   * Age in nanoseconds from which audio data counts as outdated. Without newer data, the visualizer is no
   * longer driven by the sound.
   */
  public static final long STALE_NS = 700_000_000L;

  /** Limits a number of bars to {@link #MIN_BARS} through {@link #MAX_BARS}. */
  public static int clampBars(int value) {
    return Math.max(MIN_BARS, Math.min(MAX_BARS, value));
  }

  /** Limits an opacity to {@link #MIN_ALPHA} through {@link #MAX_ALPHA}. */
  public static double clampAlpha(double value) {
    return Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, value));
  }

  /** Limits a height to {@link #MIN_HEIGHT} through {@link #MAX_HEIGHT}. */
  public static double clampHeight(double value) {
    return Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, value));
  }

  /**
   * Returns the style that a name stands for. Case doesn't matter.
   *
   * @param raw name from a script; may be {@code null}
   * @return {@link #STYLE_MINIMAL} if it is named, and {@link #STYLE_DYNAMIC} otherwise, also for unknown names
   */
  public static String normalizeStyle(String raw) {
    if (raw == null || raw.isBlank()) return DEFAULT_STYLE;
    String style = raw.trim().toLowerCase(Locale.ROOT);
    if (STYLE_MINIMAL.equals(style)) return STYLE_MINIMAL;
    return STYLE_DYNAMIC;
  }

  /**
   * Returns whether a variable's value means yes: {@code true}, a number other than 0, or one of the texts
   * {@code 1}, {@code true}, {@code on} and {@code yes} in any case. Everything else means no.
   *
   * @param value the variable's value; {@code null} if it isn't set
   */
  public static boolean isTruthy(Object value) {
    if (value == null) return false;
    if (value instanceof Boolean b) return b;
    if (value instanceof Number n) return n.doubleValue() != 0.0;
    if (value instanceof String s) {
      String t = s.trim().toLowerCase(Locale.ROOT);
      return "1".equals(t) || "true".equals(t) || "on".equals(t) || "yes".equals(t);
    }
    return false;
  }

  /**
   * Reads a word that switches something on ({@code on}, {@code show}, {@code true}, {@code 1}, {@code yes}) or
   * off ({@code off}, {@code hide}, {@code false}, {@code 0}, {@code no}). Case doesn't matter.
   *
   * @return whether it means on, or {@code null} if the word is neither, so that the caller can report or
   *     ignore it
   */
  public static Boolean parseBooleanToken(String raw) {
    if (raw == null || raw.isBlank()) return null;
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "on", "show", "true", "1", "yes" -> Boolean.TRUE;
      case "off", "hide", "false", "0", "no" -> Boolean.FALSE;
      default -> null;
    };
  }

  /**
   * Returns whether a value leaves the choice to the engine. That is the word {@code auto} in any case, and
   * also a blank or missing value.
   */
  public static boolean isAutoToken(String raw) {
    return raw == null || raw.isBlank() || AUTO.equalsIgnoreCase(raw.trim());
  }
}
