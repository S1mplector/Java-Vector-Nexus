package com.jvn.core.assets;

import com.jvn.plugin.api.ExtensionRegistry;
import com.jvn.plugin.api.image.ImageEffect;

/**
 * Gives the image renderers of the game and the editor access to the image effects of plugins. The plugin host
 * installs its registry, and lookups always use its current contents.
 */
public final class ImageEffects {
  private static volatile ExtensionRegistry<ImageEffect> registry;
  private ImageEffects() {}
  /** Sets where image effects are looked up, for the whole program. {@code null} is the same as {@link #clear}. */
  public static void install(ExtensionRegistry<ImageEffect> extensions) { registry = extensions; }
  /** Returns the installed effects, or {@code null} if there are none. */
  public static ExtensionRegistry<ImageEffect> registry() { return registry; }
  /** Removes the installed effects. */
  public static void clear() { registry = null; }
}
