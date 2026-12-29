package com.jvn.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds the renderers that are on the classpath.
 *
 * <p>Every backend announces a {@link RendererFactory} to Java's {@link ServiceLoader}. The registry looks them
 * up once, when it is created, and finds them by {@link RendererFactory#getRendererName()}. A backend listed
 * here can still be incomplete: the mobile ones, for example, can't run a game.
 */
public class RendererRegistry {
  private static final Logger log = LoggerFactory.getLogger(RendererRegistry.class);

  private final Map<String, RendererFactory> factories = new HashMap<>();

  /**
   * Load all available renderer factories from the classpath.
   */
  public RendererRegistry() {
    loadFactories();
  }

  /**
   * Asks the service loader for all factories. If two have the same name, the later one is kept. A warning is
   * logged if there are none.
   */
  private void loadFactories() {
    ServiceLoader<RendererFactory> loader = ServiceLoader.load(RendererFactory.class);
    for (RendererFactory factory : loader) {
      String name = factory.getRendererName();
      factories.put(name, factory);
      log.debug("Registered renderer: {}", name);
    }
    if (factories.isEmpty()) {
      log.warn("No renderer factories found on classpath");
    }
  }

  /**
   * Get a renderer factory by name.
   *
   * @param name the renderer name (e.g., "JavaFX", "Canvas 2D", "Android Canvas")
   * @return the factory, or null if not found
   */
  public @Nullable RendererFactory get(String name) {
    return factories.get(name);
  }

  /**
   * Returns one of the factories. If there are several, which one it is isn't defined, so use
   * {@link #get(String)} to choose.
   *
   * @return a factory, or {@code null} if there is none
   */
  public @Nullable RendererFactory getFirst() {
    return factories.values().stream().findFirst().orElse(null);
  }

  /**
   * List all available renderer names.
   *
   * @return list of registered renderer names
   */
  public List<String> getAvailableRenderers() {
    return new ArrayList<>(factories.keySet());
  }

  /**
   * Check if a specific renderer is available.
   *
   * @param name the renderer name
   * @return true if registered
   */
  public boolean isAvailable(String name) {
    return factories.containsKey(name);
  }
}
