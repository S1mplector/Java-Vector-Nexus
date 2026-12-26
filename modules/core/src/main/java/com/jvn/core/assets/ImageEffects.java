package com.jvn.core.assets;

import com.jvn.plugin.api.ExtensionRegistry;
import com.jvn.plugin.api.image.ImageEffect;

/** Live bridge shared by editor previews and runtime image renderers. */
public final class ImageEffects {
  private static volatile ExtensionRegistry<ImageEffect> registry;
  private ImageEffects() {}
  /** Sets where image effects are looked up. */
  public static void install(ExtensionRegistry<ImageEffect> extensions) { registry = extensions; }
  /** Returns the installed effects, or {@code null} if there are none. */
  public static ExtensionRegistry<ImageEffect> registry() { return registry; }
  /** Removes the installed effects. */
  public static void clear() { registry = null; }
}
