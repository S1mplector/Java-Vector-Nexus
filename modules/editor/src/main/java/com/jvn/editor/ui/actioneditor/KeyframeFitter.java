package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.DoubleUnaryOperator;

/**
 * Finds keyframes that follow a curve which is a mixture of several others, such as the movement of an entity and of
 * its group. One easing per stretch can't always describe such a curve, so a stretch that would be wrong is divided
 * into short linear ones.
 */
final class KeyframeFitter {
    /** Number of equal parts of a stretch between which the curve is checked. */
    private static final int PROBES = 16;
    /** Shorter stretches than this aren't divided. It is much less than one frame. */
    private static final double MIN_SPAN_MS = 2.0;

    private KeyframeFitter() {}

    /**
     * Returns the candidates, with more keyframes where the curve would be off by more than the tolerance. The
     * first candidate is always kept as it is.
     *
     * @param candidates keyframes in order of time, whose easings are tried first
     * @param curve the value wanted at a time in milliseconds
     * @param tolerance largest error allowed, in the unit of the value
     * @return a new list; empty if there are no candidates
     */
    static List<Keyframe> fit(List<Keyframe> candidates, DoubleUnaryOperator curve, double tolerance) {
        if (candidates.isEmpty()) return List.of();
        List<Keyframe> fitted = new ArrayList<>();
        fitted.add(candidates.get(0));
        for (int i = 1; i < candidates.size(); i++) {
            addStretch(fitted, candidates.get(i), curve, tolerance);
        }
        return fitted;
    }

    /**
     * Returns a curve's keyframes at the times of both lists, as candidates for {@link #fit}. Where both lists
     * have a keyframe, the easing is that of the first one. The values come from the curve, and times are
     * compared to a thousandth of a millisecond.
     */
    static List<Keyframe> candidates(List<Keyframe> first, List<Keyframe> second, DoubleUnaryOperator curve) {
        TreeMap<Long, Keyframe> byTime = new TreeMap<>();
        for (List<Keyframe> source : List.of(first, second)) {
            for (Keyframe keyframe : source) {
                byTime.putIfAbsent(Math.round(keyframe.getTimeMs() * 1000.0), new Keyframe(keyframe.getTimeMs(),
                    curve.applyAsDouble(keyframe.getTimeMs()), keyframe.getEasingSpec(), keyframe.getInterpolation()));
            }
        }
        return new ArrayList<>(byTime.values());
    }

    /**
     * Adds the end of a stretch that begins at the last keyframe, after dividing the stretch if it has to be.
     * The end's own easing is tried first, then a straight line; if neither fits, the stretch is halved.
     * Stretches below {@link #MIN_SPAN_MS} are always accepted, which ends the division even at a jump.
     */
    private static void addStretch(List<Keyframe> fitted, Keyframe end, DoubleUnaryOperator curve, double tolerance) {
        Keyframe start = fitted.get(fitted.size() - 1);
        if (follows(start, end, curve, tolerance)) {
            fitted.add(end);
            return;
        }
        Keyframe linear = new Keyframe(end.getTimeMs(), end.getValue());
        double span = end.getTimeMs() - start.getTimeMs();
        if (span < MIN_SPAN_MS || follows(start, linear, curve, tolerance)) {
            fitted.add(linear);
            return;
        }
        double middle = start.getTimeMs() + span / 2;
        addStretch(fitted, new Keyframe(middle, curve.applyAsDouble(middle)), curve, tolerance);
        addStretch(fitted, linear, curve, tolerance);
    }

    /**
     * Returns whether the values between two keyframes stay within the tolerance of the curve, checked at
     * {@link #PROBES} equal steps.
     */
    private static boolean follows(Keyframe start, Keyframe end, DoubleUnaryOperator curve, double tolerance) {
        EasingSpec easing = end.getEasingSpec();
        for (int i = 1; i < PROBES; i++) {
            double progress = i / (double) PROBES;
            double time = start.getTimeMs() + (end.getTimeMs() - start.getTimeMs()) * progress;
            double value = Easing.lerp(start.getValue(), end.getValue(),
                Easing.applyInterpolation(easing, end.getInterpolation(), progress));
            if (Math.abs(value - curve.applyAsDouble(time)) > tolerance) return false;
        }
        return true;
    }
}
