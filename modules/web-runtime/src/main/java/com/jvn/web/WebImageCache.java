package com.jvn.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.teavm.jso.canvas.CanvasImageSource;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLImageElement;

/**
 * Loads the images of a browser game and keeps them for {@link WebRenderer}.
 *
 * <p>A browser loads images in the background, so the first request returns {@code null} and the picture is
 * missing until it has arrived. A callback can report that. The number of images isn't limited; they stay until
 * {@link #clear()}. An image that failed isn't remembered, so the next request, usually in the next frame,
 * tries it again.
 */
public class WebImageCache {
  private static final Logger log = LoggerFactory.getLogger(WebImageCache.class);

  private final Map<String, CanvasImageSource> cache = new HashMap<>();
  private final Map<String, List<Runnable>> loadingCallbacks = new HashMap<>();
  private final Map<String, Boolean> loading = new HashMap<>();

  /**
   * Get or load an image from classpath asset path.
   *
   * @param classpath the asset classpath (e.g., "game/images/hero.png")
   * @return the canvas Image element, or null if not yet loaded
   */
  @SuppressWarnings("NullAway")
  public CanvasImageSource getOrLoad(String classpath) {
    return getOrLoadInternal(classpath, null);
  }

  /**
   * Returns an image, or starts loading it.
   *
   * @param classpath path of the image in the assets, such as {@code game/images/hero.png}
   * @param onLoaded runs once the image has arrived; it isn't called if the image is already there or can't be
   *     loaded. May be {@code null}
   * @return the image, or {@code null} if it isn't loaded yet
   */
  @SuppressWarnings("NullAway")
  public CanvasImageSource getOrLoad(String classpath, Runnable onLoaded) {
    return getOrLoadInternal(classpath, onLoaded);
  }

  /**
   * Does the work of both {@code getOrLoad} methods. An image that is already being loaded isn't requested
   * twice.
   */
  @SuppressWarnings("NullAway")
  private CanvasImageSource getOrLoadInternal(String classpath, Runnable onLoaded) {
    CanvasImageSource cached = cache.get(classpath);
    if (cached != null) {
      return cached;
    }

    // Register callback for when image loads
    if (onLoaded != null) {
      loadingCallbacks.computeIfAbsent(classpath, k -> new ArrayList<>()).add(onLoaded);
    }

    // Start async load if not already loading
    if (!loading.getOrDefault(classpath, false)) {
      loading.put(classpath, true);
      loadImageAsync(classpath);
    }

    return null;
  }

  /** Lets the browser load an image. The result arrives in {@link #onImageLoaded} or {@link #onImageError}. */
  private void loadImageAsync(String classpath) {
    String imageUrl = resolveAssetUrl(classpath);
    HTMLImageElement image = (HTMLImageElement) HTMLDocument.current().createElement("img");
    image.addEventListener("load", event -> onImageLoaded(classpath, image));
    image.addEventListener("error", event -> onImageError(classpath, "Failed to load " + imageUrl));
    image.setSrc(imageUrl);
  }

  /**
   * Stores an image that the browser has loaded and runs the callbacks that wait for it. An exception in one of
   * them is logged and the others still run.
   */
  public void onImageLoaded(String classpath, CanvasImageSource imageElement) {
    loading.remove(classpath);
    cache.put(classpath, imageElement);
    log.debug("Image loaded: {}", classpath);

    // Invoke all pending callbacks
    List<Runnable> callbacks = loadingCallbacks.remove(classpath);
    if (callbacks != null) {
      for (Runnable cb : callbacks) {
        try {
          cb.run();
        } catch (Exception e) {
          log.error("Error in image load callback", e);
        }
      }
    }
  }

  /** Logs that an image couldn't be loaded and drops the callbacks that wait for it. */
  public void onImageError(String classpath, String error) {
    loading.remove(classpath);
    log.error("Failed to load image {}: {}", classpath, error);
    loadingCallbacks.remove(classpath);
  }

  /**
   * Clear the entire image cache.
   */
  public void clear() {
    cache.clear();
    loadingCallbacks.clear();
    loading.clear();
  }

  /**
   * Returns the address of an asset on the web page. Paths are placed below {@code assets/}, while complete
   * addresses beginning with {@code http:}, {@code https:}, {@code data:} or {@code blob:} are used as they
   * are.
   *
   * @throws IllegalArgumentException if the path is missing or blank
   */
  static String resolveAssetUrl(String classpath) {
    if (classpath == null || classpath.isBlank()) {
      throw new IllegalArgumentException("Web asset path must not be blank");
    }
    String normalized = classpath.replace('\\', '/');
    if (normalized.startsWith("data:")
        || normalized.startsWith("blob:")
        || normalized.startsWith("https://")
        || normalized.startsWith("http://")) {
      return normalized;
    }
    while (normalized.startsWith("/")) normalized = normalized.substring(1);
    return normalized.startsWith("assets/") ? normalized : "assets/" + normalized;
  }
}
