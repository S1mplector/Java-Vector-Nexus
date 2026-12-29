package com.jvn.core.animation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Label2D;
import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.graphics.Camera2D;

/**
 * Plays a {@link TimelineData} in a scene, which it reaches through a {@link SceneAccessor}.
 *
 * <p>Create a runner for each playback and call {@link #update(long)} once per frame. It moves the playhead,
 * sends out the audio and event cues that were passed, and sets the animated properties to their values.
 * {@link #applyFrame} shows any moment without cues, for example while an author drags the playhead.
 *
 * <p>The runner sets properties only while it runs. When a timeline ends, everything stays at its last values.
 * A runner can't be started again.
 */
public class TimelineRunner {

    /** Epsilon for floating-point time comparisons. */
    private static final double EPS = 1e-6;
    /**
     * Most rounds of a looping timeline whose cues are sent in one update. Without the limit, a game that was
     * paused for long would send all missed ones at once.
     */
    private static final long MAX_CUE_CYCLES_PER_UPDATE = 256;

    /** The timeline data being played. */
    private final TimelineData timeline;

    /** The scene adapter that receives property updates and cue callbacks. */
    private final SceneAccessor scene;

    /** Audio cues sorted by time for efficient triggering during playback. */
    private final List<TimelineData.AudioCue> sortedAudioCues;

    /** Event cues sorted by time for efficient triggering during playback. */
    private final List<TimelineData.EventCue> sortedEventCues;

    /**
     * Scale of each entity before it was mirrored, by name. Mirroring multiplies the scale, so it always has to
     * start from the original one.
     */
    private final Map<String, double[]> baseScaleByEntity = new HashMap<>();

    /** Current playhead position in milliseconds. */
    private double elapsedMs = 0;

    /** {@code true} if the last frame landed exactly on the loop point, and so already fired the cues at time 0. */
    private boolean startCuesFired = false;

    /** {@code true} once the playhead reaches the end (non-looping only). */
    private boolean finished = false;
    /** What runs once at the end; {@code null} after that. */
    private Runnable onFinished;
    private DoubleConsumer onFrame;

    /**
     * Construct a runner for the given timeline.
     *
     * @param timeline the animation data to play
     * @param scene    the scene adapter for entity/camera/audio access
     */
    public TimelineRunner(TimelineData timeline, SceneAccessor scene) {
        this.timeline = timeline;
        this.scene = scene;
        this.sortedAudioCues = new ArrayList<>(timeline.getAudioCues());
        this.sortedAudioCues.sort(Comparator.comparingDouble(TimelineData.AudioCue::getTimeMs));
        this.sortedEventCues = new ArrayList<>(timeline.getEventCues());
        this.sortedEventCues.sort(Comparator.comparingDouble(TimelineData.EventCue::getTimeMs));
    }

    /** @return the timeline being played */
    public TimelineData getTimeline() { return timeline; }

    /** @return {@code true} if playback has completed (always {@code false} for looping timelines) */
    public boolean isFinished() { return finished; }

    /** @return the current playhead position in milliseconds */
    public double getElapsedMs() { return elapsedMs; }

    /** Sets what runs once when the timeline ends, or {@code null} for nothing. */
    public void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    /** Sets a listener that gets the playhead position, in milliseconds, after each applied frame. */
    public void setOnFrame(DoubleConsumer onFrame) {
        this.onFrame = onFrame;
    }

    /** Tells the frame listener about the last frame without moving the playhead or any entity. */
    public void reportLastFrame() {
        if (onFrame != null) onFrame.accept(timeline.getDurationMs());
    }

    /**
     * Moves the playhead on, sends the cues that lie between its old and new position, and applies the new
     * values. When a timeline that doesn't loop reaches its end, the listener for the end runs before the last
     * values are applied. Does nothing after that.
     *
     * <p>A cue at the very start is sent with the first update that moves the playhead. If a looping timeline
     * runs on by many rounds at once, only the cues of the last 256 are sent.
     *
     * @param deltaMs time since the last frame in milliseconds; 0 or less applies the current values again
     */
    public void update(long deltaMs) {
        if (finished) return;

        double rawDuration = timeline.getDurationMs();
        double duration = Double.isFinite(rawDuration) ? Math.max(0.0, rawDuration) : 0.0;
        double safeDelta = Math.max(0L, deltaMs);
        if (safeDelta <= 0.0) {
            applyFrame(elapsedMs);
            return;
        }
        double prevElapsed = elapsedMs;
        double nextElapsed = prevElapsed + safeDelta;

        if (duration <= EPS) {
            triggerAudioInterval(prevElapsed, nextElapsed, 1.0, timeline.isLooping());
            triggerEventInterval(prevElapsed, nextElapsed, 1.0, timeline.isLooping());
            elapsedMs = 0.0;
            if (!timeline.isLooping()) markFinished();
            applyFrame(elapsedMs);
            return;
        }

        if (timeline.isLooping()) {
            triggerAudioInterval(prevElapsed, nextElapsed, duration, true);
            triggerEventInterval(prevElapsed, nextElapsed, duration, true);
            elapsedMs = nextElapsed % duration;
            startCuesFired = elapsedMs <= EPS;
        } else {
            double clampedNext = Math.min(nextElapsed, duration);
            triggerAudioInterval(prevElapsed, clampedNext, duration, false);
            triggerEventInterval(prevElapsed, clampedNext, duration, false);
            elapsedMs = clampedNext;
            if (nextElapsed >= duration - EPS) markFinished();
        }
        applyFrame(elapsedMs);
    }

    /**
     * Sets all animated properties to their values at a time, without moving the playhead or sending cues.
     * Entities that the scene doesn't know are skipped, but their custom properties are still passed to the
     * scene.
     *
     * <p>Properties without keyframes keep the value that the entity has. The frame listener is called
     * afterwards.
     *
     * @param timeMs time in milliseconds from the start; a value that isn't finite counts as 0
     */
    public void applyFrame(double timeMs) {
        if (!Double.isFinite(timeMs)) timeMs = 0.0;
        for (TimelineData.Track track : timeline.getTracks()) {
            if (track.hasKeyframes(TimelineData.Property.CAMERA_X)) {
                scene.setCameraX(track.getValueAt(TimelineData.Property.CAMERA_X, timeMs));
            }
            if (track.hasKeyframes(TimelineData.Property.CAMERA_Y)) {
                scene.setCameraY(track.getValueAt(TimelineData.Property.CAMERA_Y, timeMs));
            }
            if (track.hasKeyframes(TimelineData.Property.CAMERA_ZOOM)) {
                scene.setCameraZoom(track.getValueAt(TimelineData.Property.CAMERA_ZOOM, timeMs));
            }

            Entity2D entity = scene.findEntity(track.getEntityName());
            for (var entry : track.getAllCustomKeyframes().entrySet()) {
                String propertyKey = entry.getKey();
                if (propertyKey == null || propertyKey.isBlank()) continue;
                double defaultValue = resolveCustomPropertyDefault(track.getEntityName(), entity, propertyKey);
                double value = track.getCustomValueAt(propertyKey, timeMs, defaultValue);
                scene.applyCustomProperty(track.getEntityName(), propertyKey, value);
            }

            if (entity == null) continue;

            applyPosition(track, entity, timeMs);
            if (track.hasKeyframes(TimelineData.Property.Z)) {
                double z = track.getValueAt(TimelineData.Property.Z, timeMs);
                entity.setZ(z);
            }
            if (track.hasKeyframes(TimelineData.Property.PIVOT_X) || track.hasKeyframes(TimelineData.Property.PIVOT_Y)) {
                double pivotX = track.hasKeyframes(TimelineData.Property.PIVOT_X)
                    ? track.getValueAt(TimelineData.Property.PIVOT_X, timeMs)
                    : getPivotX(entity);
                double pivotY = track.hasKeyframes(TimelineData.Property.PIVOT_Y)
                    ? track.getValueAt(TimelineData.Property.PIVOT_Y, timeMs)
                    : getPivotY(entity);
                setPivot(entity, pivotX, pivotY);
            }
            if (track.hasKeyframes(TimelineData.Property.ROTATION)) {
                double rot = track.getValueAt(TimelineData.Property.ROTATION, timeMs);
                entity.setRotationDeg(rot);
            }
            boolean hasScaleX = track.hasKeyframes(TimelineData.Property.SCALE_X);
            boolean hasScaleY = track.hasKeyframes(TimelineData.Property.SCALE_Y);
            boolean hasMirrorX = track.hasKeyframes(TimelineData.Property.MIRROR_X);
            if (hasScaleX || hasScaleY || hasMirrorX) {
                double[] baseScale = hasMirrorX ? baseScaleFor(track.getEntityName(), entity) : null;
                double sx = hasScaleX
                    ? track.getValueAt(TimelineData.Property.SCALE_X, timeMs)
                    : hasMirrorX && baseScale != null
                        ? baseScale[0]
                        : entity.getScaleX();
                double sy = hasScaleY
                    ? track.getValueAt(TimelineData.Property.SCALE_Y, timeMs)
                    : entity.getScaleY();
                if (hasMirrorX) {
                    sx *= mirrorFactor(track.getValueAt(TimelineData.Property.MIRROR_X, timeMs));
                }
                entity.setScale(sx, sy);
            }
            if (track.hasKeyframes(TimelineData.Property.ALPHA)) {
                double alpha = track.getValueAt(TimelineData.Property.ALPHA, timeMs);
                applyAlpha(entity, alpha);
            }
            if (track.hasKeyframes(TimelineData.Property.VISIBILITY)) {
                double visible = track.getValueAt(TimelineData.Property.VISIBILITY, timeMs);
                entity.setVisible(visible >= 0.5);
            }

        }
        if (onFrame != null) onFrame.accept(timeMs);
    }

    /**
     * Moves an entity to where a track has it at a time. A coordinate without keyframes stays as it is. A
     * {@link TimelineDrivenEntity} is told which coordinates are animated and decides itself what to do.
     */
    public static void applyPosition(TimelineData.Track track, Entity2D entity, double timeMs) {
        boolean hasX = track.hasKeyframes(TimelineData.Property.X);
        boolean hasY = track.hasKeyframes(TimelineData.Property.Y);
        if (!hasX && !hasY) return;
        double x = hasX ? track.getValueAt(TimelineData.Property.X, timeMs) : entity.getX();
        double y = hasY ? track.getValueAt(TimelineData.Property.Y, timeMs) : entity.getY();
        if (entity instanceof TimelineDrivenEntity drivenEntity) {
            drivenEntity.setTimelinePosition(x, y, hasX, hasY);
        } else {
            entity.setPosition(x, y);
        }
    }

    /** Returns the scale that an entity had when it was first mirrored, and remembers it. */
    private double[] baseScaleFor(String entityName, Entity2D entity) {
        String key = entityName != null && !entityName.isBlank()
            ? entityName
            : Integer.toHexString(System.identityHashCode(entity));
        return baseScaleByEntity.computeIfAbsent(key, ignored -> new double[]{
            entity != null ? entity.getScaleX() : 1.0,
            entity != null ? entity.getScaleY() : 1.0
        });
    }

    /**
     * Returns the factor for the horizontal scale of a mirrored entity: 1 for not mirrored, 0 halfway and -1
     * for mirrored. It follows a cosine, which looks like a card being turned.
     *
     * @param mirrorX progress of the mirroring, limited to 0 through 1
     */
    private static double mirrorFactor(double mirrorX) {
        if (!Double.isFinite(mirrorX)) return 1.0;
        double clamped = Math.max(0.0, Math.min(1.0, mirrorX));
        return Math.cos(clamped * Math.PI);
    }

    /**
     * Sends the audio cues between two moments. In a looping timeline, the interval may cover several rounds.
     *
     * @param startAbs start in milliseconds, already covered by the previous frame unless it is 0
     * @param endAbs end in milliseconds, which may lie after the end of a looping timeline
     * @param duration length of a round in milliseconds
     */
    private void triggerAudioInterval(double startAbs, double endAbs, double duration, boolean looping) {
        if (sortedAudioCues.isEmpty() || endAbs + EPS < startAbs) return;

        if (!looping) {
            triggerAudioWindow(startAbs, endAbs, startAbs <= EPS);
            return;
        }

        long startCycle = (long) Math.floor(startAbs / duration);
        long endCycle = (long) Math.floor(endAbs / duration);
        long firstCycle = startCycle;
        startCycle = boundedCueStartCycle(startCycle, endCycle);
        for (long cycle = startCycle; cycle <= endCycle; cycle++) {
            double cycleBase = cycle * duration;
            double localStart = (cycle == startCycle) ? (startAbs - cycleBase) : 0.0;
            double localEnd = (cycle == endCycle) ? (endAbs - cycleBase) : duration;
            triggerAudioWindow(localStart, localEnd, localStart <= EPS && !(cycle == firstCycle && startCuesFired));
            if (cycle == endCycle) break;
        }
    }

    /** Sends the event cues between two moments, by the same rules as {@link #triggerAudioInterval}. */
    private void triggerEventInterval(double startAbs, double endAbs, double duration, boolean looping) {
        if (sortedEventCues.isEmpty() || endAbs + EPS < startAbs) return;

        if (!looping) {
            triggerEventWindow(startAbs, endAbs, startAbs <= EPS);
            return;
        }

        long startCycle = (long) Math.floor(startAbs / duration);
        long endCycle = (long) Math.floor(endAbs / duration);
        long firstCycle = startCycle;
        startCycle = boundedCueStartCycle(startCycle, endCycle);
        for (long cycle = startCycle; cycle <= endCycle; cycle++) {
            double cycleBase = cycle * duration;
            double localStart = (cycle == startCycle) ? (startAbs - cycleBase) : 0.0;
            double localEnd = (cycle == endCycle) ? (endAbs - cycleBase) : duration;
            triggerEventWindow(localStart, localEnd, localStart <= EPS && !(cycle == firstCycle && startCuesFired));
            if (cycle == endCycle) break;
        }
    }

    /**
     * Sends the event cues within one round.
     *
     * @param includeStart whether cues exactly at the start are sent too
     */
    private void triggerEventWindow(double localStart, double localEnd, boolean includeStart) {
        for (TimelineData.EventCue cue : sortedEventCues) {
            if (cue == null || cue.getType().isBlank()) continue;
            double t = cue.getTimeMs();
            boolean inWindow = includeStart
                ? (t + EPS >= localStart && t <= localEnd + EPS)
                : (t > localStart + EPS && t <= localEnd + EPS);
            if (!inWindow) continue;
            scene.onEventCue(cue.getType(), cue.getPayload());
        }
    }

    /**
     * Sends the audio cues within one round.
     *
     * @param includeStart whether cues exactly at the start are sent too
     */
    private void triggerAudioWindow(double localStart, double localEnd, boolean includeStart) {
        for (TimelineData.AudioCue cue : sortedAudioCues) {
            if (cue == null || cue.getTrackPath().isBlank()) continue;
            double t = cue.getTimeMs();
            boolean inWindow = includeStart
                ? (t + EPS >= localStart && t <= localEnd + EPS)
                : (t > localStart + EPS && t <= localEnd + EPS);
            if (!inWindow) continue;
            scene.playAudioCue(
                cue.getTrackPath(),
                cue.getChannel(),
                cue.getVolume(),
                cue.isLoop(),
                cue.getFadeInMs()
            );
        }
    }

    /**
     * Sets the opacity of a sprite, label or panel. Labels and panels keep their color. Other entities have no
     * opacity and stay as they are.
     */
    private void applyAlpha(Entity2D entity, double alpha) {
        if (entity instanceof Sprite2D s) {
            s.setAlpha(alpha);
        } else if (entity instanceof Label2D l) {
            l.setColor(l.getColorR(), l.getColorG(), l.getColorB(), alpha);
        } else if (entity instanceof Panel2D p) {
            p.setFill(p.getFillR(), p.getFillG(), p.getFillB(), alpha);
        }
    }

    /** Returns the horizontal pivot of an entity as a fraction of its width. */
    private static double getPivotX(Entity2D entity) {
        return entity.getOriginX();
    }

    /** Returns the vertical pivot of an entity as a fraction of its height. */
    private static double getPivotY(Entity2D entity) {
        return entity.getOriginY();
    }

    /** Sets the point around which an entity turns, as fractions of its size limited to 0 through 1. */
    private static void setPivot(Entity2D entity, double pivotX, double pivotY) {
        entity.setOrigin(clampPivot(pivotX), clampPivot(pivotY));
    }

    /** Limits a fraction to 0 through 1. A value that isn't finite becomes 0.5. */
    private static double clampPivot(double value) {
        if (!Double.isFinite(value)) return 0.5;
        if (value < 0.0) return 0.0;
        if (value > 1.0) return 1.0;
        return value;
    }

    /**
     * Returns the value of a custom property that has no keyframes: the default of the camera or entity
     * property, or the current value of a known entity.
     */
    private double resolveCustomPropertyDefault(String target, Entity2D entity, String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return 0.0;
        if ("__camera__".equals(target)) {
            var definition = Camera2D.getAnimatableProperty(propertyKey);
            return definition != null ? definition.getDefaultValue() : 0.0;
        }
        if (entity == null) {
            var definition = Entity2D.getAnimatableProperty(propertyKey);
            return definition != null ? definition.getDefaultValue() : 0.0;
        }
        return entity.readCustomProperty(propertyKey);
    }

    /**
     * Ends the playback and runs the listener for the end, which is forgotten first and therefore runs only
     * once.
     */
    private void markFinished() {
        if (finished) return;
        finished = true;
        Runnable callback = onFinished;
        onFinished = null;
        if (callback != null) {
            callback.run();
        }
    }

    /**
     * Returns the first round whose cues are sent, so that there are at most
     * {@link #MAX_CUE_CYCLES_PER_UPDATE}.
     */
    private static long boundedCueStartCycle(long startCycle, long endCycle) {
        if (endCycle < startCycle) return startCycle;
        long earliestRetained = endCycle > Long.MIN_VALUE + MAX_CUE_CYCLES_PER_UPDATE
            ? endCycle - MAX_CUE_CYCLES_PER_UPDATE + 1
            : Long.MIN_VALUE;
        return Math.max(startCycle, earliestRetained);
    }
}
