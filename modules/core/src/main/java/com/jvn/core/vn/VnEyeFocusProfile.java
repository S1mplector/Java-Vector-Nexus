package com.jvn.core.vn;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How the eyes of a character follow what it looks at, for one of its expressions.
 *
 * <p>A profile tells where the eyes are, which layer shows each of the nine directions of gaze, and how far the
 * eyes move in addition. {@link EyeFocusResolver} calculates the direction from it. Profiles are set up in
 * Puppeteer and kept by {@link VnEyeFocusProfileStore}; without one, {@link #autoDetect} can make one from the
 * names of the layers.
 *
 * <p>Instances don't change.
 */
public final class VnEyeFocusProfile {
  /** Matches layer names with a direction, such as {@code eyes_7} or {@code left-pupil-03-soft}. */
  private static final Pattern AUTO_LAYER_PATTERN = Pattern.compile(
      "(?i)(?:^|[_-])(eyes?|pupils?)[_-]?(0?[1-9])(?:$|[_-])");

  private final String characterId;
  private final String expression;
  private final String sourceAnchor;
  private final double sourceX;
  private final double sourceY;
  private final double deadZone;
  private final double maxNudgePx;
  private final double strength;
  private final Map<Integer, String> layerIds;

  /**
   * Creates a profile. Texts are trimmed, and numbers that aren't finite are replaced with the defaults given
   * below.
   *
   * @param characterId character it applies to
   * @param expression expression it applies to; blank means {@code neutral}
   * @param sourceAnchor name of the point that the eyes look from; may be blank
   * @param sourceX horizontal position of the eyes as a fraction of the sprite's width; default 0.5
   * @param sourceY vertical position of the eyes as a fraction of the sprite's height; default 0.26
   * @param deadZone distance within which the eyes look straight ahead, as a fraction of the sprite's size;
   *     default 0.12
   * @param maxNudgePx how far the eyes move at most, in pixels; default 3
   * @param strength factor for that movement; default 1
   * @param layerIds layer to show for each keypad position from 1 through 9; other and blank entries are
   *     ignored
   */
  public VnEyeFocusProfile(
      String characterId,
      String expression,
      String sourceAnchor,
      double sourceX,
      double sourceY,
      double deadZone,
      double maxNudgePx,
      double strength,
      Map<Integer, String> layerIds
  ) {
    this.characterId = clean(characterId);
    this.expression = clean(expression).isBlank() ? "neutral" : clean(expression);
    this.sourceAnchor = clean(sourceAnchor);
    this.sourceX = finite(sourceX, 0.5);
    this.sourceY = finite(sourceY, 0.26);
    this.deadZone = finite(deadZone, 0.12);
    this.maxNudgePx = finite(maxNudgePx, 3.0);
    this.strength = finite(strength, 1.0);
    Map<Integer, String> copy = new LinkedHashMap<>();
    if (layerIds != null) {
      for (Map.Entry<Integer, String> entry : layerIds.entrySet()) {
        Integer index = entry.getKey();
        String layer = clean(entry.getValue());
        if (index == null || index < 1 || index > 9 || layer.isBlank()) continue;
        copy.put(index, layer);
      }
    }
    this.layerIds = Collections.unmodifiableMap(copy);
  }

  /** Returns the character that the profile applies to; empty if none was given. */
  public String characterId() { return characterId; }
  /** Returns the expression that the profile applies to, never blank. */
  public String expression() { return expression; }
  /** Returns the name of the point that the eyes look from; empty if none was given. */
  public String sourceAnchor() { return sourceAnchor; }
  /** Returns the horizontal position of the eyes as a fraction of the sprite's width. */
  public double sourceX() { return sourceX; }
  /** Returns the vertical position of the eyes as a fraction of the sprite's height. */
  public double sourceY() { return sourceY; }
  /** Returns the distance within which the eyes look straight ahead, as a fraction of the sprite's size. */
  public double deadZone() { return deadZone; }
  /** Returns how far the eyes move at most, in pixels at strength 1. */
  public double maxNudgePx() { return maxNudgePx; }
  /** Returns the factor for the movement of the eyes. */
  public double strength() { return strength; }
  /** Returns the layer for each keypad position that has one. The map is unmodifiable. */
  public Map<Integer, String> layerIds() { return layerIds; }
  /** Returns the layer for a keypad position from 1 through 9, or {@code null} if there is none. */
  public String layerIdFor(int keypadIndex) { return layerIds.get(keypadIndex); }
  /** Returns whether there is a layer for all nine keypad positions. */
  public boolean complete() { return layerIds.size() >= 9; }

  /** Returns the key under which this profile is stored. */
  public String key() {
    return key(characterId, expression);
  }

  /**
   * Returns the key under which a profile is stored, such as {@code hero/happy}.
   *
   * @param characterId character; may be {@code null}
   * @param expression expression; blank means {@code neutral}
   */
  public static String key(String characterId, String expression) {
    String c = clean(characterId);
    String e = clean(expression);
    if (e.isBlank()) e = "neutral";
    return c + "/" + e;
  }

  /**
   * Creates a profile from the names of a character's eye and pupil layers, with default values for everything
   * else. All layers of the character are considered, not only those of the expression. If several layers name
   * the same direction, one of them is used.
   *
   * @param character the character; {@code null} gives no profile
   * @param expression expression that the profile is for; blank means {@code neutral}
   * @return the profile, or empty if no layer names a direction
   */
  public static Optional<VnEyeFocusProfile> autoDetect(VnCharacter character, String expression) {
    if (character == null) return Optional.empty();
    String expr = clean(expression).isBlank() ? "neutral" : clean(expression);
    Map<Integer, String> layers = new LinkedHashMap<>();
    for (String layerId : character.getLayerIds()) {
      int index = detectKeypadIndex(layerId);
      if (index >= 1 && index <= 9) {
        layers.putIfAbsent(index, layerId);
      }
    }
    if (layers.isEmpty()) return Optional.empty();
    return Optional.of(new VnEyeFocusProfile(
        character.getId(),
        expr,
        "eyes",
        0.5,
        0.26,
        0.12,
        3.0,
        1.0,
        layers));
  }

  /**
   * Reads the keypad position from the name of an eye or pupil layer such as {@code eyes_7}, {@code eye07} or
   * {@code hero-pupil-3}.
   *
   * @param layerId id of the layer; may be {@code null}
   * @return the position from 1 through 9, or -1 if the name contains none
   */
  public static int detectKeypadIndex(String layerId) {
    String value = clean(layerId);
    if (value.isBlank()) return -1;
    Matcher matcher = AUTO_LAYER_PATTERN.matcher(value);
    if (!matcher.find()) return -1;
    try {
      return Integer.parseInt(matcher.group(2));
    } catch (NumberFormatException ex) {
      return -1;
    }
  }

  /** Returns a text without surrounding spaces, or an empty text for {@code null}. */
  private static String clean(String raw) {
    return raw == null ? "" : raw.trim();
  }

  /** Returns a value, or the fallback if it is infinite or not a number. */
  private static double finite(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }

  @Override
  public String toString() {
    return String.format(Locale.ROOT, "VnEyeFocusProfile[%s, layers=%d]", key(), layerIds.size());
  }
}
