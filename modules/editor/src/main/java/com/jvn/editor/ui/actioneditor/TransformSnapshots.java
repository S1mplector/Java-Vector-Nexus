package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.jvn.core.scene2d.Entity2D;

/**
 * The keyframes at one time before and after a drag, and the undoable commands that lead from one to the other.
 */
final class TransformSnapshots {
    private TransformSnapshots() {}

    /** Changes up to this size don't count as a movement. In scene units, or without a unit for matrix values. */
    static final double MOVE_INTERACTION_EPSILON = 0.01;

    /**
     * The properties that a drag in the preview can change, and which are therefore recorded before and after
     * it. Scale is not among them.
     */
    static final PropertyType[] TRANSFORM_INTERACTION_PROPERTIES = {
        PropertyType.X,
        PropertyType.Y,
        PropertyType.PIVOT_X,
        PropertyType.PIVOT_Y,
        PropertyType.ROTATION,
        PropertyType.MATRIX_MXX,
        PropertyType.MATRIX_MXY,
        PropertyType.MATRIX_MYX,
        PropertyType.MATRIX_MYY,
        PropertyType.MATRIX_TX,
        PropertyType.MATRIX_TY,
        PropertyType.MIRROR_X
    };

    /** Returns the value of each property at a time, and whether a keyframe holds it. {@code entity} can be null. */
    static Map<PropertyType, PuppeteerCommand.PropertySnapshot> captureTrackSnapshots(
        EntityTrack track,
        double timeMs,
        PropertyType[] properties,
        Entity2D entity
    ) {
        Map<PropertyType, PuppeteerCommand.PropertySnapshot> snapshots = new EnumMap<>(PropertyType.class);
        if (track == null || properties == null) {
            return snapshots;
        }
        for (PropertyType property : properties) {
            Keyframe keyframe = track.findKeyframeAt(property, timeMs);
            boolean present = keyframe != null;
            double value = present
                ? keyframe.getValue()
                : PuppeteerEntityValues.valueAtTimeOrFallback(track, property, timeMs, PuppeteerEntityValues.fallbackPropertyValue(entity, property));
            snapshots.put(property, new PuppeteerCommand.PropertySnapshot(present, value));
        }
        return snapshots;
    }

    /**
     * Returns a command for each target that changed. The maps hold the snapshots by target name, and {@code trackFor}
     * finds or creates the track of a target.
     */
    static List<PuppeteerCommand> buildTransformInteractionCommands(
        Function<String, EntityTrack> trackFor,
        double timeMs,
        Map<String, Map<PropertyType, PuppeteerCommand.PropertySnapshot>> beforeStates,
        Map<String, Map<PropertyType, PuppeteerCommand.PropertySnapshot>> afterStates
    ) {
        List<PuppeteerCommand> commands = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        names.addAll(beforeStates.keySet());
        names.addAll(afterStates.keySet());
        for (String entityName : names) {
            EntityTrack track = trackFor.apply(entityName);
            if (track == null) continue;
            Map<PropertyType, PuppeteerCommand.PropertySnapshot> before = beforeStates.getOrDefault(entityName, Map.of());
            Map<PropertyType, PuppeteerCommand.PropertySnapshot> after = afterStates.getOrDefault(entityName, Map.of());
            Map<PropertyType, PuppeteerCommand.PropertySnapshot> changedBefore = new EnumMap<>(PropertyType.class);
            Map<PropertyType, PuppeteerCommand.PropertySnapshot> changedAfter = new EnumMap<>(PropertyType.class);

            for (PropertyType property : TRANSFORM_INTERACTION_PROPERTIES) {
                PuppeteerCommand.PropertySnapshot beforeSnapshot = before.get(property);
                PuppeteerCommand.PropertySnapshot afterSnapshot = after.get(property);
                if (!transformChanged(property, beforeSnapshot, afterSnapshot)) continue;
                changedBefore.put(property, beforeSnapshot != null ? beforeSnapshot : new PuppeteerCommand.PropertySnapshot(false, 0.0));
                changedAfter.put(property, afterSnapshot != null ? afterSnapshot : new PuppeteerCommand.PropertySnapshot(false, 0.0));
            }

            if (!changedBefore.isEmpty()) {
                commands.add(PuppeteerCommand.applyPropertiesAtTime(
                    track,
                    timeMs,
                    changedBefore,
                    changedAfter,
                    "Edit " + entityName
                ));
            }
        }
        return commands;
    }

    /** Puts the keyframes at a time back to what they were. */
    static void restoreTrackSnapshots(
        EntityTrack track,
        double timeMs,
        Map<PropertyType, PuppeteerCommand.PropertySnapshot> snapshots
    ) {
        if (track == null || snapshots == null) return;
        for (Map.Entry<PropertyType, PuppeteerCommand.PropertySnapshot> propertyEntry : snapshots.entrySet()) {
            restorePropertySnapshot(track, propertyEntry.getKey(), timeMs, propertyEntry.getValue());
        }
    }

    /** Sets the keyframe at a time to its old value, or removes it if there was none. */
    static void restorePropertySnapshot(
        EntityTrack track,
        PropertyType property,
        double timeMs,
        PuppeteerCommand.PropertySnapshot snapshot
    ) {
        if (track == null || property == null || snapshot == null) return;
        if (snapshot.present()) {
            track.upsertKeyframe(property, new Keyframe(timeMs, snapshot.value()));
        } else {
            Keyframe keyframe = track.findKeyframeAt(property, timeMs);
            if (keyframe != null) {
                track.removeKeyframe(property, keyframe);
            }
        }
        track.sortKeyframes(property);
    }

    /** Returns true if the values differ by more than a drag's inaccuracy. Rotation is given more room. */
    static boolean transformChanged(
        PropertyType property,
        PuppeteerCommand.PropertySnapshot before,
        PuppeteerCommand.PropertySnapshot after
    ) {
        if (before == null && after == null) return false;
        if (before == null || after == null) return true;
        double epsilon = property == PropertyType.ROTATION ? 0.1 : MOVE_INTERACTION_EPSILON;
        return Math.abs(before.value() - after.value()) > epsilon;
    }
}
