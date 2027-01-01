package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;

/**
 * Turns the easing of a movement into the one that plays the same movement backwards. Used for whole clips by
 * {@link AnimationClip#reversed} and for selected keyframes by {@link KeyframeRetiming#reverse}.
 *
 * <p>An easing belongs to the keyframe at the end of a segment. When the order of keyframes is reversed, the caller must
 * therefore also hand each easing to the keyframe at the other end of its segment.
 */
final class ReversedCurves {
    private ReversedCurves() {}

    /**
     * Returns the easing reflected about the middle of the segment, so that an ease-in becomes an ease-out.
     *
     * @return the reflected easing. Springs and easings from plugins have no general reverse and are returned as they are,
     *     like those that are symmetrical.
     */
    static EasingSpec easing(EasingSpec spec) {
        Easing.Type type = spec.getType();
        if (type == Easing.Type.UI_SOFT_IN) return easing(Easing.namedCurveSpec(type));
        if (type == Easing.Type.CUSTOM || type == Easing.Type.CURVE) {
            double[] points = spec.getParameters();
            if (points == null || points.length < 2 || points.length % 2 != 0) {
                points = Easing.defaultParameters(type);
            }
            double[] reflected = new double[points.length];
            for (int i = 0; i < points.length; i += 2) {
                reflected[i] = 1.0 - points[points.length - i - 2];
                reflected[i + 1] = 1.0 - points[points.length - i - 1];
            }
            return EasingSpec.of(type, reflected);
        }
        String name = type.name();
        if (name.startsWith("EASE_IN_OUT_")) return spec;
        if (name.startsWith("EASE_IN_")) {
            return EasingSpec.of(Easing.Type.valueOf(name.replace("EASE_IN_", "EASE_OUT_")));
        }
        if (name.startsWith("EASE_OUT_")) {
            return EasingSpec.of(Easing.Type.valueOf(name.replace("EASE_OUT_", "EASE_IN_")));
        }
        return spec;
    }

    /** Returns the interpolation for the other direction: a value that is held until the end now changes at the start. */
    static Easing.Interpolation interpolation(Easing.Interpolation interpolation) {
        return switch (interpolation) {
            case HOLD -> Easing.Interpolation.STEP;
            case STEP -> Easing.Interpolation.HOLD;
            case TWEEN -> Easing.Interpolation.TWEEN;
        };
    }
}
