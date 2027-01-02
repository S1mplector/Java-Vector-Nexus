package com.jvn.editor.ui.actioneditor;

import java.util.Locale;

/**
 * Where the timeline is zoomed and scrolled to, and the conversion between times and positions on its canvas.
 *
 * <p>The left part of the canvas, {@link #LABEL_WIDTH} pixels wide, shows the names of the tracks; time begins to the right
 * of it. {@link TimelinePanel} owns the only instance, changes it when the user zooms or scrolls and then draws again.
 * Setters keep the zoom within its limits and the offsets at 0 or more. {@link #limitScroll} also applies the upper limits,
 * which depend on the contents.
 */
final class TimelineScale {
    /** Width of the column with the names of the tracks, in pixels. */
    static final double LABEL_WIDTH = 140;
    static final double MIN_PIXELS_PER_MS = 0.01;
    static final double MAX_PIXELS_PER_MS = 5.0;
    /** Empty space after the end of the timeline, in pixels. */
    private static final double SPACE_AFTER_END = 120;
    private static final double[] GRID_STEPS_MS = {50, 100, 200, 500, 1000, 2000, 5000};

    private double pixelsPerMs = 0.2;
    private double scrollX;
    private double scrollY;

    double pixelsPerMs() { return pixelsPerMs; }

    /** Sets the zoom, limited to {@link #MIN_PIXELS_PER_MS} through {@link #MAX_PIXELS_PER_MS}. */
    void setPixelsPerMs(double pixelsPerMs) {
        this.pixelsPerMs = Math.max(MIN_PIXELS_PER_MS, Math.min(MAX_PIXELS_PER_MS, pixelsPerMs));
    }

    /** Returns how many pixels at the start of the timeline are scrolled out of view. */
    double scrollX() { return scrollX; }
    void setScrollX(double scrollX) { this.scrollX = Math.max(0.0, scrollX); }

    /** Returns how many pixels at the top of the rows are scrolled out of view. */
    double scrollY() { return scrollY; }
    void setScrollY(double scrollY) { this.scrollY = Math.max(0.0, scrollY); }

    /** Returns the horizontal position of a time on the canvas. It can be outside of the visible part. */
    double xOf(double timeMs) {
        return LABEL_WIDTH + timeMs * pixelsPerMs - scrollX;
    }

    /** Returns the time at a horizontal position. It is negative to the left of the timeline's start. */
    double timeAt(double x) {
        return (x - LABEL_WIDTH + scrollX) / pixelsPerMs;
    }

    /** Returns the time at the left edge of the visible part, at least 0. */
    double firstVisibleMs() {
        return Math.max(0.0, scrollX / pixelsPerMs);
    }

    /**
     * Returns the time at the right edge of the visible part.
     *
     * @param canvasWidth width of the whole canvas in pixels
     * @param durationMs end of the timeline, which isn't exceeded
     */
    double lastVisibleMs(double canvasWidth, double durationMs) {
        return Math.min(durationMs, Math.max(0.0, timeAt(canvasWidth)));
    }

    /** Changes the zoom without moving the time at a horizontal position, such as that of the mouse. */
    void zoomAround(double factor, double x) {
        double time = timeAt(x);
        setPixelsPerMs(pixelsPerMs * factor);
        setScrollX(time * pixelsPerMs - (x - LABEL_WIDTH));
    }

    /**
     * Scrolls back if there is nothing left to see.
     *
     * @param durationMs length of the timeline
     * @param contentHeight height of the header and all rows in pixels
     * @param canvasWidth width of the canvas in pixels
     * @param canvasHeight height of the canvas in pixels
     */
    void limitScroll(double durationMs, double contentHeight, double canvasWidth, double canvasHeight) {
        double contentWidth = LABEL_WIDTH + durationMs * pixelsPerMs + SPACE_AFTER_END;
        setScrollX(Math.min(Math.max(0.0, contentWidth - Math.max(1.0, canvasWidth)), scrollX));
        setScrollY(Math.min(Math.max(0.0, contentHeight - Math.max(1.0, canvasHeight)), scrollY));
    }

    /** Returns the distance of the grid lines in milliseconds, chosen so that they are about 100 pixels or more apart. */
    double gridStepMs() {
        double wanted = 100 / pixelsPerMs;
        for (double step : GRID_STEPS_MS) {
            if (step >= wanted) return step;
        }
        return GRID_STEPS_MS[GRID_STEPS_MS.length - 1];
    }

    /** Returns the zoom as text, as the time that one pixel stands for. */
    String label() {
        double msPerPixel = 1.0 / pixelsPerMs;
        return msPerPixel >= 1000
            ? String.format(Locale.ROOT, "%.1fs/px", msPerPixel / 1000.0)
            : String.format(Locale.ROOT, "%.0fms/px", msPerPixel);
    }
}
