package com.jvn.core.tween;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleUnaryOperator;

import com.jvn.core.animation.Easing;

/**
 * Time-based scalar interpolation with optional delay, looping, yoyo (ping-pong),
 * and per-update / completion callbacks.
 *
 * <p>Legacy constructor form still works:</p>
 * <pre>{@code
 * Tween t = new Tween(0, 100, 500, Easing.Type.EASE_OUT_QUAD);
 * }</pre>
 *
 * <p>Preferred builder form:</p>
 * <pre>{@code
 * Tween t = Tween.from(0).to(100)
 *     .duration(500)
 *     .delay(100)
 *     .easing(Easing.Type.EASE_OUT_CUBIC)
 *     .loops(3)
 *     .yoyo()
 *     .onUpdate(v -> entity.x = v)
 *     .onComplete(() -> System.out.println("done"))
 *     .build();
 * engine.tweens().add(t.asTask());
 * }</pre>
 */
public class Tween {
  private final double start;
  private final double end;
  private final long durationMs;
  private final long delayMs;
  private final DoubleUnaryOperator easing;
  /** Total loops to play. Use {@link #LOOP_INFINITE} for unbounded. 1 = play once. */
  private final int loops;
  private final boolean yoyo;
  private final DoubleConsumer onUpdate;
  private final Runnable onComplete;

  /** Time left of the wait before the first loop, in milliseconds. */
  private long delayRemainingMs;
  /** Time since the current loop started, in milliseconds. */
  private long loopElapsedMs;
  private long loopsCompleted;
  /** Current yoyo direction, tracked separately so loop-count saturation cannot corrupt parity. */
  private boolean reversePhase;
  private boolean finished;
  private double currentValue;

  /** Number of loops for a tween that never ends. */
  public static final int LOOP_INFINITE = -1;

  // --- Legacy constructors (preserved for backward compatibility) -------------

  /**
   * Creates a tween that plays once.
   *
   * @param durationMs length in milliseconds, at least 1
   * @param easing maps the progress from 0 through 1 to the eased progress, or {@code null} for a steady change
   */
  public Tween(double start, double end, long durationMs, DoubleUnaryOperator easing) {
    this(start, end, durationMs, 0L, easing, 1, false, null, null);
  }

  /**
   * Creates a tween that plays once with a built-in curve.
   *
   * @param durationMs length in milliseconds, at least 1
   */
  public Tween(double start, double end, long durationMs, Easing.Type easingType) {
    this(start, end, durationMs, 0L, toOperator(easingType), 1, false, null, null);
  }

  /**
   * Creates a tween from all settings and corrects those out of range: the length is at least 1 ms, the delay
   * at least 0, and the number of loops at least 1 unless it is {@link #LOOP_INFINITE}.
   *
   * @param easing eased progress for a progress from 0 through 1; {@code null} means a steady change
   * @param yoyo whether every second loop runs backwards
   * @param onUpdate receives each new value; may be {@code null}
   * @param onComplete runs once at the end; may be {@code null}
   */
  private Tween(
      double start,
      double end,
      long durationMs,
      long delayMs,
      DoubleUnaryOperator easing,
      int loops,
      boolean yoyo,
      DoubleConsumer onUpdate,
      Runnable onComplete) {
    this.start = start;
    this.end = end;
    this.durationMs = Math.max(1, durationMs);
    this.delayMs = Math.max(0, delayMs);
    this.easing = easing != null ? easing : (t -> t);
    this.loops = loops == LOOP_INFINITE ? LOOP_INFINITE : Math.max(1, loops);
    this.yoyo = yoyo;
    this.onUpdate = onUpdate;
    this.onComplete = onComplete;
    this.delayRemainingMs = this.delayMs;
    this.loopElapsedMs = 0;
    this.loopsCompleted = 0;
    this.reversePhase = false;
    this.finished = false;
    this.currentValue = start;
  }

  /**
   * Moves the tween on and returns its new value. The delay is used up first, and the rest of the time counts
   * for the loops. Any number of loops can pass in one call.
   *
   * <p>The callback for the value runs in each call that gets past the delay. In the last one, the callback for
   * the end runs after it. Both run in the calling thread, and an exception from them is passed on.
   *
   * @param deltaMs time passed in milliseconds; 0 and less change nothing
   * @return the current value; after the end always the final one, which is the start value for a yoyo tween
   *     with an even number of loops
   */
  public double update(long deltaMs) {
    if (finished) return currentValue;
    if (deltaMs <= 0) return currentValue;

    long remaining = deltaMs;

    // Phase 1: burn down delay before the first loop starts.
    if (delayRemainingMs > 0) {
      long consumed = Math.min(remaining, delayRemainingMs);
      delayRemainingMs -= consumed;
      remaining -= consumed;
      if (remaining <= 0) return currentValue;
    }

    // Phase 2: advance in O(1), even after a debugger pause or a very large
    // clock jump. The previous per-loop while-loop could monopolise a frame
    // for effectively unbounded time when an infinite tween caught up.
    long completedNow = remaining / durationMs;
    long remainder = remaining % durationMs;
    long untilBoundary = durationMs - loopElapsedMs;
    if (remainder >= untilBoundary) {
      completedNow = saturatingAdd(completedNow, 1);
      loopElapsedMs = remainder - untilBoundary;
    } else {
      loopElapsedMs += remainder;
    }

    if (loops != LOOP_INFINITE) {
      long loopsRemaining = loops - loopsCompleted;
      if (completedNow >= loopsRemaining) {
        loopsCompleted = loops;
        reversePhase = yoyo && (loops & 1) == 1;
        loopElapsedMs = 0;
        currentValue = terminalValue();
        // Publish terminal state before invoking user code. A throwing callback
        // must not leave a logically completed tween alive forever.
        finished = true;
        if (onUpdate != null) onUpdate.accept(currentValue);
        if (onComplete != null) onComplete.run();
        return currentValue;
      }
    }

    if ((completedNow & 1L) != 0L) reversePhase = !reversePhase;
    loopsCompleted = saturatingAdd(loopsCompleted, completedNow);
    double t = loopElapsedMs / (double) durationMs;
    currentValue = valueAt(t);
    if (onUpdate != null) onUpdate.accept(currentValue);
    return currentValue;
  }

  /** Adds two numbers that aren't negative, giving {@link Long#MAX_VALUE} instead of overflowing. */
  private static long saturatingAdd(long a, long b) {
    if (b > Long.MAX_VALUE - a) return Long.MAX_VALUE;
    return a + b;
  }

  /** Returns the number of finished loops as an {@code int}, limited to its largest value. */
  private int completedLoopCount() {
    return loopsCompleted >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) loopsCompleted;
  }

  /** Returns whether the last loop runs from the start value to the end value. */
  private boolean terminalLoopIsForward() {
    if (!yoyo) return true;
    if (loops != LOOP_INFINITE) return (loops & 1) == 1;
    return !reversePhase;
  }

  /**
   * Returns the value after the last loop. It is exactly the start or end value, whatever the easing gives
   * there.
   */
  private double terminalValue() {
    return terminalLoopIsForward() ? end : start;
  }

  /**
   * Returns the value within the current loop. In a loop that runs backwards, the easing is reversed as well.
   *
   * @param tNormalized progress of the loop, 0 through 1
   */
  private double valueAt(double tNormalized) {
    double phase = tNormalized;
    if (yoyo && reversePhase) {
      phase = 1.0 - tNormalized;
    }
    double k = easing.applyAsDouble(phase);
    return start + (end - start) * k;
  }

  /** Returns whether all loops have been played. */
  public boolean isFinished() { return finished; }
  /** Returns the value after the last update, or the start value before the first one. */
  public double currentValue() { return currentValue; }
  /** Returns how many loops have been played. */
  public int loopsCompleted() { return completedLoopCount(); }

  /** Starts again from the beginning, including the delay. No callbacks are run. */
  public void reset() {
    delayRemainingMs = delayMs;
    loopElapsedMs = 0;
    loopsCompleted = 0;
    reversePhase = false;
    finished = false;
    currentValue = start;
  }

  /**
   * Wrap this tween as a {@link TweenRunner.TweenTask} so it can be driven by
   * a shared {@link TweenRunner}. The task advances this tween each frame and
   * reports finished when the tween finishes.
   */
  public TweenRunner.TweenTask asTask() {
    return new TweenRunner.TweenTask() {
      @Override public void update(long deltaMs) { Tween.this.update(deltaMs); }
      @Override public boolean isFinished() { return Tween.this.isFinished(); }
    };
  }

  // --- Builder ---------------------------------------------------------------

  /** Begin building a tween starting at {@code start}. */
  public static Builder from(double start) { return new Builder(start); }

  /** Convenience: build a tween from {@code start} to {@code end}. */
  public static Builder range(double start, double end) { return new Builder(start).to(end); }

  /** Returns a built-in curve as a function. {@code null} means a steady change. */
  private static DoubleUnaryOperator toOperator(Easing.Type type) {
    Easing.Type resolved = type != null ? type : Easing.Type.LINEAR;
    return t -> Easing.apply(resolved, t);
  }

  /** Collects the settings of a tween. By default, it plays once in 500 ms with a steady change. */
  public static final class Builder {
    private final double start;
    private double end;
    private long durationMs = 500;
    private long delayMs = 0;
    private DoubleUnaryOperator easing = t -> t;
    private int loops = 1;
    private boolean yoyo = false;
    private DoubleConsumer onUpdate;
    private Runnable onComplete;

    /**
     * Starts with the same start and end value.
     *
     * @param start the start value
     */
    private Builder(double start) {
      this.start = start;
      this.end = start;
    }

    /** Sets the end value. It is the start value by default. */
    public Builder to(double end) { this.end = end; return this; }
    /** Sets the length of a loop in milliseconds. It is 500 by default and at least 1. */
    public Builder duration(long millis) { this.durationMs = millis; return this; }
    /** Sets the wait before the first loop in milliseconds. */
    public Builder delay(long millis) { this.delayMs = millis; return this; }

    /**
     * Sets a function that maps the progress from 0 through 1 to the eased progress. {@code null} means a
     * steady change.
     */
    public Builder easing(DoubleUnaryOperator fn) { this.easing = fn != null ? fn : t -> t; return this; }
    /** Sets one of the built-in easing curves. */
    public Builder easing(Easing.Type type) { this.easing = toOperator(type); return this; }

    /**
     * Sets how many loops are played, 1 by default. {@link Tween#LOOP_INFINITE} never ends, and other values
     * below 1 count as 1.
     */
    public Builder loops(int count) { this.loops = count; return this; }
    /** Makes the tween repeat without an end. */
    public Builder loopForever() { this.loops = LOOP_INFINITE; return this; }

    /** Alternate direction every loop (ping-pong). Requires loops &gt; 1 to have effect. */
    public Builder yoyo() { this.yoyo = true; return this; }
    /** Sets whether every second loop runs backwards. */
    public Builder yoyo(boolean enabled) { this.yoyo = enabled; return this; }

    /**
     * Sets what receives the value in each {@link Tween#update(long)} that gets past the delay. It isn't called
     * while the tween waits, or after its end.
     */
    public Builder onUpdate(DoubleConsumer fn) { this.onUpdate = fn; return this; }

    /** Invoked once when the tween finishes all loops (never for {@link Tween#LOOP_INFINITE}). */
    public Builder onComplete(Runnable fn) { this.onComplete = fn; return this; }

    /** Creates the tween. */
    public Tween build() {
      return new Tween(start, end, durationMs, delayMs, easing, loops, yoyo, onUpdate, onComplete);
    }

    /** Convenience: build and enqueue on the given runner, returning the tween. */
    public Tween startOn(TweenRunner runner) {
      Tween tween = build();
      if (runner != null) runner.add(tween.asTask());
      return tween;
    }
  }
}
