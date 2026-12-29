package com.jvn.plugin.api.animation;

import com.jvn.plugin.api.Registration;

/**
 * Adds easing curves for the calling plugin.
 *
 * <p>Scripts refer to a curve by its id, which must be qualified with a dot, such as {@code hello.elastic-pop}.
 * The plugin needs the {@code animation.easing} capability. {@link AnimationEasingDefinition} creates curves
 * without a class of their own.
 */
public interface AnimationContributions {
  /**
   * Contributes a named easing curve owned by the calling plugin.
   * @param id stable, qualified script-facing ID
   * @param easing metadata and evaluator
   * @return idempotent early-unregistration handle
   */
  Registration easing(String id, AnimationEasing easing);
}
