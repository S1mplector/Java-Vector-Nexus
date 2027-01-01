package com.jvn.editor;

import java.util.Arrays;

/**
 * Statistics about the last frames of the editor's window, for its performance display. It keeps a fixed number
 * of frame times and overwrites the oldest one. It isn't safe for use by several threads; the editor uses it on
 * the JavaFX thread.
 */
final class EditorFrameStats {
  /** Frame times in nanoseconds, used as a ring: {@link #next} is the place of the next one. */
  private final long[] frameNanos;
  private final long[] sorted;
  private int next;
  private int size;

  /**
   * Creates empty statistics.
   *
   * @param capacity how many frames to keep
   * @throws IllegalArgumentException if the capacity isn't positive
   */
  EditorFrameStats(int capacity) {
    if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
    frameNanos = new long[capacity];
    sorted = new long[capacity];
  }

  /**
   * Adds the time between two frames. Values of 0 or less are ignored.
   *
   * @param elapsedNanos time in nanoseconds
   */
  void record(long elapsedNanos) {
    if (elapsedNanos <= 0) return;
    frameNanos[next] = elapsedNanos;
    next = (next + 1) % frameNanos.length;
    if (size < frameNanos.length) size++;
  }

  /**
   * Works out the statistics of the frames that are kept. Everything is 0 if there are none.
   *
   * @param targetFps frame rate that the display should reach, which decides what counts as a stall. Without a
   *     positive number, 60 is used.
   */
  Snapshot snapshot(double targetFps) {
    if (size == 0) return new Snapshot(0.0, 0.0, 0.0, 0, 0);
    double total = 0;
    long max = 0L;
    for (int i = 0; i < size; i++) {
      long value = frameNanos[i];
      sorted[i] = value;
      total += value;
      max = Math.max(max, value);
    }
    Arrays.sort(sorted, 0, size);
    int p95Index = Math.max(0, (int) Math.ceil(size * 0.95) - 1);
    long p95 = sorted[p95Index];
    double resolvedTargetFps = Double.isFinite(targetFps) && targetFps > 0.0 ? targetFps : 60.0;
    long stallThreshold = Math.max(25_000_000L, Math.round(1_500_000_000.0 / resolvedTargetFps));
    int stalls = 0;
    for (int i = 0; i < size; i++) {
      if (sorted[i] > stallThreshold) stalls++;
    }
    double averageNanos = total / (double) size;
    return new Snapshot(
        averageNanos > 0.0 ? 1_000_000_000.0 / averageNanos : 0.0,
        p95 / 1_000_000.0,
        max / 1_000_000.0,
        stalls,
        size);
  }

  /**
   * Statistics of a number of frames.
   *
   * @param averageFps average frames per second
   * @param p95Millis time in milliseconds that 95 percent of the frames didn't exceed
   * @param maxMillis longest frame in milliseconds
   * @param stalls frames that took more than one and a half times the wanted time, and at least 25 milliseconds
   * @param samples number of frames
   */
  record Snapshot(double averageFps, double p95Millis, double maxMillis, int stalls, int samples) {}
}
