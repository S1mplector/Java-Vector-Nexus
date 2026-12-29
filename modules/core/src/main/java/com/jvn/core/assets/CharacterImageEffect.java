package com.jvn.core.assets;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The image effect that a story applies to a character, with its parameters. The settings are ordinary
 * variables of the story, so they are saved and rolled back with them.
 *
 * @param id id of the effect in {@link ImageEffects}; empty for none
 * @param parameters values by name, unmodifiable
 */
public record CharacterImageEffect(String id, Map<String, Double> parameters) {
  /** Stands for no effect. */
  public static final CharacterImageEffect NONE = new CharacterImageEffect("", Map.of());
  public CharacterImageEffect { parameters = Map.copyOf(parameters); }
  /**
   * Reads a character's effect from the variables {@code character.<id>.imageEffect} and
   * {@code character.<id>.imageEffect.<parameter>}. A parameter with the value {@code default} counts as not
   * set.
   *
   * @return the effect, or {@link #NONE} if it is missing, {@code none} or {@code off}
   * @throws IllegalArgumentException if a parameter isn't a finite number
   */
  public static CharacterImageEffect from(Map<String, Object> variables, String characterId) {
    String key = "character." + characterId + ".imageEffect";
    String id = String.valueOf(variables.getOrDefault(key, "")).trim();
    if (id.isEmpty() || id.equalsIgnoreCase("none") || id.equalsIgnoreCase("off")) return NONE;
    Map<String, Double> parameters = new LinkedHashMap<>();
    String prefix = key + ".";
    for (var entry : variables.entrySet()) {
      if (!entry.getKey().startsWith(prefix)) continue;
      Object value = entry.getValue();
      // 'default' removes an override without needing to delete a saved variable.
      if ("default".equals(value)) continue;
      double number = value instanceof Number n ? n.doubleValue() : Double.parseDouble(String.valueOf(value));
      if (!Double.isFinite(number)) throw new IllegalArgumentException("Non-finite image effect parameter");
      parameters.put(entry.getKey().substring(prefix.length()), number);
    }
    return new CharacterImageEffect(id, parameters);
  }
}
