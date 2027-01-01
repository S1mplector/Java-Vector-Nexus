package com.jvn.fx.vn;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Retains values used by consecutive render frames and drops values as soon as a frame no longer uses them.
 *
 * <p>This is intentionally a working-set cache rather than another fixed byte-budget cache. A renderer must
 * keep every independently transformed layer of the current frame available; if the active layers exceed a
 * smaller shared LRU budget, alternating characters evict and synchronously reload one another on every frame.
 * Values that disappear from the scene are released at the end of the first frame that does not use them.
 *
 * <p>Not thread-safe.
 *
 * @param <V> type of the values, such as an image
 */
final class FrameRetainedCache<V> {
  // Stamp the retained entry itself. Rebuilding a set of keys allocated one node per layer per frame.
  private static final class Entry<V> {
    final V value;
    long frame;

    Entry(V value, long frame) {
      this.value = value;
      this.frame = frame;
    }
  }

  private final Map<String, Entry<V>> retained = new LinkedHashMap<>();
  private long frame;
  private int used;
  private boolean frameActive;

  /** Starts a frame. Values are only retained if they are requested between this call and {@link #endFrame()}. */
  void beginFrame() {
    frame++;
    used = 0;
    frameActive = true;
  }

  /**
   * Returns a value and marks it as used by the current frame. Outside of a frame, the value is loaded each
   * time and not kept.
   *
   * @param key name of the value; {@code null} or blank gives {@code null}
   * @param loader loads the value if it isn't retained. If it returns {@code null}, nothing is kept and the
   *     next request tries again.
   * @return the value, or {@code null} if it can't be loaded
   */
  @Nullable V getOrLoad(String key, Function<String, V> loader) {
    if (key == null || key.isBlank() || loader == null) return null;
    if (!frameActive) return loader.apply(key);

    Entry<V> entry = retained.get(key);
    if (entry != null) {
      if (entry.frame != frame) {
        entry.frame = frame;
        used++;
      }
      return entry.value;
    }
    V value = loader.apply(key);
    if (value != null) {
      retained.put(key, new Entry<>(value, frame));
      used++;
    }
    return value;
  }

  /** Ends the frame and drops all values that it didn't request. Without a started frame, nothing happens. */
  void endFrame() {
    if (!frameActive) return;
    if (used != retained.size()) {
      retained.values().removeIf(entry -> entry.frame != frame);
    }
    frameActive = false;
  }

  /** Drops all values, also in the middle of a frame. */
  void clear() {
    retained.clear();
    frameActive = false;
  }

  /** Returns how many values are retained. */
  int size() {
    return retained.size();
  }
}
