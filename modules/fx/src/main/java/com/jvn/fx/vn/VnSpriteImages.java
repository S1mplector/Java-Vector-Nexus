package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnImages.isLoaded;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.fx.FxImageMemory;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** Finds the layer pictures of a character expression and flattens them into one sprite. */
final class VnSpriteImages {
  private static final int MAX_CACHED_LAYER_PATH_SPECS = 256;
  static final long COMPOSITE_SPRITE_CACHE_BUDGET_BYTES = 96L * VnImages.MIB;

  private final VnImages images;
  // Layer sources are transient working data while a composite is assembled. Keeping completed
  // sprites in the same cache lets full-canvas layers evict the composite that they just built,
  // forcing expensive Canvas snapshots again on every frame in projects with several characters.
  final BoundedImageCache<Image> compositeSpriteCache = new BoundedImageCache<>(
      64, COMPOSITE_SPRITE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  // Independently transformed layers are a live render working set, not ordinary reusable source
  // data. Keep exactly the layers used by consecutive frames resident so two large layered
  // characters cannot evict and synchronously reload one another through imageCache every frame.
  private final FrameRetainedCache<Image> timelineLayerWorkingSet = new FrameRetainedCache<>();
  // Expression path specifications are immutable for a rendered scenario. Caching their
  // layer lists avoids splitting and allocating once per character on every frame.
  private final Map<String, List<String>> layerPathCache = new HashMap<>();

  VnSpriteImages(VnImages images) {
    this.images = images;
  }

  void beginFrame() {
    timelineLayerWorkingSet.beginFrame();
  }

  void endFrame() {
    timelineLayerWorkingSet.endFrame();
  }

  void clear() {
    compositeSpriteCache.clear();
    timelineLayerWorkingSet.clear();
    layerPathCache.clear();
  }

  List<String> layerPathsFor(String imagePathSpec) {
    if (imagePathSpec == null) return List.of();
    List<String> cached = layerPathCache.get(imagePathSpec);
    if (cached != null) return cached;
    if (layerPathCache.size() >= MAX_CACHED_LAYER_PATH_SPECS) layerPathCache.clear();
    List<String> parsed = parseLayerPaths(imagePathSpec);
    layerPathCache.put(imagePathSpec, parsed);
    return parsed;
  }

  static List<String> parseLayerPaths(String imagePathSpec) {
    if (imagePathSpec == null || imagePathSpec.isBlank()) return List.of();
    if (imagePathSpec.indexOf('|') < 0) return List.of(imagePathSpec.trim());

    List<String> layers = new ArrayList<>();
    int start = 0;
    for (int separator; (separator = imagePathSpec.indexOf('|', start)) >= 0; start = separator + 1) {
      String path = imagePathSpec.substring(start, separator).trim();
      if (!path.isEmpty()) layers.add(path);
    }
    String path = imagePathSpec.substring(start).trim();
    if (!path.isEmpty()) layers.add(path);
    return layers.isEmpty() ? List.of(imagePathSpec.trim()) : List.copyOf(layers);
  }

  Image loadComposite(String imagePathSpec) {
    List<String> layerPaths = layerPathsFor(imagePathSpec);
    if (imagePathSpec == null || imagePathSpec.isBlank()) return firstAvailableImage(layerPaths);
    if (layerPaths == null || layerPaths.size() <= 1) return firstAvailableImage(layerPaths);
    String cacheKey = "__composite_sprite__:" + imagePathSpec;
    Image cached = compositeSpriteCache.get(cacheKey);
    if (isLoaded(cached) && cached.getWidth() > 1.0 && cached.getHeight() > 1.0) return cached;
    List<Image> layers = new ArrayList<>();
    int width = 1;
    int height = 1;
    for (String path : layerPaths) {
      Image layer = images.loadSpriteLayer(path);
      if (!isLoaded(layer)) continue;
      layers.add(layer);
      width = Math.max(width, (int) Math.round(layer.getWidth()));
      height = Math.max(height, (int) Math.round(layer.getHeight()));
    }
    if (layers.isEmpty()) return null;
    Canvas canvas = new Canvas(width, height);
    GraphicsContext spriteGc = canvas.getGraphicsContext2D();
    // Copy layers at native size. Filtering on a HiDPI canvas here would soften the
    // composite twice, while expression fades draw the original layers directly.
    spriteGc.setImageSmoothing(false);
    for (Image layer : layers) {
      spriteGc.drawImage(layer, 0, 0);
    }
    SnapshotParameters snapshotParameters = new SnapshotParameters();
    snapshotParameters.setFill(Color.TRANSPARENT);
    WritableImage out = new WritableImage(width, height);
    canvas.snapshot(snapshotParameters, out);
    compositeSpriteCache.put(cacheKey, out);
    return out;
  }

  Image loadLayer(String path) {
    return timelineLayerWorkingSet.getOrLoad(path, images::loadSpriteLayer);
  }

  private Image firstAvailableImage(List<String> layerPaths) {
    if (layerPaths == null) return null;
    for (String path : layerPaths) {
      Image img = images.loadSpriteLayer(path);
      if (isLoaded(img)) return img;
    }
    return null;
  }
}
