package com.jvn.editor;

import java.util.Optional;

/**
 * Decides when to warn the user that the editor is running out of memory. The editor measures the memory
 * regularly and passes the numbers to {@link #sample}; this class only judges them.
 *
 * <p>High use for a moment is normal, since Java cleans up when it needs to. A warning therefore needs a state
 * that lasts, and each kind of warning is repeated only after a pause of several minutes. The object remembers
 * earlier measurements, so use one for the whole session and always from the same thread.
 */
final class EditorMemoryPressureMonitor {
  /** Bytes in a mebibyte. */
  static final long MIB = 1024L * 1024L;
  /** Memory limit below which the editor warns at its start. */
  static final long LOW_HEAP_BYTES = 768L * MIB;
  /** Share of the limit from which memory use counts as high. */
  static final double HIGH_RATIO = 0.84;
  /** Share of the limit from which memory use counts as critical. */
  static final double CRITICAL_RATIO = 0.94;

  /** How long memory use must be high before a warning, 15 seconds. */
  private static final long HIGH_SUSTAIN_NS = 15_000_000_000L;
  /** How long memory use must be critical before a warning, 3 seconds. */
  private static final long CRITICAL_SUSTAIN_NS = 3_000_000_000L;
  /** Period over which garbage collections are counted, 10 seconds. */
  private static final long GC_WINDOW_NS = 10_000_000_000L;
  /** Pause before memory use is reported as high again, 20 minutes. */
  private static final long HIGH_COOLDOWN_NS = 20L * 60L * 1_000_000_000L;
  /** Pause before memory use is reported as critical again, 5 minutes. */
  private static final long CRITICAL_COOLDOWN_NS = 5L * 60L * 1_000_000_000L;
  /** Pause before garbage collections are reported again, 15 minutes. */
  private static final long GC_COOLDOWN_NS = 15L * 60L * 1_000_000_000L;

  /**
   * Reasons for a warning: {@code LOW_MAX_HEAP} for a limit that is too small from the start,
   * {@code SUSTAINED_HIGH_HEAP} and {@code CRITICAL_HEAP} for memory that stays nearly used up, and
   * {@code GC_THRASHING} for much time spent on cleaning up.
   */
  enum Event {
    LOW_MAX_HEAP,
    SUSTAINED_HIGH_HEAP,
    CRITICAL_HEAP,
    GC_THRASHING
  }

  /**
   * The state that led to a warning.
   *
   * @param event reason for the warning
   * @param heapUsedBytes memory in use
   * @param heapMaxBytes memory limit
   * @param heapRatio share of the limit that is in use, 0 through 1
   * @param windowGcCount garbage collections in the current period
   * @param windowGcTimeMs time they took in milliseconds
   */
  record Snapshot(
      Event event,
      long heapUsedBytes,
      long heapMaxBytes,
      double heapRatio,
      long windowGcCount,
      long windowGcTimeMs
  ) {}

  private boolean lowHeapChecked;
  /** Time since which memory use has been high without a break, or -1 if it isn't. */
  private long highSinceNs = -1L;
  /** Time since which memory use has been critical without a break, or -1 if it isn't. */
  private long criticalSinceNs = -1L;
  private long gcWindowStartNs = -1L;
  private long gcWindowCount;
  private long gcWindowTimeMs;
  private long lastHighAlertNs = Long.MIN_VALUE;
  private long lastCriticalAlertNs = Long.MIN_VALUE;
  private long lastGcAlertNs = Long.MIN_VALUE;

  /**
   * Takes a measurement and returns a warning if one is due. At most one is returned, the most urgent first. A
   * warning about critical memory or garbage collection also delays the next one about high memory, since it
   * would say the same.
   *
   * <p>Garbage collections are only reported if there were at least 4 in 10 seconds that took at least 2
   * seconds together, with more than 78 percent of the memory still in use.
   *
   * @param nowNs time of the measurement in nanoseconds, from {@link System#nanoTime}
   * @param heapUsedBytes memory in use
   * @param heapMaxBytes memory limit
   * @param gcCountDelta garbage collections since the last measurement; negative values count as 0
   * @param gcTimeDeltaMs time they took in milliseconds; negative values count as 0
   */
  Optional<Snapshot> sample(
      long nowNs,
      long heapUsedBytes,
      long heapMaxBytes,
      long gcCountDelta,
      long gcTimeDeltaMs
  ) {
    long safeMax = Math.max(1L, heapMaxBytes);
    long safeUsed = Math.max(0L, heapUsedBytes);
    double ratio = Math.max(0.0, Math.min(1.0, (double) safeUsed / safeMax));

    if (!lowHeapChecked) {
      lowHeapChecked = true;
      if (safeMax < LOW_HEAP_BYTES) {
        return Optional.of(snapshot(Event.LOW_MAX_HEAP, safeUsed, safeMax, ratio));
      }
    }

    if (ratio >= CRITICAL_RATIO) {
      if (criticalSinceNs < 0L) criticalSinceNs = nowNs;
    } else {
      criticalSinceNs = -1L;
    }
    if (ratio >= HIGH_RATIO) {
      if (highSinceNs < 0L) highSinceNs = nowNs;
    } else {
      highSinceNs = -1L;
    }

    accumulateGcWindow(nowNs, gcCountDelta, gcTimeDeltaMs);

    if (criticalSinceNs >= 0L
        && nowNs - criticalSinceNs >= CRITICAL_SUSTAIN_NS
        && cooldownElapsed(nowNs, lastCriticalAlertNs, CRITICAL_COOLDOWN_NS)) {
      lastCriticalAlertNs = nowNs;
      lastHighAlertNs = nowNs;
      return Optional.of(snapshot(Event.CRITICAL_HEAP, safeUsed, safeMax, ratio));
    }

    if (gcWindowStartNs >= 0L && nowNs - gcWindowStartNs >= GC_WINDOW_NS) {
      long windowCount = gcWindowCount;
      long windowTime = gcWindowTimeMs;
      resetGcWindow(nowNs);
      if (ratio >= 0.78
          && windowCount >= 4L
          && windowTime >= 2_000L
          && cooldownElapsed(nowNs, lastGcAlertNs, GC_COOLDOWN_NS)) {
        lastGcAlertNs = nowNs;
        lastHighAlertNs = nowNs;
        return Optional.of(new Snapshot(
            Event.GC_THRASHING, safeUsed, safeMax, ratio, windowCount, windowTime));
      }
    }

    if (highSinceNs >= 0L
        && nowNs - highSinceNs >= HIGH_SUSTAIN_NS
        && cooldownElapsed(nowNs, lastHighAlertNs, HIGH_COOLDOWN_NS)) {
      lastHighAlertNs = nowNs;
      return Optional.of(snapshot(Event.SUSTAINED_HIGH_HEAP, safeUsed, safeMax, ratio));
    }
    return Optional.empty();
  }

  /** Adds garbage collections to the current period and starts the first one if necessary. */
  private void accumulateGcWindow(long nowNs, long countDelta, long timeDeltaMs) {
    if (gcWindowStartNs < 0L) gcWindowStartNs = nowNs;
    gcWindowCount = saturatedAdd(gcWindowCount, Math.max(0L, countDelta));
    gcWindowTimeMs = saturatedAdd(gcWindowTimeMs, Math.max(0L, timeDeltaMs));
  }

  /** Starts a new period for counting garbage collections. */
  private void resetGcWindow(long nowNs) {
    gcWindowStartNs = nowNs;
    gcWindowCount = 0L;
    gcWindowTimeMs = 0L;
  }

  /** Returns the current state as the reason for a warning. */
  private Snapshot snapshot(Event event, long used, long max, double ratio) {
    return new Snapshot(event, used, max, ratio, gcWindowCount, gcWindowTimeMs);
  }

  /** Returns whether enough time has passed since the last warning, or there was none. */
  private static boolean cooldownElapsed(long nowNs, long lastNs, long cooldownNs) {
    return lastNs == Long.MIN_VALUE || nowNs - lastNs >= cooldownNs;
  }

  /**
   * Adds two numbers, of which the second isn't negative, and returns the largest possible number instead of
   * overflowing.
   */
  private static long saturatedAdd(long left, long right) {
    if (right > Long.MAX_VALUE - left) return Long.MAX_VALUE;
    return left + right;
  }
}
