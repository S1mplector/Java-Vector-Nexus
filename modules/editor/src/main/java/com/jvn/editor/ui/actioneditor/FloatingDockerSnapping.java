package com.jvn.editor.ui.actioneditor;

import java.util.Collection;
import org.jspecify.annotations.Nullable;

/**
 * Works out where floating toolbars stick to each other while they are dragged. It knows only rectangles, in the
 * pixels of the layer that holds the toolbars; {@link FloatingDockerSnapLinks} remembers which toolbars stick.
 */
final class FloatingDockerSnapping {
    /** The largest gap between two edges that is closed. */
    private static final double SNAP_DISTANCE = 24.0;
    /** The largest offset along a shared edge that is lined up. */
    private static final double ALIGNMENT_DISTANCE = 28.0;
    /** How far apart two toolbars may be along an edge and still snap to it. */
    private static final double RANGE_PADDING = 32.0;
    /** How far apart two edges may be and still count as touching. */
    private static final double LINK_TOLERANCE = 6.0;
    /** The part of the shorter side that has to overlap, limited to between 6 and 32 pixels. */
    private static final double OVERLAP_RATIO = 0.22;

    private FloatingDockerSnapping() {}

    /** The rectangle of one toolbar, or of all the toolbars that are dragged together. */
    record Bounds(double minX, double minY, double maxX, double maxY) {
        /** Returns the smallest rectangle that holds all of these, of which there must be at least one. */
        static Bounds around(Collection<Bounds> bounds) {
            if (bounds.isEmpty()) throw new IllegalArgumentException("No bounds to surround");
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            for (Bounds one : bounds) {
                minX = Math.min(minX, one.minX());
                minY = Math.min(minY, one.minY());
                maxX = Math.max(maxX, one.maxX());
                maxY = Math.max(maxY, one.maxY());
            }
            return new Bounds(minX, minY, maxX, maxY);
        }

        /** Returns the horizontal middle. A rectangle without a width counts as one pixel wide. */
        double centerX() {
            return minX + Math.max(1.0, maxX - minX) * 0.5;
        }

        /** Returns the vertical middle. A rectangle without a height counts as one pixel high. */
        double centerY() {
            return minY + Math.max(1.0, maxY - minY) * 0.5;
        }
    }

    /** How far to move what is dragged so that it snaps. */
    record Adjustment(double dx, double dy) {
        static final Adjustment NONE = new Adjustment(0.0, 0.0);

        /** Returns whether the move is large enough to be worth making. */
        boolean active() {
            return Math.abs(dx) > 0.01 || Math.abs(dy) > 0.01;
        }
    }

    /** An offset that lines two toolbars up along an edge. A lower score is better. */
    private record Alignment(double delta, double score) {
        /**
         * Returns whether following this offset would move anything. Offsets of 0 mean that the edges are lined
         * up already.
         */
        boolean active() {
            return Math.abs(delta) > 0.01 && Math.abs(delta) <= ALIGNMENT_DISTANCE;
        }
    }

    /** A possible move. A lower score is better. */
    private record Candidate(double dx, double dy, double score) {}

    /**
     * Returns the best move for the toolbars that are dragged, or {@link Adjustment#NONE} when nothing is near.
     * Putting edges against each other is preferred to lining up the same edges of both.
     *
     * @param group the rectangles of the toolbars that are dragged together
     * @param others the rectangles of the toolbars they can snap to
     */
    static Adjustment adjustment(Collection<Bounds> group, Collection<Bounds> others) {
        if (group.isEmpty()) return Adjustment.NONE;
        Bounds moving = Bounds.around(group);
        Candidate best = null;
        for (Bounds other : others) {
            Alignment vertical = verticalAlignment(moving, other);
            if (canSnap(moving.minY(), moving.maxY(), other.minY(), other.maxY(), vertical)) {
                best = better(best, horizontalCandidate(other.minX() - moving.maxX(), vertical, 0.0));
                best = better(best, horizontalCandidate(other.maxX() - moving.minX(), vertical, 0.0));
                best = better(best, horizontalCandidate(other.minX() - moving.minX(), vertical, 10.0));
                best = better(best, horizontalCandidate(other.maxX() - moving.maxX(), vertical, 10.0));
            }

            Alignment horizontal = horizontalAlignment(moving, other);
            if (canSnap(moving.minX(), moving.maxX(), other.minX(), other.maxX(), horizontal)) {
                best = better(best, verticalCandidate(other.minY() - moving.maxY(), horizontal, 0.0));
                best = better(best, verticalCandidate(other.maxY() - moving.minY(), horizontal, 0.0));
                best = better(best, verticalCandidate(other.minY() - moving.minY(), horizontal, 10.0));
                best = better(best, verticalCandidate(other.maxY() - moving.maxY(), horizontal, 10.0));
            }
        }
        return best == null ? Adjustment.NONE : new Adjustment(best.dx(), best.dy());
    }

    /** Returns whether two toolbars lie edge to edge, so that they should move together from now on. */
    static boolean touching(Bounds a, Bounds b) {
        boolean verticalOverlap = rangesTouch(a.minY(), a.maxY(), b.minY(), b.maxY());
        boolean horizontalOverlap = rangesTouch(a.minX(), a.maxX(), b.minX(), b.maxX());
        return (verticalOverlap
            && (Math.abs(a.maxX() - b.minX()) <= LINK_TOLERANCE
                || Math.abs(a.minX() - b.maxX()) <= LINK_TOLERANCE))
            || (horizontalOverlap
                && (Math.abs(a.maxY() - b.minY()) <= LINK_TOLERANCE
                    || Math.abs(a.minY() - b.maxY()) <= LINK_TOLERANCE));
    }

    /**
     * Returns a move that closes a horizontal gap and also lines up the toolbars vertically, or null if the gap
     * is too wide.
     *
     * @param dx horizontal distance that closes the gap
     * @param vertical how the toolbars line up along the edge
     * @param bias addition to the score that makes this kind of snap less attractive
     */
    private static @Nullable Candidate horizontalCandidate(double dx, Alignment vertical, double bias) {
        return candidate(dx, vertical.delta(), dx, vertical, bias);
    }

    /**
     * Returns a move that closes a vertical gap and also lines up the toolbars horizontally, or null if the gap
     * is too wide.
     *
     * @param dy vertical distance that closes the gap
     * @param horizontal how the toolbars line up along the edge
     * @param bias addition to the score that makes this kind of snap less attractive
     */
    private static @Nullable Candidate verticalCandidate(double dy, Alignment horizontal, double bias) {
        return candidate(horizontal.delta(), dy, dy, horizontal, bias);
    }

    /**
     * Rates a move. The gap counts fully and the alignment a little less than half, so a close edge is worth
     * more than a perfect alignment.
     *
     * @param contactDelta the part of the move that closes the gap
     * @return the move, or null if the gap is wider than {@link #SNAP_DISTANCE}
     */
    private static @Nullable Candidate candidate(
        double dx,
        double dy,
        double contactDelta,
        Alignment alignment,
        double bias
    ) {
        double contactDistance = Math.abs(contactDelta);
        if (contactDistance > SNAP_DISTANCE) return null;
        return new Candidate(dx, dy, contactDistance + alignment.score() * 0.45 + bias);
    }

    /** Returns the candidate with the lower score. A missing one always loses, and the first one wins a tie. */
    private static @Nullable Candidate better(@Nullable Candidate best, @Nullable Candidate candidate) {
        if (candidate == null) return best;
        if (best == null || candidate.score() < best.score()) return candidate;
        return best;
    }

    /**
     * Returns whether two toolbars are near enough along an edge to snap to it: they overlap, can be lined up
     * or have only a small gap between them.
     */
    private static boolean canSnap(double aMin, double aMax, double bMin, double bMax, Alignment alignment) {
        if (rangesOverlapEnough(aMin, aMax, bMin, bMax)) return true;
        if (alignment.active()) return true;
        return rangeGap(aMin, aMax, bMin, bMax) <= RANGE_PADDING;
    }

    /**
     * Returns the best vertical offset for toolbars that will be side by side. Lining up the same edges is
     * best, then the middles, then opposite edges.
     */
    private static Alignment verticalAlignment(Bounds moving, Bounds other) {
        Alignment best = defaultAlignment(moving.minY(), moving.maxY(), other.minY(), other.maxY());
        best = better(best, other.minY() - moving.minY(), 0.0);
        best = better(best, other.maxY() - moving.maxY(), 0.0);
        best = better(best, other.centerY() - moving.centerY(), 3.0);
        best = better(best, other.minY() - moving.maxY(), 8.0);
        best = better(best, other.maxY() - moving.minY(), 8.0);
        return best;
    }

    /**
     * Returns the best horizontal offset for toolbars that will be on top of each other, with the same
     * preferences as {@link #verticalAlignment}.
     */
    private static Alignment horizontalAlignment(Bounds moving, Bounds other) {
        Alignment best = defaultAlignment(moving.minX(), moving.maxX(), other.minX(), other.maxX());
        best = better(best, other.minX() - moving.minX(), 0.0);
        best = better(best, other.maxX() - moving.maxX(), 0.0);
        best = better(best, other.centerX() - moving.centerX(), 3.0);
        best = better(best, other.minX() - moving.maxX(), 8.0);
        best = better(best, other.maxX() - moving.minX(), 8.0);
        return best;
    }

    /** Toolbars that already overlap along the edge stay as they are; nothing scores better than that. */
    private static Alignment defaultAlignment(double aMin, double aMax, double bMin, double bMax) {
        if (rangesOverlapEnough(aMin, aMax, bMin, bMax)) return new Alignment(0.0, 0.0);
        double gap = rangeGap(aMin, aMax, bMin, bMax);
        if (gap <= RANGE_PADDING) {
            return new Alignment(0.0, ALIGNMENT_DISTANCE + gap * 0.5);
        }
        return new Alignment(0.0, ALIGNMENT_DISTANCE * 2.0 + gap);
    }

    /**
     * Returns an alignment with this offset if it is within reach and scores better than the best one so far.
     *
     * @param penalty addition to the score that makes this kind of alignment less attractive
     */
    private static Alignment better(Alignment best, double delta, double penalty) {
        double distance = Math.abs(delta);
        if (distance > ALIGNMENT_DISTANCE) return best;
        double score = distance + penalty;
        return score < best.score() ? new Alignment(delta, score) : best;
    }

    /** Returns the distance between two ranges, or 0 if they overlap or touch. */
    private static double rangeGap(double aMin, double aMax, double bMin, double bMax) {
        if (aMax < bMin) return bMin - aMax;
        if (bMax < aMin) return aMin - bMax;
        return 0.0;
    }

    /** Returns whether two ranges overlap by enough of the shorter one, see {@link #OVERLAP_RATIO}. */
    private static boolean rangesOverlapEnough(double aMin, double aMax, double bMin, double bMax) {
        double overlap = Math.min(aMax, bMax) - Math.max(aMin, bMin);
        if (overlap <= 0.0) return false;
        double minSpan = Math.min(Math.max(1.0, aMax - aMin), Math.max(1.0, bMax - bMin));
        double required = Math.min(32.0, Math.max(6.0, minSpan * OVERLAP_RATIO));
        return overlap >= required;
    }

    /** Returns whether two ranges overlap enough or are almost next to each other. */
    private static boolean rangesTouch(double aMin, double aMax, double bMin, double bMax) {
        if (rangesOverlapEnough(aMin, aMax, bMin, bMax)) return true;
        return rangeGap(aMin, aMax, bMin, bMax) <= LINK_TOLERANCE;
    }
}
