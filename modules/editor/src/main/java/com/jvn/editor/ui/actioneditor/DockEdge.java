package com.jvn.editor.ui.actioneditor;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * A side of the Puppeteer window where the edge bar or the tab of a toolbar outside the window can be. The names of
 * the constants are saved in the workspace preferences, so they must not change.
 */
enum DockEdge {
    LEFT("Left"),
    RIGHT("Right"),
    TOP("Top"),
    BOTTOM("Bottom");

    private final String label;

    DockEdge(String label) {
        this.label = label;
    }

    /** Returns the name shown in menus. */
    String label() {
        return label;
    }

    /** Returns whether this side runs from top to bottom, as the left and right ones do. */
    boolean isVertical() {
        return this == LEFT || this == RIGHT;
    }

    /**
     * Returns the side with the smallest distance. If several are equally close, the order of preference is left,
     * right, top, bottom.
     */
    static DockEdge nearest(double left, double right, double top, double bottom) {
        double nearest = Math.min(Math.min(left, right), Math.min(top, bottom));
        if (nearest == left) return LEFT;
        if (nearest == right) return RIGHT;
        if (nearest == top) return TOP;
        return BOTTOM;
    }

    /** Reads the name of a constant in upper or lower case. Missing and unknown names give {@code fallback}. */
    static DockEdge parse(@Nullable String raw, DockEdge fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            // reason: stale or hand-edited workspace preference; the caller's side is used
            return fallback;
        }
    }
}
