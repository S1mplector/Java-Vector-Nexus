package com.jvn.fx.vn;

import java.io.File;
import java.net.URL;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.assets.BoundedImageCache;
import com.jvn.core.config.VnConfig;
import com.jvn.fx.FxImageMemory;
import com.jvn.fx.image.RecentMisses;

import javafx.scene.image.Image;

/**
 * Loads and caches the pictures a story uses, from its assets, the classpath or its project folder.
 *
 * <p>Backgrounds have a cache of their own. Otherwise a change of expression, which loads many large sprite
 * layers, could push out the background, and the scene would be black until it is loaded again.
 *
 * <p>Pictures for the interface and backgrounds are loaded in the background and may appear a few frames later.
 * Sprite layers are loaded at once with {@link #loadSpriteLayer}. A file that isn't found is not searched for
 * on every frame, but is tried again after a short time. For use on the JavaFX thread only.
 */
final class VnImages {
  private static final Logger log = LoggerFactory.getLogger(VnImages.class);
  static final long MIB = 1024L * 1024L;
  static final long SOURCE_IMAGE_CACHE_BUDGET_BYTES = 96L * MIB;
  static final long BACKGROUND_IMAGE_CACHE_BUDGET_BYTES = 48L * MIB;

  /** Sprite layers and UI pictures. */
  final BoundedImageCache<Image> imageCache = new BoundedImageCache<>(
      VnConfig.defaults().getImageCacheMaxEntries(), SOURCE_IMAGE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  // Backgrounds must remain resident while expression changes churn through full-canvas sprite
  // layers. Reloading them asynchronously leaves the cleared canvas black for a frame.
  final BoundedImageCache<Image> backgroundImageCache = new BoundedImageCache<>(
      16, BACKGROUND_IMAGE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);

  /** Pictures that were not found. */
  private final RecentMisses missing = new RecentMisses();
  /** Sprite layers that were not found or can not be read, which would otherwise be decoded again on every frame. */
  private final RecentMisses unusableLayers = new RecentMisses();
  private File projectRoot;

  /**
   * Sets the project folder in which pictures are searched for last. Failed searches are forgotten, but
   * pictures already in the cache stay; call {@link #clear()} to drop these as well.
   *
   * @param root project folder, or {@code null} for none
   */
  void setProjectRoot(File root) {
    projectRoot = root;
    missing.clear();
    unusableLayers.clear();
  }

  /** Drops all pictures and forgets failed searches, so that changed files are read again. */
  void clear() {
    imageCache.clear();
    backgroundImageCache.clear();
    missing.clear();
    unusableLayers.clear();
  }

  /**
   * Returns a picture for the interface or another small one, and starts loading it if necessary.
   *
   * @param path path as written in the project; may be {@code null}
   * @return the picture, which may still be loading, or {@code null} if it wasn't found
   */
  Image load(String path) {
    if (path == null) return null;

    return imageCache.computeIfAbsent(path, this::loadInBackground);
  }

  /**
   * Returns a background and starts loading it if necessary. Backgrounds are kept separately from other
   * pictures.
   *
   * @param path path as written in the project; may be {@code null}
   * @return the picture, which may still be loading, or {@code null} if it wasn't found
   */
  Image loadBackground(String path) {
    if (path == null) return null;
    return backgroundImageCache.computeIfAbsent(path, key -> {
      // A sprite or UI layer can also become the background. Keep its own LRU entry without
      // decoding the file again or showing a blank frame while an identical load runs.
      Image existing = imageCache.get(key);
      return isLoaded(existing) ? existing : loadInBackground(key);
    });
  }

  /**
   * Loads a sprite layer before returning, so a sprite is never drawn half finished.
   *
   * @param path path as written in the project; may be {@code null}
   * @return the complete picture, or {@code null} if it wasn't found or can't be read
   */
  Image loadSpriteLayer(String path) {
    if (path == null || path.isBlank()) return null;
    Image cached = imageCache.get(path);
    if (isLoaded(cached)) return cached;
    if (unusableLayers.contains(path)) return null;
    Image loaded = loadResolvedImage(path, false);
    if (isLoaded(loaded)) {
      imageCache.put(path, loaded);
      return loaded;
    }
    unusableLayers.add(path);
    return null;
  }

  /**
   * Returns whether a picture exists, was read without an error and has a size. For a picture that is still
   * loading, this is {@code false}.
   */
  static boolean isLoaded(Image image) {
    return image != null && !image.isError() && image.getWidth() > 0.0 && image.getHeight() > 0.0;
  }

  /**
   * Starts loading a picture that may appear a few frames later. A path that wasn't found is remembered for a
   * short time.
   */
  private Image loadInBackground(String path) {
    if (missing.contains(path)) return null;
    Image image = loadResolvedImage(path, true);
    if (image == null) missing.add(path);
    return image;
  }

  /**
   * Finds a picture and creates it in its original size.
   *
   * @param backgroundLoading whether to return before the picture is complete
   * @return the picture, or {@code null} if it wasn't found
   */
  private Image loadResolvedImage(String path, boolean backgroundLoading) {
    try {
      URL url = resolveImageUrl(path);
      if (url != null) {
        return new Image(url.toExternalForm(), 0, 0, false, false, backgroundLoading);
      }
    } catch (Exception e) {
      log.warn("Failed to load image: {}", path);
    }
    return null;
  }

  /**
   * Finds the file of a picture. The first match counts: the asset manager, which includes the overlays of a
   * project, then the classpath, then the path as it is, and at last the project folder. Paths that start with
   * the name of the project folder work as well.
   *
   * @return address of the file, or {@code null} if there is none
   */
  private URL resolveImageUrl(String path) throws Exception {
    if (path == null || path.isBlank()) return null;

    // Prefer configured asset manager (runtime/editor project overlay support).
    var assetUrl = new AssetCatalog().url(AssetType.IMAGE, path);
    if (assetUrl != null) return assetUrl;

    // Try to load from classpath.
    var url = getClass().getClassLoader().getResource(path);
    if (url != null) return url;

    // Fallback: filesystem (absolute or relative to project root).
    File file = new File(path);
    if (file.exists()) return file.toURI().toURL();

    if (projectRoot != null) {
      // If path starts with the project directory name, strip it.
      String normalized = path.replace('\\', '/');
      String rootName = projectRoot.getName();
      if (normalized.startsWith(rootName + "/")) {
        normalized = normalized.substring(rootName.length() + 1);
      }
      File projectFile = new File(projectRoot, normalized);
      if (projectFile.exists()) return projectFile.toURI().toURL();
    }

    return null;
  }
}
