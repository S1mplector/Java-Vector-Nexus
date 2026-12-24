package com.jvn.fx;

/**
 * Decides which JavaFX pulses advance the game and which also draw it.
 *
 * <p>JavaFX pulses follow the display refresh rate while the window is visible. When it is
 * minimized nothing waits for the display any more and pulses can arrive thousands of times per
 * second, so an unpaced loop uses more CPU hidden than visible.</p>
 *
 * <p>A minimized game keeps advancing in real time so music, timers and auto-advance are
 * unaffected. Its update interval must stay below the engine's maximum step
 * ({@code Engine.setMaxDeltaMs}, 75 ms by default), or game time would run slow. Only drawing is
 * reduced, not stopped, because some scene setup happens on the first draw.</p>
 */
final class RuntimeFramePacer {
  static final String MAX_FPS_PROPERTY = "jvn.runtime.maxFps";
  static final int DEFAULT_MAX_FPS = 60;
  static final int MIN_MAX_FPS = 15;
  static final long MINIMIZED_UPDATE_INTERVAL_NS = 33_000_000L;
  static final long MINIMIZED_RENDER_INTERVAL_NS = 100_000_000L;
  /** Pulses this close to their due time count as on time, so a 60 Hz display never skips one. */
  private static final long PULSE_JITTER_TOLERANCE_NS = 1_000_000L;

  private final long visibleIntervalNs;
  private long lastUpdateNs;
  private long lastRenderNs;
  private long nextDueNs;
  private long remainderNs;
  private boolean started;
  private boolean wasMinimized;

  record Frame(boolean update, boolean render, long deltaMs) {
    private static final Frame SKIP = new Frame(false, false, 0L);
  }

  /** @param maxFps drawing limit for a visible window; zero or less draws on every pulse */
  RuntimeFramePacer(int maxFps) {
    visibleIntervalNs = maxFps <= 0 ? 0L : 1_000_000_000L / Math.max(MIN_MAX_FPS, maxFps);
  }

  static RuntimeFramePacer fromSystemProperties() {
    return new RuntimeFramePacer(Integer.getInteger(MAX_FPS_PROPERTY, DEFAULT_MAX_FPS));
  }

  Frame next(long nowNs, boolean minimized) {
    if (!started) {
      started = true;
      lastUpdateNs = nowNs;
      lastRenderNs = nowNs;
      // A tiny first step would seed the engine's delta smoothing too low and lose time at startup.
      nextDueNs = nowNs + (minimized ? MINIMIZED_UPDATE_INTERVAL_NS : visibleIntervalNs);
      wasMinimized = minimized;
      return Frame.SKIP;
    }
    long intervalNs = minimized ? MINIMIZED_UPDATE_INTERVAL_NS : visibleIntervalNs;
    if (minimized != wasMinimized) {
      wasMinimized = minimized;
      // Draw a restored window at once; start the slower schedule from the last update.
      nextDueNs = minimized ? lastUpdateNs + intervalNs : nowNs;
    }
    if (nowNs + PULSE_JITTER_TOLERANCE_NS < nextDueNs) return Frame.SKIP;

    // Scheduling a late frame from its due time keeps the average rate on refresh rates that are
    // not a multiple of the limit. Early frames and long stalls restart the schedule from now.
    boolean slightlyLate = nowNs > nextDueNs && nowNs - nextDueNs < intervalNs;
    nextDueNs = (slightlyLate ? nextDueNs : nowNs) + intervalNs;

    // Carry the part below one millisecond so short frames do not lose game time.
    long elapsedNs = Math.max(0L, nowNs - lastUpdateNs) + remainderNs;
    lastUpdateNs = nowNs;
    remainderNs = elapsedNs % 1_000_000L;

    boolean render = !minimized
        || nowNs - lastRenderNs + PULSE_JITTER_TOLERANCE_NS >= MINIMIZED_RENDER_INTERVAL_NS;
    if (render) lastRenderNs = nowNs;
    return new Frame(true, render, elapsedNs / 1_000_000L);
  }
}
