package com.jvn.plugin.api.image;

import com.jvn.plugin.api.Registration;

/**
 * Adds image effects for the calling plugin, which needs the {@code image.effect} capability.
 *
 * <p>The id must be qualified with a dot and in lower case, such as {@code pikupiku.lineboil}. The host checks
 * the default settings and all presets of the effect when it is added.
 */
@FunctionalInterface
public interface ImageEffectContributions {
  /**
   * Registers an effect owned by the contributing plugin.
   * @param id qualified effect identifier
   * @param effect thread-safe effect implementation
   * @return handle that unregisters this contribution when closed
   */
  Registration effect(String id, ImageEffect effect);
}
