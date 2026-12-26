package com.jvn.core.diagnostics;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;

/**
 * Collects lightweight performance metrics for the F3 HUD overlay.
 *
 * <p>Call {@link #tick(long)} each frame with the current nanosecond timestamp.
 * Read {@link #getFps()}, {@link #getHeapMb()}, etc. to render the overlay.</p>
 */
public final class PerformanceHud {

  private static final int FPS_WINDOW = 60;
  private static final MemoryMXBean MEMORY = ManagementFactory.getMemoryMXBean();

  private final long[] frameNanos = new long[FPS_WINDOW];
  private int frameHead = 0;
  private int frameCount = 0;

  private double fps = 0.0;
  private long heapMb = 0;
  private long imageCacheHits = 0;
  private long imageCacheMisses = 0;
  private int activeTimelines = 0;
  private int characterLayerDrawCalls = 0;
  private int otherDrawCalls = 0;
  private int stageLightingRecomposites = 0;

  /** Update metrics with the current frame timestamp (nanoseconds from {@code System.nanoTime()}). */
  public void tick(long nowNanos) {
    frameNanos[frameHead] = nowNanos;
    frameHead = (frameHead + 1) % FPS_WINDOW;
    if (frameCount < FPS_WINDOW) frameCount++;

    if (frameCount >= 2) {
      int tail = (frameHead - frameCount + FPS_WINDOW) % FPS_WINDOW;
      long elapsed = nowNanos - frameNanos[tail];
      fps = elapsed > 0 ? (frameCount - 1) * 1_000_000_000.0 / elapsed : 0.0;
    }

    heapMb = MEMORY.getHeapMemoryUsage().getUsed() / (1024 * 1024);
  }

  /** Sets how many image lookups were found in the cache and how many weren't. */
  public void setImageCacheStats(long hits, long misses) {
    this.imageCacheHits = hits;
    this.imageCacheMisses = misses;
  }

  /** Sets how many timelines are playing. */
  public void setActiveTimelines(int count) {
    this.activeTimelines = count;
  }

  /** Update draw-call counts for the frame just rendered (see {@link DrawCallStats}). */
  public void setDrawCallStats(int characterLayerDraws, int otherDraws) {
    this.characterLayerDrawCalls = characterLayerDraws;
    this.otherDrawCalls = otherDraws;
  }

  /** Update the stage-lighting recomposite count for the frame just rendered (cache misses). */
  public void setStageLightingRecomposites(int count) {
    this.stageLightingRecomposites = count;
  }

  /** Returns the average frame rate over the last frames. */
  public double getFps() { return fps; }
  /** Returns the used heap memory in mebibytes. */
  public long getHeapMb() { return heapMb; }
  /** Returns how many image lookups were found in the cache. */
  public long getImageCacheHits() { return imageCacheHits; }
  /** Returns how many image lookups weren't found in the cache. */
  public long getImageCacheMisses() { return imageCacheMisses; }
  /** Returns how many timelines are playing. */
  public int getActiveTimelines() { return activeTimelines; }
  /** Returns how many character layers the last frame drew. */
  public int getCharacterLayerDrawCalls() { return characterLayerDrawCalls; }
  /** Returns how many other draw calls the last frame had. */
  public int getOtherDrawCalls() { return otherDrawCalls; }
  /** Returns the number of all draw calls of the last frame. */
  public int getTotalDrawCalls() { return characterLayerDrawCalls + otherDrawCalls; }
  /** Returns how often the last frame calculated stage lighting again. */
  public int getStageLightingRecomposites() { return stageLightingRecomposites; }

  /** Hit rate in [0,1], or NaN if no accesses yet. */
  public double getImageCacheHitRate() {
    long total = imageCacheHits + imageCacheMisses;
    return total == 0 ? Double.NaN : (double) imageCacheHits / total;
  }
}
