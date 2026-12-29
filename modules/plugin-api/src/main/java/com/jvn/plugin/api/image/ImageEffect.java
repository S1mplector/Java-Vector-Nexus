package com.jvn.plugin.api.image;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a picture into a short animation, for example one whose lines seem to be drawn anew again and again.
 *
 * <p>The work is done once: {@link #prepare} creates all frames in advance and the host keeps them, so that
 * nothing is calculated while drawing. It must run on a background thread, and several threads may use the same
 * object at once, so an effect should keep no changing state. The other methods describe its settings to
 * scripts and the editor.
 */
public interface ImageEffect {
  /**
   * Returns the name of the effect that the editor shows.
   *
   * @return human-readable name, not blank
   */
  String label();
  /**
   * Returns an explanation of the effect for the editor.
   *
   * @return explanation, or an empty text for none
   */
  default String description() { return ""; }
  /**
   * Returns the settings of the effect in the order in which the editor shows them.
   *
   * @return settings, each with a different name
   */
  List<ImageEffectParameter> parameters();
  /**
   * Returns ready-made combinations of settings that the user can choose from.
   *
   * @return changed settings by the name of the preset; settings that a preset leaves out have their default
   *     value
   */
  default Map<String, Map<String, Double>> presets() { return Map.of(); }
  /**
   * Prepares drawings off the UI thread; preserve source dimensions and observe interruption.
   * @param source immutable source pixels
   * @param parameters values validated by {@link #resolve(Map)}
   * @return immutable held-frame animation
   * @throws Exception if preparation fails or is cancelled
   */
  ImageAnimation prepare(ImagePixels source, Map<String, Double> parameters) throws Exception;

  /**
   * Applies schema defaults and rejects unknown, non-finite, or invalid overrides.
   * @param supplied parameter overrides
   * @return immutable complete parameter map
   * @throws IllegalArgumentException if the schema or supplied values are invalid
   */
  default Map<String, Double> resolve(Map<String, Double> supplied) {
    Map<String, Double> resolved = new LinkedHashMap<>();
    for (ImageEffectParameter parameter : parameters()) {
      if (resolved.containsKey(parameter.name())) throw new IllegalArgumentException("Duplicate parameter: " + parameter.name());
      resolved.put(parameter.name(), parameter.validate(supplied.getOrDefault(parameter.name(), parameter.defaultValue())));
    }
    for (String name : supplied.keySet()) {
      if (!resolved.containsKey(name)) throw new IllegalArgumentException("Unknown image effect parameter: " + name);
    }
    return Map.copyOf(resolved);
  }
}
