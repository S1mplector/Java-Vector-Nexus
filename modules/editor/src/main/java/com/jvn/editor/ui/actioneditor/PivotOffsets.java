package com.jvn.editor.ui.actioneditor;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Converts between positions in Puppeteer and in a story while a timeline changes both the position and the pivot.
 *
 * <p>In Puppeteer, a keyed position is where the pivot is, so another pivot puts the picture somewhere else. In a
 * story, a timeline moves the picture itself, and the pivot is only the point that it turns and scales around.
 */
final class PivotOffsets {
    /** Largest error of a fitted position, in pixels of the stage. */
    static final double POSITION_TOLERANCE = 0.5;

    private PivotOffsets() {}

    /** Returns the pivot property on the same axis as X or Y, or null for any other property. */
    static PropertyType pivotOf(PropertyType position) {
        if (position == PropertyType.X) return PropertyType.PIVOT_X;
        return position == PropertyType.Y ? PropertyType.PIVOT_Y : null;
    }

    /** Returns whether the track sets both the position and the pivot, so that the two need converting. */
    static boolean applies(EntityTrack track, PropertyType position) {
        PropertyType pivot = pivotOf(position);
        return pivot != null && track != null && track.hasKeyframes(position) && track.hasKeyframes(pivot);
    }

    /**
     * Returns how far the pivot is from its usual place in the picture, in pixels. Without keyframes for both the
     * position and the pivot it is 0, because the preview then keeps the picture in place by itself.
     *
     * @param usualPivot the entity's pivot before the timeline, as a fraction of its size
     * @param size the entity's width for X, or its height for Y
     */
    static double at(EntityTrack track, PropertyType position, double timeMs, double usualPivot, double size) {
        if (!applies(track, position)) return 0.0;
        double pivot = AnimationProject.clamp01(track.getValueAt(pivotOf(position), timeMs));
        return (pivot - usualPivot) * Math.max(1.0, size);
    }

    /**
     * Like {@link #at(EntityTrack, PropertyType, double, double, double)}, with the entity as the project's
     * scene has it. It is 0 for an entity that isn't in the scene.
     */
    static double at(AnimationProject project, String entity, PropertyType position, double timeMs) {
        AnimationProject.SceneEntitySnapshot snapshot = project.getSceneEntitySnapshot(entity);
        if (snapshot == null) return 0.0;
        boolean horizontal = position == PropertyType.X;
        return at(project.getTrack(entity), position, timeMs,
            horizontal ? snapshot.originX() : snapshot.originY(), horizontal ? snapshot.width() : snapshot.height());
    }

    /**
     * Returns the position keyframes for a curve that also depends on the pivot. While the pivot stays the
     * same, the position keeps its times and easings. Otherwise keyframes are added at those of the pivot and
     * wherever the error would be more than {@link #POSITION_TOLERANCE}.
     *
     * @param track track with keyframes for the pivot
     * @param position {@link PropertyType#X} or {@link PropertyType#Y}
     * @param keyframes current keyframes of the position, whose easings are tried first
     * @param curve the position wanted at a time in milliseconds
     */
    static List<Keyframe> fit(EntityTrack track, PropertyType position, List<Keyframe> keyframes, DoubleUnaryOperator curve) {
        List<Keyframe> pivots = track.getKeyframes(pivotOf(position));
        boolean pivotMoves = pivots.stream().anyMatch(pivot -> pivot.getValue() != pivots.get(0).getValue());
        return KeyframeFitter.fit(
            KeyframeFitter.candidates(keyframes, pivotMoves ? pivots : List.of(), curve), curve, POSITION_TOLERANCE);
    }
}
