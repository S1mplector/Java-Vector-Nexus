package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToDoubleBiFunction;

/** Local channel changes for one stage pose, including any linked followers. */
final class PoseDraft {
    private record Channel(EntityTrack track, PropertyType property) {}
    private final Map<Channel, Double> values = new LinkedHashMap<>();
    private final ToDoubleBiFunction<EntityTrack, PropertyType> baseline;
    private final double time;

    PoseDraft(double time, ToDoubleBiFunction<EntityTrack, PropertyType> baseline) {
        this.time = time;
        this.baseline = baseline;
    }

    boolean isEmpty() { return values.isEmpty(); }
    boolean touchesLockedTrack(AnimationProject project) {
        return values.keySet().stream().anyMatch(channel -> MotionTools.locked(project, channel.track()));
    }
    double time() { return time; }
    boolean at(double ms) { return Math.abs(ms - time) < 0.001; }

    private double sample(EntityTrack track, PropertyType property) {
        return PuppeteerEntityValues.valueAtTimeOrFallback(track, property, time, baseline.applyAsDouble(track, property));
    }

    double value(EntityTrack track, PropertyType property) {
        return values.getOrDefault(new Channel(track, property), sample(track, property));
    }

    void change(EntityTrack track, PropertyType property, double value) {
        if (track == null || track.isLocked() || !Double.isFinite(value)) return;
        var channel = new Channel(track, property);
        double epsilon = switch (property) {
            case X, Y, CAMERA_X, CAMERA_Y -> 0.01;
            case ROTATION -> 0.1;
            default -> 0.00001;
        };
        if (Math.abs(value - sample(track, property)) <= epsilon) values.remove(channel);
        else values.put(channel, value);
    }

    void capture(EntityTrack track, PropertyType... properties) {
        if (track == null || track.isLocked()) return;
        for (var property : properties) {
            if (track.findKeyframeAt(property, time) == null) {
                values.putIfAbsent(new Channel(track, property), sample(track, property));
            }
        }
    }

    PuppeteerCommand command(boolean preserveStart) {
        var edits = new ArrayList<PuppeteerCommand>();
        values.forEach((channel, value) -> {
            var track = channel.track();
            var property = channel.property();
            if (preserveStart && time > 0.001 && !track.hasKeyframes(property)) {
                edits.add(PuppeteerCommand.upsertKeyframe(track, property, 0, baseline.applyAsDouble(track, property)));
            }
            edits.add(PuppeteerCommand.upsertKeyframe(track, property, time, value));
        });
        return PuppeteerCommand.composite("Set pose", edits);
    }

    /** Use the regular evaluator (including groups and constraints) without publishing provisional keys. */
    void preview(Runnable evaluate) {
        var edit = command(false);
        edit.execute();
        try { evaluate.run(); }
        finally { edit.undo(); }
    }
}
