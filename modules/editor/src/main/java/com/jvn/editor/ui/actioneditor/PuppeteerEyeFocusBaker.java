package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.vn.EyeFocusResolver;
import com.jvn.core.vn.LayerTargetNaming;
import com.jvn.core.vn.VnEyeFocusProfile;

/**
 * Turns a character's gaze into ordinary keyframes. {@link EyeFocusResolver} chooses one of nine directions,
 * numbered like a keypad with 5 in the middle, and the profile names the eye layer for each. The keyframes show
 * that layer, hide the others and move it slightly towards the target.
 *
 * <p>The keyframes don't follow the characters. After source or target move, bake again.
 */
public final class PuppeteerEyeFocusBaker {
    /** Distance between samples if the caller gives no usable one. */
    private static final double DEFAULT_SAMPLE_MS = 100.0;

    private PuppeteerEyeFocusBaker() {}

    /**
     * What was baked at one time.
     *
     * @param keypadIndex direction of the gaze, from 1 to 9
     * @param selectedLayerId layer that is shown
     * @param selectedTargetName track of that layer
     * @param nudgeX horizontal shift of the layer in pixels
     * @param nudgeY vertical shift of the layer in pixels
     */
    public record BakeResult(int keypadIndex, String selectedLayerId, String selectedTargetName, double nudgeX, double nudgeY) {}

    /**
     * Adds keyframes for the gaze at one time, creating the tracks of the eye layers if necessary, and stores
     * the profile in the project. A keyframe that is already at that time only gets the new value and keeps its
     * easing and interpolation, see {@link EntityTrack#upsertKeyframe}. A visibility keyframe that isn't of the
     * hold type therefore stays that way.
     *
     * @param timeMs time of the keyframes; negative values count as 0
     * @param sourceX position of the eyes
     * @param targetX position that the eyes look at
     * @return what was baked, or {@code null} if there is no project, profile or character, or the profile has
     *     no layer for the direction and none for the middle
     */
    public static BakeResult applyAt(
            AnimationProject project,
            VnEyeFocusProfile profile,
            double timeMs,
            double sourceX,
            double sourceY,
            double targetX,
            double targetY
    ) {
        if (project == null || profile == null || profile.characterId().isBlank()) return null;
        EyeFocusResolver.Result resolved = EyeFocusResolver.resolve(
            sourceX,
            sourceY,
            targetX,
            targetY,
            profile.deadZone(),
            profile.maxNudgePx(),
            profile.strength()
        );
        return bakeResolved(project, profile, Math.max(0.0, timeMs), resolved);
    }

    /**
     * Adds keyframes for the gaze at regular times from {@code startMs} to {@code endMs}, and always at the
     * end. The two times can be given in either order. Source and target stay the same for the whole range.
     *
     * @param sampleMs distance between keyframes; 100 ms if it isn't a positive number
     */
    public static void applyRange(
            AnimationProject project,
            VnEyeFocusProfile profile,
            double startMs,
            double endMs,
            double sourceX,
            double sourceY,
            double targetX,
            double targetY,
            double sampleMs
    ) {
        if (project == null || profile == null) return;
        double start = Math.max(0.0, Math.min(startMs, endMs));
        double end = Math.max(start, Math.max(startMs, endMs));
        double step = sampleMs > 0.0 && Double.isFinite(sampleMs) ? sampleMs : DEFAULT_SAMPLE_MS;
        for (double time = start; time <= end + 0.001; time += step) {
            applyAt(project, profile, time, sourceX, sourceY, targetX, targetY);
        }
        if (end > start && Math.abs(((end - start) % step)) > 0.001) {
            applyAt(project, profile, end, sourceX, sourceY, targetX, targetY);
        }
    }

    /**
     * Returns the track name of an expression's layer in the form {@code character_expression_layer}. A blank
     * expression counts as {@code neutral}. The result is empty if one of the parts has no usable characters.
     */
    public static String targetName(String characterId, String expression, String layerId) {
        String safeCharacter = LayerTargetNaming.selectorSafeName(characterId);
        String safeExpression = LayerTargetNaming.selectorSafeName(expression == null || expression.isBlank() ? "neutral" : expression);
        String safeLayer = LayerTargetNaming.selectorSafeName(layerId);
        if (safeCharacter.isBlank() || safeExpression.isBlank() || safeLayer.isBlank()) return "";
        return safeCharacter + "_" + safeExpression + "_" + safeLayer;
    }

    /**
     * Adds the keyframes for a direction. Layers of all nine directions get a visibility keyframe, so that a
     * layer shown earlier disappears.
     */
    private static BakeResult bakeResolved(AnimationProject project, VnEyeFocusProfile profile, double timeMs, EyeFocusResolver.Result resolved) {
        if (resolved == null) return null;
        String selectedLayer = profile.layerIdFor(resolved.keypadIndex());
        if (selectedLayer == null || selectedLayer.isBlank()) {
            selectedLayer = profile.layerIdFor(5);
        }
        if (selectedLayer == null || selectedLayer.isBlank()) return null;

        for (int keypad = 1; keypad <= 9; keypad++) {
            String layerId = profile.layerIdFor(keypad);
            if (layerId == null || layerId.isBlank()) continue;
            String targetName = targetName(profile.characterId(), profile.expression(), layerId);
            if (targetName.isBlank()) continue;
            EntityTrack track = project.getOrCreateTrack(targetName);
            track.upsertKeyframe(PropertyType.VISIBILITY, hold(timeMs, layerId.equals(selectedLayer) ? 1.0 : 0.0));
        }

        String selectedTarget = targetName(profile.characterId(), profile.expression(), selectedLayer);
        if (selectedTarget.isBlank()) return null;
        EntityTrack selectedTrack = project.getOrCreateTrack(selectedTarget);
        selectedTrack.upsertKeyframe(PropertyType.X, tween(timeMs, resolved.nudgeX()));
        selectedTrack.upsertKeyframe(PropertyType.Y, tween(timeMs, resolved.nudgeY()));
        project.setEyeFocusProfile(profile);
        return new BakeResult(resolved.keypadIndex(), selectedLayer, selectedTarget, resolved.nudgeX(), resolved.nudgeY());
    }

    /** Creates a keyframe whose value stays until the next one. */
    private static Keyframe hold(double timeMs, double value) {
        return new Keyframe(timeMs, value, EasingSpec.of(Easing.Type.LINEAR), Easing.Interpolation.HOLD);
    }

    /** Creates a keyframe with a linear movement. */
    private static Keyframe tween(double timeMs, double value) {
        return new Keyframe(timeMs, value, EasingSpec.of(Easing.Type.LINEAR), Easing.Interpolation.TWEEN);
    }
}
