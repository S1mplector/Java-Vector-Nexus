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

/**
 * Finds the layer pictures of a character expression and flattens them into one sprite.
 *
 * <p>Finished sprites and single layers are kept separately. If they shared one cache, the large layers of one
 * character would push out the sprites of another, which would then have to be put together again on every
 * frame.
 *
 * <p>Between {@link #beginFrame()} and {@link #endFrame()}, layers from {@link #loadLayer} stay in memory for
 * as long as consecutive frames use them. Must be used on the JavaFX thread, because flattening takes a
 * snapshot of a canvas.
 */
final class VnSpriteImages {
  private static final int MAX_CACHED_LAYER_PATH_SPECS = 256;
  /** Memory that finished sprites may use, in bytes. */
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

  /** Creates a cache of sprites whose layers are loaded through {@code images}. */
  VnSpriteImages(VnImages images) {
    this.images = images;
  }

  /** Starts recording which layers the frame uses. */
  void beginFrame() {
    timelineLayerWorkingSet.beginFrame();
  }

  /** Releases the layers that the frame didn't use. */
  void endFrame() {
    timelineLayerWorkingSet.endFrame();
  }

  /** Drops all sprites, layers and split paths, so that changed files are read again. */
  void clear() {
    compositeSpriteCache.clear();
    timelineLayerWorkingSet.clear();
    layerPathCache.clear();
  }

  /**
   * Splits the picture of an expression into the paths of its layers, like {@link #parseLayerPaths}, and
   * remembers the result for the next frames.
   */
  List<String> layerPathsFor(String imagePathSpec) {
    if (imagePathSpec == null) return List.of();
    List<String> cached = layerPathCache.get(imagePathSpec);
    if (cached != null) return cached;
    if (layerPathCache.size() >= MAX_CACHED_LAYER_PATH_SPECS) layerPathCache.clear();
    List<String> parsed = parseLayerPaths(imagePathSpec);
    layerPathCache.put(imagePathSpec, parsed);
    return parsed;
  }

  /**
   * Splits the picture of an expression, whose layers are separated by {@code |}, into paths. Spaces around a
   * path and empty parts are ignored.
   *
   * @param imagePathSpec one path or several separated by {@code |}; may be {@code null}
   * @return the paths from the lowest to the highest layer; empty if there is no path. The list can't be
   *     changed.
   */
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

  /**
   * Returns the finished sprite of an expression, putting it together if it isn't in the cache.
   *
   * <p>All layers start at the top left corner and keep their own size; the sprite is as large as the largest
   * one. Layers that can't be loaded are left out, so that the rest of the character stays visible. A single
   * layer is returned directly.
   *
   * @param imagePathSpec one path or several separated by {@code |}
   * @return the sprite, or {@code null} if none of its layers could be loaded
   */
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

  /**
   * Returns the picture of a single layer, for drawing it independently of the others. It is loaded before this
   * returns.
   *
   * @return the picture, or {@code null} if it can't be loaded
   */
  Image loadLayer(String path) {
    return timelineLayerWorkingSet.getOrLoad(path, images::loadSpriteLayer);
  }

  /** Returns the first of the pictures that can be loaded, or {@code null} if there is none. */
  private Image firstAvailableImage(List<String> layerPaths) {
    if (layerPaths == null) return null;
    for (String path : layerPaths) {
      Image img = images.loadSpriteLayer(path);
      if (isLoaded(img)) return img;
    }
    return null;
  }
}
