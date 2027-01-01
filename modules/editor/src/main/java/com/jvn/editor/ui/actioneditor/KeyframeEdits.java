package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Captures just the touched lanes. Earlier edits and the selection still refer to the same keys. */
final class KeyframeEdits {
    private record State(Keyframe key, double time, double value, EasingSpec easing, Easing.Interpolation mode) {
        State(Keyframe key) {
            this(key, key.getTimeMs(), key.getValue(), key.getEasingSpec(), key.getInterpolation());
        }
        Keyframe restore() {
            key.setTimeMs(time);
            key.setValue(value);
            key.setEasingSpec(easing);
            key.setInterpolation(mode);
            return key;
        }
    }

    private record Lane(EntityTrack track, PropertyType property) {
        List<State> snapshot() {
            return track.getKeyframes(property).stream().map(State::new).toList();
        }
        void restore(List<State> keys) {
            track.setKeyframes(property, keys.stream().map(State::restore).toList());
        }
    }

    private final Map<Lane, List<State>> lanes = new LinkedHashMap<>();
    private final AnimationProject project;
    private final double duration;
    private final TimelinePanel timeline;
    private final Runnable restoreSelection;

    KeyframeEdits(AnimationProject project, TimelinePanel timeline) {
        this.timeline = timeline;
        restoreSelection = timeline.captureSelection();
        this.project = project;
        duration = project.getTotalDurationMs();
    }

    void watch(EntityTrack track, PropertyType property) {
        if (track != null && property != null) lanes.computeIfAbsent(new Lane(track, property), Lane::snapshot);
    }

    void sort() {
        lanes.keySet().forEach(lane -> lane.track.sortKeyframes(lane.property));
    }

    void restore() {
        lanes.forEach(Lane::restore);
    }

    /** Return null for gestures that leave everything where it started. */
    PuppeteerCommand finish(String name) {
        sort();
        KeyframeEdits after = new KeyframeEdits(project, timeline);
        lanes.entrySet().removeIf(entry -> {
            var current = entry.getKey().snapshot();
            if (current.equals(entry.getValue())) return true;
            after.lanes.put(entry.getKey(), current);
            return false;
        });
        if (lanes.isEmpty()) return null;
        boolean resized = duration != after.duration;
        return new PuppeteerCommand(name, () -> {
            after.restore();
            if (resized) project.setTotalDurationMs(after.duration);
            after.restoreSelection.run();
        }, () -> {
            restore();
            if (resized) project.setTotalDurationMs(duration);
            restoreSelection.run();
        });
    }
}
