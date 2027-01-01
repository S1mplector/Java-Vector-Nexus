package com.jvn.editor.ui.actioneditor;

/** Preview frame boundaries measured from the start of the timeline. */
record PreviewFrameGrid(int fps) {
    static final PreviewFrameGrid DEFAULT = new PreviewFrameGrid(15);

    PreviewFrameGrid {
        if (fps < 1 || fps > 1000) throw new IllegalArgumentException("Invalid preview frame rate");
    }

    double intervalMs() {
        return 1000.0 / fps;
    }

    /**
     * Returns the requested boundary relative to the playhead. Off the grid, +1 and -1
     * bracket the playhead. Compute from the frame index so fractional milliseconds
     * never accumulate drift. Negative times are useful for clipping onion skins.
     */
    double neighbor(double timeMs, int offset) {
        if (offset == 0) return timeMs;
        double frame = timeMs * fps / 1000.0;
        double nearest = Math.rint(frame);
        if (Math.abs(frame - nearest) <= 4 * Math.ulp(frame)) frame = nearest;
        double base = offset < 0 ? Math.ceil(frame) : Math.floor(frame);
        return (base + offset) * 1000.0 / fps;
    }

    double step(double timeMs, boolean forward, double durationMs) {
        return Math.clamp(neighbor(timeMs, forward ? 1 : -1), 0.0, durationMs);
    }
}
