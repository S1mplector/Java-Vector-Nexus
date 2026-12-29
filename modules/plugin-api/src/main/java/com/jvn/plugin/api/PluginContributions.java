package com.jvn.plugin.api;

import com.jvn.plugin.api.animation.AnimationContributions;

/**
 * A shorter way for a plugin to add animations and image effects.
 *
 * <p>It leads to the same registries as {@link PluginContext#registries()} and has the same rules: the
 * capability must be in the manifest, and the host removes the extensions when the plugin stops. A plugin gets
 * it from {@link PluginContext#contribute()}.
 */
public interface PluginContributions {
  /**
   * Returns the plugin-owned animation authoring surface.
   * @return animation contributions
   */
  AnimationContributions animations();
  /** Returns the image-effect authoring surface, added in Plugin API 1.2.
   * @return image-effect contributions
   */
  default com.jvn.plugin.api.image.ImageEffectContributions images() {
    throw new UnsupportedOperationException("This host does not provide image effects");
  }
}
