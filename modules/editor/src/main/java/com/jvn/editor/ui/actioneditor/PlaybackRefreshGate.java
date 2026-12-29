package com.jvn.editor.ui.actioneditor;

/**
 * Decides which frames of a playback also refresh slower parts of the window, such as the timeline and the
 * status bar. The preview itself is drawn on every frame, but refreshing everything that often would make it
 * stutter. Use one gate for each part and ask it on every frame.
 */
final class PlaybackRefreshGate {
    private final long intervalNanos;
    /** Time of the last refresh, or {@code Long.MIN_VALUE} if there was none. */
    private long lastRefreshNanos = Long.MIN_VALUE;

    /**
     * Creates a gate that lets the first request through.
     *
     * @param intervalNanos least time between two refreshes in nanoseconds
     * @throws IllegalArgumentException if the interval isn't positive
     */
    PlaybackRefreshGate(long intervalNanos) {
        if (intervalNanos <= 0) {
            throw new IllegalArgumentException("intervalNanos must be positive");
        }
        this.intervalNanos = intervalNanos;
    }

    /**
     * Returns whether it is time for a refresh and, if so, starts the next interval. A time before the last one
     * counts as due, so the gate can't get stuck.
     *
     * @param nowNanos current time in nanoseconds, such as that of an animation timer
     */
    boolean shouldRefresh(long nowNanos) {
        if (lastRefreshNanos == Long.MIN_VALUE
            || nowNanos < lastRefreshNanos
            || nowNanos - lastRefreshNanos >= intervalNanos) {
            lastRefreshNanos = nowNanos;
            return true;
        }
        return false;
    }

    /** Lets the next request through, for example because playback starts again. */
    void reset() {
        lastRefreshNanos = Long.MIN_VALUE;
    }
}
