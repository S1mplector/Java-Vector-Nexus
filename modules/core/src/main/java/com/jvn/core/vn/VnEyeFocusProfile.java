package com.jvn.core.vn;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Character-specific mapping from keypad gaze positions to pupil/eye layers.
 */
public final class VnEyeFocusProfile {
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
   * Creates a profile. Numbers that aren't finite are replaced with defaults.
   *
   * @param characterId character it applies to
   * @param expression expression it applies to; blank means {@code neutral}
   * @param sourceAnchor name of the point that the eyes look from
   * @param sourceX horizontal position of the eyes as a fraction of the sprite's width
   * @param sourceY vertical position of the eyes as a fraction of the sprite's height
   * @param deadZone distance within which the eyes look straight ahead, as a fraction of the sprite's size
   * @param maxNudgePx how far the eyes move at most, in pixels
   * @param strength factor for that movement
   * @param layerIds layer to show for each keypad position from 1 through 9; other entries are ignored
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

  public String characterId() { return characterId; }
  public String expression() { return expression; }
  public String sourceAnchor() { return sourceAnchor; }
  public double sourceX() { return sourceX; }
  public double sourceY() { return sourceY; }
  public double deadZone() { return deadZone; }
  public double maxNudgePx() { return maxNudgePx; }
  public double strength() { return strength; }
  public Map<Integer, String> layerIds() { return layerIds; }
  /** Returns the layer for a keypad position, or {@code null} if there is none. */
  public String layerIdFor(int keypadIndex) { return layerIds.get(keypadIndex); }
  /** Returns whether there is a layer for all nine directions. */
  public boolean complete() { return layerIds.size() >= 9; }

  /** Returns the key under which this profile is stored. */
  public String key() {
    return key(characterId, expression);
  }

  /** Returns the key for a character and expression. A blank expression means {@code neutral}. */
  public static String key(String characterId, String expression) {
    String c = clean(characterId);
    String e = clean(expression);
    if (e.isBlank()) e = "neutral";
    return c + "/" + e;
  }

  /**
   * Creates a profile from the names of a character's eye layers. Empty if none of them names a direction.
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

  /** Returns the keypad position in the name of an eye or pupil layer such as {@code eyes_7}, or -1 if there is none. */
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

  private static String clean(String raw) {
    return raw == null ? "" : raw.trim();
  }

  private static double finite(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }

  @Override
  public String toString() {
    return String.format(Locale.ROOT, "VnEyeFocusProfile[%s, layers=%d]", key(), layerIds.size());
  }
}
