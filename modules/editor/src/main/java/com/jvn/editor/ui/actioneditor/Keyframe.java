package com.jvn.editor.ui.actioneditor;

import java.util.Locale;
import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;

/**
 * A property's value at one time. The easing and interpolation describe how the value changes on the way
 * <em>to</em> this keyframe from the one before it. Keyframes are ordered by time.
 */
public class Keyframe implements Comparable<Keyframe> {
    private double timeMs;
    private double value;
    private EasingSpec easingSpec;
    private Easing.Interpolation interpolation = Easing.Interpolation.TWEEN;

    /** Creates a keyframe with linear easing. */
    public Keyframe(double timeMs, double value) {
        this(timeMs, value, Easing.Type.LINEAR);
    }

    /** Creates a keyframe with an easing and its default parameters. */
    public Keyframe(double timeMs, double value, Easing.Type easing) {
        this(timeMs, value, easing, Easing.Interpolation.TWEEN);
    }

    /** Creates a keyframe with an easing, its default parameters and an interpolation. */
    public Keyframe(double timeMs, double value, Easing.Type easing, Easing.Interpolation interpolation) {
        this(timeMs, value, EasingSpec.of(easing), interpolation);
    }

    /**
     * Creates a keyframe. Negative times become 0, and a time or value that isn't finite becomes 0. A {@code
     * null} easing is linear, and a {@code null} interpolation is {@code TWEEN}.
     */
    public Keyframe(double timeMs, double value, EasingSpec easingSpec, Easing.Interpolation interpolation) {
        this.timeMs = sanitizeNonNegativeFinite(timeMs, 0.0);
        this.value = sanitizeFinite(value, 0.0);
        this.easingSpec = easingSpec != null ? easingSpec : EasingSpec.of(Easing.Type.LINEAR);
        this.interpolation = interpolation != null ? interpolation : Easing.Interpolation.TWEEN;
    }

    /** Returns the time in milliseconds. */
    public double getTimeMs() { return timeMs; }
    /**
     * Sets the time in milliseconds. Negative times and values that aren't finite become 0. Sort the track
     * afterwards.
     *
     * @see EntityTrack#sortKeyframes
     */
    public void setTimeMs(double timeMs) { this.timeMs = sanitizeNonNegativeFinite(timeMs, 0.0); }

    /** Returns the property's value. */
    public double getValue() { return value; }
    /** Sets the property's value. Values that aren't finite are ignored. */
    public void setValue(double value) { this.value = sanitizeFinite(value, this.value); }

    /** Returns the type of the easing without its parameters. */
    public Easing.Type getEasing() { return easingSpec.getType(); }
    /** Returns the easing with its parameters. */
    public EasingSpec getEasingSpec() { return easingSpec; }
    /**
     * Sets the easing to a type with its default parameters. If it already has this type, its parameters are
     * kept.
     */
    public void setEasing(Easing.Type easing) { 
        Easing.Type resolved = easing != null ? easing : Easing.Type.LINEAR;
        if (easingSpec != null && easingSpec.getType() == resolved) return;
        this.easingSpec = EasingSpec.of(resolved);
    }
    /** Sets the easing with its parameters; {@code null} for linear. */
    public void setEasingSpec(EasingSpec easingSpec) {
        this.easingSpec = easingSpec != null ? easingSpec : EasingSpec.of(Easing.Type.LINEAR);
    }

    /** Returns how the value changes on the way to this keyframe. */
    public Easing.Interpolation getInterpolation() { return interpolation; }
    /** Sets how the value changes on the way to this keyframe; {@code null} for {@code TWEEN}. */
    public void setInterpolation(Easing.Interpolation interpolation) {
        this.interpolation = interpolation != null ? interpolation : Easing.Interpolation.TWEEN;
    }

    /**
     * Returns the x position of the first control point.
     *
     * @see #getBezierParams()
     */
    public double getCx1() { return getBezierParams()[0]; }
    /**
     * Returns the y position of the first control point.
     *
     * @see #getBezierParams()
     */
    public double getCy1() { return getBezierParams()[1]; }
    /**
     * Returns the x position of the second control point.
     *
     * @see #getBezierParams()
     */
    public double getCx2() { return getBezierParams()[2]; }
    /**
     * Returns the y position of the second control point.
     *
     * @see #getBezierParams()
     */
    public double getCy2() { return getBezierParams()[3]; }
    /** Replaces the easing with a cubic Bézier curve that has these control points. */
    public void setBezierParams(double cx1, double cy1, double cx2, double cy2) {
        this.easingSpec = EasingSpec.cubicBezier(cx1, cy1, cx2, cy2);
    }
    /** Returns whether the easing has parameters. */
    public boolean hasEasingParams() { return easingSpec.hasParameters(); }
    /** Returns a copy of the easing's parameters, or {@code null} if it has none. */
    public double[] getEasingParams() { return easingSpec.getParameters(); }
    /**
     * Returns the two control points of a cubic Bézier easing as x1, y1, x2 and y2. Other easings give a
     * default curve, not one that matches them.
     */
    public double[] getBezierParams() {
        double[] params = Easing.coerceParameters(Easing.Type.CUSTOM,
            getEasing() == Easing.Type.CUSTOM ? easingSpec.getParameters() : null);
        return new double[]{ params[0], params[1], params[2], params[3] };
    }

    /** Returns an independent copy. */
    public Keyframe copy() {
        return new Keyframe(timeMs, value, easingSpec, interpolation);
    }

    /** Returns the number, or the fallback if it isn't finite. */
    private static double sanitizeFinite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    /** Returns a number with negative values raised to 0, or the fallback if it isn't finite. */
    static double sanitizeNonNegativeFinite(double value, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(0.0, value);
    }

    @Override
    public int compareTo(Keyframe other) {
        return Double.compare(this.timeMs, other.timeMs);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "Keyframe[t=%.0fms, v=%.2f, %s, %s]",
            timeMs, value, interpolation, easingSpec);
    }
}
