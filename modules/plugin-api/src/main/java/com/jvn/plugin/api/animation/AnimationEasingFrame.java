package com.jvn.plugin.api.animation;

import java.util.Map;

/**
 * What an {@link AnimationEasing} gets to calculate one value: how much of the time has passed, and its
 * settings.
 *
 * <p>The host fills in the default of every setting that the script left out, so the curve can read all of its
 * declared parameters without checking for missing ones.
 *
 * @param progress part of the duration that has passed, limited to 0 through 1
 * @param parameters value of each parameter by its name; copied, so it can't be changed afterwards
 */
public record AnimationEasingFrame(double progress, Map<String, Double> parameters) {
  /**
   * Limits the progress and copies the parameters. {@code null} instead of parameters means that there are
   * none.
   */
  public AnimationEasingFrame {
    progress = Math.max(0.0, Math.min(1.0, progress));
    parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
  }

  /** Returns a resolved parameter value.
   * @param name parameter name
   * @return configured or default value supplied by the host
   * @throws IllegalArgumentException when the extension did not declare the name
   */
  public double parameter(String name) {
    Double value = parameters.get(name);
    if (value == null) throw new IllegalArgumentException("Unknown animation parameter: " + name);
    return value;
  }
}
