package com.jvn.android;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.jvn.core.assets.AssetManager;
import com.jvn.core.assets.AssetType;

/**
 * Keeps decoded images for {@link AndroidRenderer}, so that each file is only read once.
 *
 * <p>This is part of the Android scaffold. The methods that decode and release bitmaps are declared as native
 * but have no implementation yet. The number of images isn't limited; they stay until {@link #clear()}. An
 * image that can't be loaded isn't remembered, so it is tried again the next time.
 */
public class AndroidImageCache {
  private static final Logger log = LoggerFactory.getLogger(AndroidImageCache.class);

  private final AssetManager assetManager;
  private final Map<String, Object> cache = new HashMap<>();

  /** Creates an empty cache that loads images from the given assets. */
  public AndroidImageCache(AssetManager assetManager) {
    this.assetManager = assetManager;
  }

  /**
   * Get or load a bitmap from classpath asset path.
   *
   * @param classpath the asset classpath (e.g., "game/images/hero.png")
   * @return the android.graphics.Bitmap, or null if loading failed
   */
  @SuppressWarnings("NullAway")
  public Object getOrLoad(String classpath) {
    Object cached = cache.get(classpath);
    if (cached != null) {
      return cached;
    }

    try (InputStream imageStream = assetManager.open(AssetType.IMAGE, classpath)) {
      byte[] imageData = imageStream.readAllBytes();
      Object bitmap = decodeBitmapNative(imageData);
      if (bitmap != null) {
        cache.put(classpath, bitmap);
        log.debug("Bitmap loaded: {}", classpath);
        return bitmap;
      }
    } catch (Exception e) {
      log.error("Failed to load bitmap: {}", classpath, e);
    }

    return null;
  }

  /**
   * Clear the entire image cache, recycling all bitmaps.
   */
  public void clear() {
    for (Object bitmap : cache.values()) {
      recycleBitmapNative(bitmap);
    }
    cache.clear();
  }

  // Native Android bitmap operations (via reflection)
  @SuppressWarnings("NullAway")
  private static native Object decodeBitmapNative(byte[] imageData) /*-{
    // Would use BitmapFactory.decodeByteArray()
    return null;
  }-*/;

  /** Placeholder for releasing the memory of an {@code android.graphics.Bitmap}. */
  private static native void recycleBitmapNative(Object bitmap) /*-{
    // Would call bitmap.recycle()
  }-*/;
}
