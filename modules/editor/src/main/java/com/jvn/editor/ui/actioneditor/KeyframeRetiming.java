package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.editor.ui.actioneditor.KeyframeSelectionModel.KeyframeRef;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * Changes when a set of keyframes happens: moves, stretches, spaces, reverses or staggers them.
 *
 * <p>Keyframes at the same time form a pose, for example X and Y of a position. Poses stay together, on all tracks. Only
 * {@link #stagger} shifts the tracks against each other, as that is its purpose.
 *
 * <p>Create an instance for the keyframes of one operation and call one method. The methods change the {@link Keyframe}s
 * directly, restore the order of their tracks and extend the timeline to half a second after the last changed keyframe if
 * it ends before that. They bypass the command history; {@link TimelinePanel} records them with {@link KeyframeEdits}.
 * Each returns whether it was possible. If not, nothing has changed.
 */
final class KeyframeRetiming {
    /** Keyframes closer together than this count as one pose, as in {@link EntityTrack}. */
    private static final double SAME_TIME_MS = 0.001;
    private static final double MIN_STRETCH = 0.05;
    private static final double ROOM_AFTER_LAST_KEY_MS = 500;

    private final AnimationProject project;
    private final List<KeyframeRef> keys;

    /**
     * Prepares an operation.
     *
     * @param project project that contains the keyframes
     * @param keys keyframes to change, in any order
     */
    KeyframeRetiming(AnimationProject project, Collection<KeyframeRef> keys) {
        this.project = project;
        this.keys = new ArrayList<>(keys);
        this.keys.sort(Comparator.comparingDouble(KeyframeRetiming::time));
    }

    /** Returns the time of the first keyframe in milliseconds, or 0 if there are none. */
    double startMs() {
        return keys.isEmpty() ? 0 : time(keys.get(0));
    }

    /** Returns the time between the first and the last keyframe in milliseconds. */
    double lengthMs() {
        return keys.isEmpty() ? 0 : time(keys.get(keys.size() - 1)) - startMs();
    }

    /** Returns the number of poses, that is, of different times. */
    int poseCount() {
        return poseTimes().size();
    }

    /** Returns the number of entities and groups that the keyframes belong to. */
    int targetCount() {
        return (int) keys.stream().map(KeyframeRef::entityName).distinct().count();
    }

    /**
     * Moves the keyframes without changing their distances.
     *
     * @param deltaMs how far to move in milliseconds; negative for earlier, but never before the start of the timeline
     * @param snapMs grid in milliseconds for the first keyframe; 0 or less for none
     * @param ripple whether all later keyframes on unlocked tracks move by the same amount
     * @return {@code false} if nothing would move
     */
    boolean moveBy(double deltaMs, double snapMs, boolean ripple) {
        if (keys.isEmpty() || !Double.isFinite(deltaMs) || Math.abs(deltaMs) < 1e-9) return false;
        double shift = Math.max(0, snap(startMs() + deltaMs, snapMs)) - startMs();
        if (Math.abs(shift) < 1e-9) return false;
        double end = startMs() + lengthMs();
        double last = end + shift;
        if (ripple) last = Math.max(last, moveLaterKeys(end, shift));
        for (KeyframeRef ref : keys) ref.keyframe().setTimeMs(time(ref) + shift);
        finish(last);
        return true;
    }

    /**
     * Moves the keyframes so that the first one is at a time. The others keep their distance to it.
     *
     * @param timeMs new time of the first keyframe in milliseconds
     */
    boolean moveTo(double timeMs) {
        return moveBy(timeMs - startMs(), 0, false);
    }

    /**
     * Changes the distances between the keyframes. The first pose stays.
     *
     * @param factor 2 for twice the distances; at least 0.05
     * @param snapMs grid in milliseconds for the new times, see {@link #retime}; 0 or less for none
     * @return {@code false} if the factor isn't finite or all keyframes are at the same time
     */
    boolean stretch(double factor, double snapMs) {
        if (!Double.isFinite(factor) || lengthMs() <= SAME_TIME_MS) return false;
        double start = startMs();
        double scale = Math.max(MIN_STRETCH, factor);
        retime(time -> start + (time - start) * scale, snapMs);
        return true;
    }

    /**
     * Stretches the keyframes to an exact length, without a grid. The first pose stays.
     *
     * @param lengthMs time from the first to the last keyframe in milliseconds
     * @return {@code false} if the length isn't more than 0 or all keyframes are at the same time
     */
    boolean setLength(double lengthMs) {
        double length = lengthMs();
        if (!Double.isFinite(lengthMs) || lengthMs <= 0 || length <= SAME_TIME_MS) return false;
        double start = startMs();
        retime(time -> start + (time - start) / length * lengthMs, 0);
        return true;
    }

    /**
     * Spaces the poses evenly between the first and the last one.
     *
     * @param snapMs grid in milliseconds for the new times, see {@link #retime}; 0 or less for none
     * @return {@code false} for fewer than three poses
     */
    boolean distribute(double snapMs) {
        List<Double> poses = poseTimes();
        if (poses.size() < 3) return false;
        double start = startMs();
        double step = lengthMs() / (poses.size() - 1);
        retime(time -> start + poseIndex(poses, time) * step, snapMs);
        return true;
    }

    /**
     * Plays the movement between the first and the last keyframe backwards. Each keyframe keeps its value, and the easings
     * are turned around with {@link ReversedCurves}.
     *
     * @return {@code false} if all keyframes are at the same time
     */
    boolean reverse() {
        if (lengthMs() <= SAME_TIME_MS) return false;
        for (List<KeyframeRef> lane : lanes()) reverseEasings(lane);
        double sum = startMs() + startMs() + lengthMs();
        retime(time -> sum - time, 0);
        return true;
    }

    /**
     * Lets the targets start one after another. The one that is first now stays; each further one starts a fixed time after
     * the one before it. Targets that start together follow the order of the timeline. Doing this again with another delay
     * therefore replaces the old one.
     *
     * @param delayMs time between two starts in milliseconds; negative to begin with the last target. 0 lets all start
     *     together.
     * @return {@code false} if the delay isn't finite or the keyframes belong to fewer than two targets
     */
    boolean stagger(double delayMs) {
        if (!Double.isFinite(delayMs) || targetCount() < 2) return false;
        List<List<KeyframeRef>> targets = targetsByStart();
        if (delayMs < 0) java.util.Collections.reverse(targets);
        double start = startMs();
        double last = 0;
        for (int i = 0; i < targets.size(); i++) {
            List<KeyframeRef> target = targets.get(i);
            double shift = start + i * Math.abs(delayMs) - time(target.get(0));
            for (KeyframeRef ref : target) {
                ref.keyframe().setTimeMs(time(ref) + shift);
                last = Math.max(last, time(ref));
            }
        }
        finish(last);
        return true;
    }

    /**
     * Gives each pose a new time. If rounding to the grid would bring two poses to the same time, none is rounded, because
     * one of them would be lost.
     */
    private void retime(DoubleUnaryOperator newTime, double snapMs) {
        List<Double> poses = poseTimes();
        boolean onGrid = snapMs > 0
            && poses.stream().mapToDouble(time -> snap(newTime.applyAsDouble(time), snapMs)).distinct().count() == poses.size();
        double last = 0;
        for (KeyframeRef ref : keys) {
            double time = newTime.applyAsDouble(time(ref));
            ref.keyframe().setTimeMs(onGrid ? snap(time, snapMs) : time);
            last = Math.max(last, time(ref));
        }
        finish(last);
    }

    /**
     * Hands the easing of each segment to the keyframe that will end it after the reversal. The keyframe that becomes the
     * first one gets the easing of the current first one, which leads up to the selection.
     */
    private static void reverseEasings(List<KeyframeRef> lane) {
        List<EasingSpec> easings = lane.stream().map(ref -> ref.keyframe().getEasingSpec()).toList();
        List<Easing.Interpolation> modes = lane.stream().map(ref -> ref.keyframe().getInterpolation()).toList();
        int last = lane.size() - 1;
        for (int i = 0; i < last; i++) {
            lane.get(i).keyframe().setEasingSpec(ReversedCurves.easing(easings.get(i + 1)));
            lane.get(i).keyframe().setInterpolation(ReversedCurves.interpolation(modes.get(i + 1)));
        }
        lane.get(last).keyframe().setEasingSpec(easings.get(0));
        lane.get(last).keyframe().setInterpolation(modes.get(0));
    }

    /** Moves all keyframes after a time on unlocked tracks and returns the time of the last one, or 0. */
    private double moveLaterKeys(double afterMs, double shift) {
        double last = 0;
        for (EntityTrack track : allTracks()) {
            if (MotionTools.locked(project, track)) continue;
            for (PropertyType property : track.getAnimatedProperties()) {
                for (Keyframe key : track.getKeyframes(property)) {
                    if (key.getTimeMs() <= afterMs) continue;
                    key.setTimeMs(key.getTimeMs() + shift);
                    last = Math.max(last, key.getTimeMs());
                }
            }
        }
        return last;
    }

    /** Returns the different times in order. */
    private List<Double> poseTimes() {
        List<Double> times = new ArrayList<>();
        for (KeyframeRef ref : keys) {
            if (times.isEmpty() || time(ref) - times.get(times.size() - 1) > SAME_TIME_MS) times.add(time(ref));
        }
        return times;
    }

    /** Returns which pose a time belongs to. */
    private static int poseIndex(List<Double> poses, double time) {
        int index = 0;
        while (index + 1 < poses.size() && poses.get(index + 1) <= time + 1e-9) index++;
        return index;
    }

    /** Returns the keyframes of each property of each target, in order of time. */
    private Collection<List<KeyframeRef>> lanes() {
        record Lane(String target, PropertyType property) {}
        Map<Lane, List<KeyframeRef>> lanes = new LinkedHashMap<>();
        for (KeyframeRef ref : keys) {
            lanes.computeIfAbsent(new Lane(ref.entityName(), ref.property()), lane -> new ArrayList<>()).add(ref);
        }
        return lanes.values();
    }

    /** Returns the keyframes of each target, in order of its first keyframe and then of the timeline. */
    private List<List<KeyframeRef>> targetsByStart() {
        Map<String, Integer> order = new HashMap<>();
        for (EntityTrack track : allTracks()) order.putIfAbsent(track.getEntityName(), order.size());
        Map<String, List<KeyframeRef>> targets = new LinkedHashMap<>();
        for (KeyframeRef ref : keys) targets.computeIfAbsent(ref.entityName(), name -> new ArrayList<>()).add(ref);
        List<List<KeyframeRef>> sorted = new ArrayList<>(targets.values());
        sorted.sort(Comparator.<List<KeyframeRef>>comparingDouble(target -> time(target.get(0)))
            .thenComparingInt(target -> order.getOrDefault(target.get(0).entityName(), Integer.MAX_VALUE)));
        return sorted;
    }

    private List<EntityTrack> allTracks() {
        List<EntityTrack> tracks = new ArrayList<>();
        project.getTracks().forEach(tracks::add);
        for (EntityGroup group : project.getGroups()) tracks.add(group.getGroupTrack());
        return tracks;
    }

    /** Makes room for the last keyframe and restores the order of all tracks. */
    private void finish(double lastMs) {
        if (lastMs > project.getTotalDurationMs()) project.setTotalDurationMs(lastMs + ROOM_AFTER_LAST_KEY_MS);
        for (EntityTrack track : allTracks()) {
            for (PropertyType property : PropertyType.values()) track.sortKeyframes(property);
        }
    }

    private static double time(KeyframeRef ref) {
        return ref.keyframe().getTimeMs();
    }

    private static double snap(double value, double snapMs) {
        return snapMs > 0 ? Math.round(value / snapMs) * snapMs : value;
    }
}
