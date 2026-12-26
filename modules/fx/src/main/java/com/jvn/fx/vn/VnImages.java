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

/** Loads and caches the pictures a story uses, from its assets, the classpath or its project folder. */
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

  void setProjectRoot(File root) {
    projectRoot = root;
    missing.clear();
    unusableLayers.clear();
  }

  void clear() {
    imageCache.clear();
    backgroundImageCache.clear();
    missing.clear();
    unusableLayers.clear();
  }

  Image load(String path) {
    if (path == null) return null;

    return imageCache.computeIfAbsent(path, this::loadInBackground);
  }

  Image loadBackground(String path) {
    if (path == null) return null;
    return backgroundImageCache.computeIfAbsent(path, this::loadInBackground);
  }

  /** Loads a sprite layer before returning, so a sprite is never drawn half finished. */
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

  static boolean isLoaded(Image image) {
    return image != null && !image.isError() && image.getWidth() > 0.0 && image.getHeight() > 0.0;
  }

  /** Starts loading a picture that may appear a few frames later. */
  private Image loadInBackground(String path) {
    if (missing.contains(path)) return null;
    Image image = loadResolvedImage(path, true);
    if (image == null) missing.add(path);
    return image;
  }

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
