package com.jvn.plugin.api.animation;

import java.util.List;

/**
 * An easing curve that a plugin adds: it decides how far a movement has come at each moment of its duration.
 *
 * <p>{@link #evaluate} is called while an animation plays, possibly for many movements in every frame. It
 * should therefore be fast and always return the same result for the same input. The other methods describe the
 * curve and its settings to the author of a game.
 *
 * <p>{@link AnimationEasingDefinition#easing(String)} creates one without a separate class.
 */
public interface AnimationEasing {
  /**
   * Returns the author-facing display name.
   * @return display name
   */
  String label();
  /**
   * Returns a concise author-facing explanation.
   * @return explanation or empty text
   */
  default String description() { return ""; }
  /**
   * Returns the editor catalog category.
   * @return category
   */
  default String category() { return "Plugin"; }
  /**
   * Returns optional external documentation.
   * @return URL or empty text
   */
  default String documentationUrl() { return ""; }
  /**
   * Returns the accepted numeric inputs.
   * @return immutable parameter descriptors
   */
  default List<AnimationParameter> parameters() { return List.of(); }
  /**
   * Evaluates the curve for one sample.
   * @param frame clamped progress and validated parameters
   * @return interpolated progress; finite overshoot values are allowed
   */
  double evaluate(AnimationEasingFrame frame);
}
