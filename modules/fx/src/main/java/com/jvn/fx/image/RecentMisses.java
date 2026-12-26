package com.jvn.fx.image;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Remembers for a short time which images could not be loaded, so that a renderer does not search the disk and the
 * classpath for them again on every frame.
 *
 * <p>An image is looked for again after {@link #RETRY_NANOS}. A file that an author adds while the game or a preview
 * is running therefore appears shortly afterwards, even if nobody clears the renderer's caches. For use on one
 * thread only.
 */
public final class RecentMisses {
  /** How long a failed search counts, in nanoseconds. */
  static final long RETRY_NANOS = 500_000_000L;
  private static final int MAX_ENTRIES = 256;

  private final LongSupplier nanoClock;
  private final Map<String, Long> missedAt = new LinkedHashMap<>() {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
      return size() > MAX_ENTRIES;
    }
  };

  /** Creates an empty record that uses the system's clock. */
  public RecentMisses() {
    this(System::nanoTime);
  }

  RecentMisses(LongSupplier nanoClock) {
    this.nanoClock = nanoClock;
  }

  /** Returns whether a search for this path failed so recently that it should not be repeated yet. */
  public boolean contains(String path) {
    Long time = missedAt.get(path);
    if (time == null) return false;
    if (nanoClock.getAsLong() - time < RETRY_NANOS) return true;
    missedAt.remove(path);
    return false;
  }

  /** Records that a path could not be loaded just now. */
  public void add(String path) {
    missedAt.remove(path);
    missedAt.put(path, nanoClock.getAsLong());
  }

  /** Forgets all failed searches, so that the next request for each path looks for it again. */
  public void clear() {
    missedAt.clear();
  }
}
