package com.jvn.core.vn;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.HashMap;
import java.util.Map;

/**
 * A step of the story that starts or ends a particle effect such as snow or rain. Only one effect is active at
 * a time.
 *
 * <p>A command names a {@link Preset} and can adjust it. The settings are applied on top of the preset's own
 * values by {@link VnParticlePresetLibrary}:
 * <ul>
 * <li><b>intensity</b>: how dense the effect is, from 0 to 1</li>
 * <li><b>layer</b>: drawing order; the default 100 is in front of the scene</li>
 * <li><b>opacity</b>: factor for the opacity of the particles, from 0 to 1</li>
 * <li><b>speed</b>: factor for the speed of the particles</li>
 * <li><b>wind</b>: horizontal acceleration in scene units per second squared</li>
 * <li><b>duration</b>: time in milliseconds after which the effect ends; 0 for never</li>
 * <li><b>tint</b>: color instead of the preset's, as packed ARGB</li>
 * <li><b>texture</b>: picture to draw for each particle</li>
 * <li><b>size</b>: factor for the size of the particles</li>
 * <li><b>prewarm</b>: time in milliseconds that the effect has already run when it first appears</li>
 * </ul>
 *
 * <p>Use {@link #start(Preset)} for the preset as it is, {@link #builder(Preset)} to adjust it, and
 * {@link #stop()} to end the current effect. Values out of range are limited when the command is built.
 * Instances don't change.
 */
public class VnParticleCommand {
  /**
   * Longest time in milliseconds that an effect can run in advance. A longer one would hold up the thread that
   * draws the scene.
   */
  private static final long MAX_PREWARM_MS = 60_000L;

  /** The built-in effects. {@code NONE} ends the current one. */
  public enum Preset {
    SNOW,
    RAIN,
    SAKURA,
    FIREFLIES,
    DUST,
    LEAVES,
    NONE;

    /**
     * Reads an effect name or another word for it, such as {@code petals} for {@link #SAKURA}. Case doesn't
     * matter.
     *
     * @param token name from a script; may be {@code null}
     * @return the effect, or {@link #NONE} for blank and unknown names and for {@code off}, {@code stop} and
     *     {@code clear}
     */
    public static Preset parse(String token) {
      if (token == null || token.isBlank()) return NONE;
      return switch (token.trim().toUpperCase(java.util.Locale.ENGLISH)) {
        case "SNOW" -> SNOW;
        case "RAIN" -> RAIN;
        case "SAKURA", "PETALS", "CHERRY" -> SAKURA;
        case "FIREFLIES", "FIREFLY" -> FIREFLIES;
        case "DUST", "MOTES" -> DUST;
        case "LEAVES", "LEAF" -> LEAVES;
        case "NONE", "OFF", "STOP", "CLEAR" -> NONE;
        default -> NONE;
      };
    }
  }

  // ── Required ────────────────────────────────────────────────────────────
  private final Preset preset;
  private final float intensity;
  private final int layer;
  private final boolean stop;

  // ── Optional shaping parameters (defaults preserve preset behaviour) ───
  private final double opacityScale;
  private final double speedScale;
  private final double windX;
  private final long durationMs;
  private final String texturePath;
  private final double sizeScale;
  private final long prewarmMs;
  /** Packed ARGB; {@code null} = use preset colour. */
  private final Integer tintArgb;

  /**
   * Takes over the builder's settings and limits them to their ranges.
   *
   * @param stop whether the command ends the current effect instead of starting one
   */
  private VnParticleCommand(Builder b, boolean stop) {
    this.preset = b.preset;
    this.intensity = Scalars.clamp01(b.intensity);
    this.layer = b.layer;
    this.stop = stop;
    this.opacityScale = Scalars.clamp01(b.opacityScale);
    this.speedScale = Math.max(0.0, b.speedScale);
    this.windX = b.windX;
    this.durationMs = Math.max(0L, b.durationMs);
    this.texturePath = normalizePath(b.texturePath);
    this.sizeScale = Math.max(0.0, b.sizeScale);
    this.prewarmMs = Math.max(0L, Math.min(MAX_PREWARM_MS, b.prewarmMs));
    this.tintArgb = b.tintArgb;
  }

  /** Returns a command that starts an effect with the default settings, which include half intensity. */
  public static VnParticleCommand start(Preset preset) {
    return new Builder(preset).build();
  }

  /**
   * Returns a command that starts an effect with otherwise default settings.
   *
   * @param preset the effect
   * @param intensity density from 0 to 1
   * @param layer drawing order
   */
  public static VnParticleCommand start(Preset preset, float intensity, int layer) {
    return new Builder(preset).intensity(intensity).layer(layer).build();
  }

  /** Returns the command that ends the current effect, whichever it is. */
  public static VnParticleCommand stop() {
    Builder b = new Builder(Preset.NONE);
    b.intensity = 0f;
    b.layer = 0;
    return new VnParticleCommand(b, true);
  }

  /** Starts a command for an effect that can be adjusted. A {@code null} preset counts as {@link Preset#NONE}. */
  public static Builder builder(Preset preset) {
    return new Builder(preset);
  }

  /**
   * Returns the command as texts by name, for a save. {@link #fromValues} reads them. A texture or tint that
   * isn't set is left out, and so is whether it is a stop command, because only running effects are saved.
   */
  public Map<String, String> toValues() {
    Map<String, String> values = new HashMap<>();
    values.put("preset", preset.name());
    values.put("intensity", Float.toString(intensity));
    values.put("layer", Integer.toString(layer));
    values.put("opacity", Double.toString(opacityScale));
    values.put("speed", Double.toString(speedScale));
    values.put("wind", Double.toString(windX));
    values.put("duration", Long.toString(durationMs));
    values.put("size", Double.toString(sizeScale));
    values.put("prewarm", Long.toString(prewarmMs));
    if (texturePath != null) values.put("texture", texturePath);
    if (tintArgb != null) values.put("tint", Integer.toString(tintArgb));
    return values;
  }

  /**
   * Reads {@link #toValues()}. Missing or damaged values get their defaults.
   *
   * @return the command, or {@code null} if the values name no effect
   */
  public static VnParticleCommand fromValues(Map<String, String> values) {
    Preset preset = Preset.parse(values.get("preset"));
    if (preset == Preset.NONE) return null;
    Builder builder = new Builder(preset);
    builder.intensity((float) TextValues.parseFiniteDouble(values.get("intensity"), builder.intensity));
    builder.layer((int) TextValues.parseFiniteDouble(values.get("layer"), builder.layer));
    builder.opacity(TextValues.parseFiniteDouble(values.get("opacity"), builder.opacityScale));
    builder.speed(TextValues.parseFiniteDouble(values.get("speed"), builder.speedScale));
    builder.wind(TextValues.parseFiniteDouble(values.get("wind"), builder.windX));
    builder.duration((long) TextValues.parseFiniteDouble(values.get("duration"), builder.durationMs));
    builder.size(TextValues.parseFiniteDouble(values.get("size"), builder.sizeScale));
    builder.prewarm((long) TextValues.parseFiniteDouble(values.get("prewarm"), builder.prewarmMs));
    builder.texture(values.get("texture"));
    double tint = TextValues.parseFiniteDouble(values.get("tint"), Double.NaN);
    if (!Double.isNaN(tint)) builder.tint((int) tint);
    return builder.build();
  }

  // ── Accessors ──────────────────────────────────────────────────────────
  /** Returns the effect; {@link Preset#NONE} for a stop command. */
  public Preset getPreset() { return preset; }
  /** Returns the density from 0 to 1. */
  public float getIntensity() { return intensity; }
  /** Returns the drawing order. */
  public int getLayer() { return layer; }
  /** Returns whether the command ends the current effect instead of starting one. */
  public boolean isStop() { return stop; }
  /** Returns the factor for the opacity of the particles, from 0 to 1. */
  public double getOpacityScale() { return opacityScale; }
  /** Returns the factor for the speed of the particles, at least 0. */
  public double getSpeedScale() { return speedScale; }
  /** Returns the horizontal acceleration in scene units per second squared; positive to the right. */
  public double getWindX() { return windX; }
  /** Returns after how many milliseconds the effect ends by itself, or 0 for never. */
  public long getDurationMs() { return durationMs; }
  /** Returns the picture for each particle, with forward slashes, or {@code null} for the preset's own look. */
  public String getTexturePath() { return texturePath; }
  /** Returns the factor for the size of the particles, at least 0. */
  public double getSizeScale() { return sizeScale; }
  /** Returns how many milliseconds the effect has already run when it first appears, at most one minute. */
  public long getPrewarmMs() { return prewarmMs; }
  /** Returns the color as packed ARGB, or {@code null} for the preset's colors. */
  public Integer getTintArgb() { return tintArgb; }

  // ── Builder ────────────────────────────────────────────────────────────

  /**
   * Collects the settings of a command that starts an effect. Values are limited to their ranges by
   * {@link #build}. All settings are optional.
   */
  public static final class Builder {
    private final Preset preset;
    private float intensity = 0.5f;
    private int layer = 100;
    private double opacityScale = 1.0;
    private double speedScale = 1.0;
    private double windX = 0.0;
    private long durationMs = 0L;
    private String texturePath = null;
    private double sizeScale = 1.0;
    private long prewarmMs = 0L;
    private Integer tintArgb = null;

    /**
     * Creates a builder with the default settings.
     *
     * @param preset the effect; {@code null} counts as {@link Preset#NONE}
     */
    Builder(Preset preset) {
      this.preset = preset == null ? Preset.NONE : preset;
    }

    /** Sets the density from 0 to 1. The default is 0.5. */
    public Builder intensity(float v)       { this.intensity = v; return this; }
    /** Sets the drawing order. The default 100 is in front of the scene. */
    public Builder layer(int v)             { this.layer = v; return this; }
    /** Sets the factor for the opacity of the particles, from 0 to 1. The default is 1. */
    public Builder opacity(double v)        { this.opacityScale = v; return this; }
    /** Sets the factor for the speed of the particles. The default is 1. */
    public Builder speed(double v)          { this.speedScale = v; return this; }
    /**
     * Sets the horizontal acceleration in scene units per second squared; positive to the right. The default is
     * 0.
     */
    public Builder wind(double v)           { this.windX = v; return this; }
    /** Sets after how many milliseconds the effect ends. The default 0 means never. */
    public Builder duration(long ms)        { this.durationMs = ms; return this; }
    /** Sets the picture for each particle, or {@code null} for the preset's own look. */
    public Builder texture(String path)      { this.texturePath = path; return this; }
    /** Sets the factor for the size of the particles. The default is 1. */
    public Builder size(double scale)        { this.sizeScale = scale; return this; }
    /**
     * Sets how many milliseconds the effect has already run when it first appears. The default is 0, and more
     * than one minute counts as one minute.
     */
    public Builder prewarm(long ms)          { this.prewarmMs = ms; return this; }
    /**
     * Sets the color as packed ARGB, or {@code null} for the preset's colors. If its alpha is 0, only the color
     * is used.
     */
    public Builder tint(Integer argb)       { this.tintArgb = argb; return this; }

    public VnParticleCommand build() {
      return new VnParticleCommand(this, false);
    }
  }

  /** Replaces backslashes by forward slashes. A blank path becomes {@code null}. */
  private static String normalizePath(String path) {
    if (path == null) return null;
    String normalized = path.trim().replace('\\', '/');
    return normalized.isEmpty() ? null : normalized;
  }
}
