package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.editor.ui.actioneditor.KeyframeSelectionModel.KeyframeRef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Plans additions before touching any lane. A collision on one target cancels the whole gesture. */
final class MotionTools {
    private MotionTools() {}

    record Lane(EntityTrack track, PropertyType property) {
        List<Keyframe> keys() { return track.getKeyframes(property); }
    }

    record Addition(Lane lane, Keyframe key) {}
    record Plan(List<Addition> additions, String error) {
        static Plan reject(String message) { return new Plan(List.of(), message); }
    }

    static boolean locked(AnimationProject project, EntityTrack track) {
        if (track == null || track.isLocked()) return true;
        EntityGroup group = project.getGroup(track.getEntityName());
        if (group == null || group.getGroupTrack() != track) {
            if (!track.hasParent()) return false;
            group = project.getGroup(track.getParentGroupName());
        }
        var visited = new java.util.HashSet<EntityGroup>();
        while (group != null && visited.add(group)) {
            if (group.isLocked() || group.getGroupTrack().isLocked()) return true;
            group = group.hasParent() ? project.getGroup(group.getParentGroupName()) : null;
        }
        return false;
    }

    /** A breakdown uses the two surrounding values, independent of the cursor's distance from each. */
    static Keyframe breakdown(Lane lane, double time, double weight) {
        if (!Double.isFinite(weight) || weight < 0 || weight > 1) return null;
        if (lane.property == PropertyType.VISIBILITY || lane.property == PropertyType.MIRROR_X) return null;
        Keyframe previous = null;
        for (var key : lane.keys()) {
            if (key.getTimeMs() > time) {
                if (previous == null) return null;
                return new Keyframe(time, previous.getValue() * (1 - weight) + key.getValue() * weight);
            }
            previous = key;
        }
        return null;
    }

    /**
     * Samples every selected segment before changing interpolation. The frame grid starts at the
     * first selected time across all lanes. Original endpoints stay in place, even off the grid.
     */
    static Plan holds(List<KeyframeRef> selection, Function<KeyframeRef, EntityTrack> resolve, double step) {
        if (selection.isEmpty() || !Double.isFinite(step) || step <= 0) return Plan.reject("Select a movement first.");
        double origin = selection.getFirst().keyframe().getTimeMs();
        var lanes = new LinkedHashMap<Lane, java.util.Set<Keyframe>>();
        for (var ref : selection) {
            var lane = new Lane(resolve.apply(ref), ref.property());
            lanes.computeIfAbsent(lane, ignored -> new java.util.HashSet<>()).add(ref.keyframe());
        }
        var changes = new ArrayList<Addition>();
        for (var entry : lanes.entrySet()) {
            Lane lane = entry.getKey();
            var keys = lane.keys();
            for (int i = 1; i < keys.size(); i++) {
                var from = keys.get(i - 1);
                var to = keys.get(i);
                if (!entry.getValue().contains(from) || !entry.getValue().contains(to)) continue;
                if (to.getInterpolation() == Easing.Interpolation.HOLD) continue;
                double first = Math.floor((from.getTimeMs() - origin + 0.001) / step) + 1;
                for (int frame = 0; ; frame++) {
                    double time = origin + (first + frame) * step;
                    if (time >= to.getTimeMs() - 0.001) break;
                    if (changes.size() >= 10000) return Plan.reject("Select a shorter range or use a lower frame rate.");
                    double value = lane.track.getValueAt(lane.property, time);
                    changes.add(new Addition(lane, new Keyframe(time, value)));
                }
                changes.add(new Addition(lane, to));
            }
        }
        return changes.isEmpty() ? Plan.reject("Select neighboring keys with a tween or step between them.")
            : new Plan(changes, null);
    }

    /** The selection is ordered in time. Mirror around the last pose shared by all lanes. */
    static Plan append(List<KeyframeRef> selection, Function<KeyframeRef, EntityTrack> resolve,
                       int copies, double gap, boolean mirror) {
        if (selection.isEmpty()) return Plan.reject("Select the keys to copy.");
        if (copies < 1 || copies > 100 || (mirror && copies != 1)) {
            return Plan.reject("Choose 1 to 100 copies.");
        }
        double start = selection.getFirst().keyframe().getTimeMs();
        double end = selection.getLast().keyframe().getTimeMs();
        double span = end - start;
        if (span <= 0.001) return Plan.reject("Select at least two different times.");
        if (selection.size() * (long) copies > 10000) return Plan.reject("Select fewer keys or make fewer copies.");
        Map<Lane, List<Keyframe>> lanes = new LinkedHashMap<>();
        for (var ref : selection) {
            var lane = new Lane(resolve.apply(ref), ref.property());
            lanes.computeIfAbsent(lane, ignored -> new ArrayList<>()).add(ref.keyframe());
        }
        List<Addition> additions = new ArrayList<>();
        for (var entry : lanes.entrySet()) {
            Lane lane = entry.getKey();
            var source = entry.getValue();
            double until = mirror ? end + end - source.getFirst().getTimeMs()
                : source.getLast().getTimeMs() + copies * (span + gap);
            if (!Double.isFinite(until)) return Plan.reject("The new keys would be outside the timeline.");
            for (var key : lane.keys()) {
                if (key.getTimeMs() > end && key.getTimeMs() <= until + 0.001) {
                    return Plan.reject("Make room after the selection on " + lane.track.getEntityName()
                        + " / " + lane.property.getDisplayName() + ". No keys were changed.");
                }
            }
            for (int copy = 1; copy <= copies; copy++) {
                for (int i = 0; i < source.size(); i++) {
                    var original = source.get(i);
                    if (mirror && end - original.getTimeMs() <= 0.001) continue;
                    var key = original.copy();
                    if (mirror) {
                        key.setTimeMs(end + (end - original.getTimeMs()));
                        // A lane ending early holds still across the turnaround.
                        if (i + 1 == source.size()) {
                            key.setInterpolation(Easing.Interpolation.HOLD);
                        } else {
                            var incoming = source.get(i + 1);
                            key.setEasingSpec(ReversedCurves.easing(incoming.getEasingSpec()));
                            key.setInterpolation(ReversedCurves.interpolation(incoming.getInterpolation()));
                        }
                    } else {
                        key.setTimeMs(original.getTimeMs() + copy * (span + gap));
                    }
                    additions.add(new Addition(lane, key));
                }
            }
        }
        return new Plan(additions, null);
    }
}
