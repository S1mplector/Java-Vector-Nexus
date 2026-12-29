package com.jvn.core.animation;

import com.jvn.plugin.api.ExtensionEntry;
import com.jvn.plugin.api.ExtensionRegistry;
import com.jvn.plugin.api.animation.AnimationEasing;
import com.jvn.plugin.api.animation.AnimationEasingFrame;
import com.jvn.plugin.api.animation.AnimationParameter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Gives the engine's animation code access to the easing curves of plugins. {@link EasingSpec} uses it, so
 * timelines can name such a curve by its id.
 *
 * <p>The plugin host installs its registry once. The registry is looked at again on each call, so curves of
 * plugins that are switched on or off later are taken into account. Safe for use by several threads as far as
 * the registry is.
 */
public final class EasingExtensions {
  /** The curves of the running plugins, or {@code null} if no plugin host is installed. */
  private static volatile ExtensionRegistry<AnimationEasing> registry;

  private EasingExtensions() {}

  /**
   * Installs the curves of the running plugins for the whole program.
   *
   * @param extensions registry of the plugin host; {@code null} is the same as {@link #clear}
   */
  public static void install(ExtensionRegistry<AnimationEasing> extensions) {
    registry = extensions;
  }

  /** Removes the installed curves. Tests use it so that they don't affect each other. */
  public static void clear() { registry = null; }

  /**
   * Returns the plugin curve with this id. The result is empty when no plugins are installed or the id is
   * blank or unknown.
   */
  public static Optional<AnimationEasing> find(String id) {
    ExtensionRegistry<AnimationEasing> current = registry;
    if (current == null || id == null || id.isBlank()) return Optional.empty();
    return current.find(normalizeId(id));
  }

  /** Returns all curves contributed by plugins. */
  public static List<ExtensionEntry<AnimationEasing>> entries() {
    ExtensionRegistry<AnimationEasing> current = registry;
    return current == null ? List.of() : current.entries();
  }

  /**
   * Completes the parameters for a curve with its defaults and checks them.
   *
   * @param supplied given values by name; may be {@code null}
   * @return a value for each parameter of the curve
   * @throws IllegalArgumentException if a value is outside of its range or a name is unknown
   */
  static Map<String, Double> resolveParameters(AnimationEasing easing, Map<String, Double> supplied) {
    LinkedHashMap<String, Double> resolved = new LinkedHashMap<>();
    for (AnimationParameter parameter : easing.parameters()) {
      double value = supplied != null && supplied.containsKey(parameter.name())
          ? supplied.get(parameter.name()) : parameter.defaultValue();
      if (!Double.isFinite(value) || value < parameter.minimum() || value > parameter.maximum()) {
        throw new IllegalArgumentException("Parameter '" + parameter.name() + "' must be between "
            + parameter.minimum() + " and " + parameter.maximum());
      }
      resolved.put(parameter.name(), value);
    }
    if (supplied != null) {
      for (String name : supplied.keySet()) {
        if (!resolved.containsKey(name)) throw new IllegalArgumentException("Unknown easing parameter: " + name);
      }
    }
    return Map.copyOf(resolved);
  }

  /**
   * Calculates a plugin curve. If the plugin is missing, rejects the parameters, fails or returns no finite
   * number, the progress itself is returned, so that the animation goes on linearly.
   *
   * @param progress position in the animation, 0 through 1
   */
  static double apply(String id, Map<String, Double> supplied, double progress) {
    AnimationEasing easing = find(id).orElse(null);
    if (easing == null) return progress;
    try {
      double value = easing.evaluate(new AnimationEasingFrame(
          progress, resolveParameters(easing, supplied)));
      return Double.isFinite(value) ? value : progress;
    } catch (RuntimeException ignored) {
      return progress;
    }
  }

  /** Returns the form in which ids are looked up: trimmed and in lower case. */
  static String normalizeId(String id) {
    return id.trim().toLowerCase(Locale.ROOT);
  }
}
