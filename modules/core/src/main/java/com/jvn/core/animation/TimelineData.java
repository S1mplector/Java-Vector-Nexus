package com.jvn.core.animation;

import com.jvn.core.math.Scalars;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An animation as the engine plays it: which properties of which entities change over time, and which sounds
 * and events happen on the way.
 *
 * <p>A timeline has one {@link Track} for each entity. A track holds {@link Keyframe}s for each
 * {@link Property}, and the values between them are calculated on demand. {@link AudioCue}s and
 * {@link EventCue}s belong to the timeline as a whole. All times are milliseconds from its start.
 *
 * <p>Timelines are made in the Puppeteer editor, exported as code, read by {@link TimelineDataParser} and kept
 * in the {@link TimelineRegistry} under their name. {@link TimelineRunner} plays them. A timeline holds no
 * playback state, so several runners can share it, but it must not be changed meanwhile.
 */
public class TimelineData {

    /**
     * Animatable properties that can be keyframed on a track.
     * Entity properties map to {@link com.jvn.core.scene2d.Entity2D} fields;
     * camera properties map to {@link SceneAccessor} hooks.
     */
    public enum Property {
        /**
         * Properties of the entity, except for those starting with {@code CAMERA_}, which belong to the scene's
         * camera. Rotation is in degrees, scales, zoom and alpha are factors with 1 as normal, and an entity is
         * visible from a value of 0.5.
         */
        X, Y, Z, PIVOT_X, PIVOT_Y, ROTATION, SCALE_X, SCALE_Y, MIRROR_X, ALPHA, VISIBILITY,
        CAMERA_X, CAMERA_Y, CAMERA_ZOOM
    }

    /**
     * A discrete event cue on the timeline (expression change, dialogue
     * marker, script call, etc.). Fired exactly once when the playhead
     * crosses the cue time.
     *
     * @see SceneAccessor#onEventCue(String, java.util.Map)
     */
    public static class EventCue {
        /** The absolute time (ms) at which this cue fires. */
        private final double timeMs;
        /** The event type identifier (e.g. "expression", "script_call"). */
        private final String type;
        /** Immutable key-value payload describing the event. */
        private final java.util.Map<String, String> payload;

        /** Creates a cue. A negative time becomes 0, and the payload is copied. */
        public EventCue(double timeMs, String type, java.util.Map<String, String> payload) {
            this.timeMs = Math.max(0.0, timeMs);
            this.type = type == null ? "" : type.trim();
            this.payload = payload != null
                ? Collections.unmodifiableMap(new java.util.LinkedHashMap<>(payload))
                : Collections.emptyMap();
        }

        /** Returns when the cue fires, in milliseconds from the start. */
        public double getTimeMs() { return timeMs; }
        /** Returns the type of the event, or an empty string if it has none. */
        public String getType() { return type; }
        /** Returns the details of the event. The map can't be changed. */
        public java.util.Map<String, String> getPayload() { return payload; }
        /** Returns a payload value, or an empty string if there is none. */
        public String getPayloadValue(String key) { return payload.getOrDefault(key, ""); }
    }

    /**
     * An audio cue that triggers playback of a sound/music track at a
     * specific point in the timeline.
     *
     * @see SceneAccessor#playAudioCue(String, String, double, boolean, double)
     */
    public static class AudioCue {
        /** Absolute time (ms) at which this audio cue fires. */
        private final double timeMs;
        /** Asset path to the audio file. */
        private final String trackPath;
        /** Audio channel name (e.g. "music", "sound"). */
        private final String channel;
        /** Playback volume [0, 1]. */
        private final double volume;
        /** Whether to loop the audio track. */
        private final boolean loop;
        /** Fade-in duration in milliseconds. */
        private final double fadeInMs;

        /**
         * Creates a cue.
         *
         * @param timeMs time in milliseconds; negative becomes 0
         * @param channel audio channel; {@code null} means {@code sound}
         * @param volume limited to 0 through 1
         * @param fadeInMs length of the fade-in in milliseconds; negative becomes 0
         */
        public AudioCue(
            double timeMs,
            String trackPath,
            String channel,
            double volume,
            boolean loop,
            double fadeInMs
        ) {
            this.timeMs = Math.max(0.0, timeMs);
            this.trackPath = trackPath == null ? "" : trackPath.trim();
            this.channel = channel == null ? "sound" : channel.trim();
            this.volume = Scalars.clamp01(volume);
            this.loop = loop;
            this.fadeInMs = Math.max(0.0, fadeInMs);
        }

        /** Returns when the cue fires, in milliseconds from the start. */
        public double getTimeMs() { return timeMs; }
        /** Returns the path of the audio file, or an empty string if there is none. */
        public String getTrackPath() { return trackPath; }
        /** Returns the name of the audio channel. */
        public String getChannel() { return channel; }
        /** Returns the volume, 0 through 1. */
        public double getVolume() { return volume; }
        /** Returns whether the audio repeats. */
        public boolean isLoop() { return loop; }
        /** Returns the length of the fade-in in milliseconds. */
        public double getFadeInMs() { return fadeInMs; }

    }

    /**
     * A single keyframe representing a property value at a specific time.
     *
     * <p>The easing and interpolation mode determine how the value
     * transitions from the previous keyframe to this one. For
     * {@link Easing.Type#CUSTOM}, explicit cubic-bezier parameters
     * are stored in the easing spec.</p>
     */
    public static class Keyframe {
        /** Absolute time (ms) of this keyframe. */
        private final double timeMs;
        /** The property value at this keyframe. */
        private final double value;
        /** Easing spec used for the segment ending at this keyframe. */
        private final EasingSpec easingSpec;
        /** Interpolation mode for the segment ending at this keyframe. */
        private final Easing.Interpolation interpolation;

        /** Creates a keyframe that is reached with a built-in curve. */
        public Keyframe(double timeMs, double value, Easing.Type easing) {
            this(timeMs, value, easing, Easing.Interpolation.TWEEN);
        }

        /** Creates a keyframe with a built-in curve and a kind of interpolation. */
        public Keyframe(double timeMs, double value, Easing.Type easing, Easing.Interpolation interpolation) {
            this(timeMs, value, EasingSpec.of(easing), interpolation);
        }

        /**
         * Creates a keyframe with a built-in curve and its parameters.
         *
         * @param timeMs time in milliseconds from the start
         * @param easingParams parameters of the curve; missing or invalid ones get their defaults
         */
        public Keyframe(
            double timeMs,
            double value,
            Easing.Type easing,
            Easing.Interpolation interpolation,
            double[] easingParams
        ) {
            this(timeMs, value, EasingSpec.of(easing, easingParams), interpolation);
        }

        /**
         * Creates a keyframe. A {@code null} easing means linear, and a {@code null} interpolation means
         * {@link Easing.Interpolation#TWEEN}.
         */
        public Keyframe(
            double timeMs,
            double value,
            EasingSpec easingSpec,
            Easing.Interpolation interpolation
        ) {
            this.timeMs = timeMs;
            this.value = value;
            this.easingSpec = easingSpec != null ? easingSpec : EasingSpec.of(Easing.Type.LINEAR);
            this.interpolation = interpolation != null ? interpolation : Easing.Interpolation.TWEEN;
        }

        /** Returns the time of the keyframe, in milliseconds from the start. */
        public double getTimeMs() { return timeMs; }
        /** Returns the value at the time of the keyframe. */
        public double getValue() { return value; }
        /**
         * Returns the built-in curve type. For a plugin curve this is only a placeholder; use the easing
         * spec.
         */
        public Easing.Type getEasing() { return easingSpec.getType(); }
        /** Returns the curve of the keyframe with its parameters. */
        public EasingSpec getEasingSpec() { return easingSpec; }
        /** Returns how values between keyframes are worked out. */
        public Easing.Interpolation getInterpolation() { return interpolation; }
        /** Returns whether the curve has parameters. */
        public boolean hasEasingParams() { return easingSpec.hasParameters(); }
        /** Returns a copy of the parameters of a built-in curve, or {@code null} if it has none. */
        public double[] getEasingParams() { return easingSpec.getParameters(); }
        /** Returns whether this keyframe uses a custom cubic Bezier curve. */
        public boolean hasBezierParams() {
            return getEasing() == Easing.Type.CUSTOM
                && hasEasingParams()
                && getEasingParams().length == 4;
        }
        /** Returns the four Bezier control values, or {@code null} for any other curve. */
        public double[] getBezierParams() {
            if (!hasBezierParams()) return null;
            return getEasingParams();
        }
    }

    /**
     * A named entity track containing keyframed property channels.
     *
     * <p>Each track is identified by an entity name (or the special
     * {@code "__camera__"} sentinel for camera properties). Property
     * values can be interpolated at any time via
     * {@link #getValueAt(Property, double)}.</p>
     */
    public static class Track {
        /** The scene entity name this track controls. */
        private final String entityName;
        /** Property channels mapped to their ordered keyframe lists. */
        private final Map<Property, List<Keyframe>> keyframes = new LinkedHashMap<>();
        /** Dynamically-registered property channels keyed by string. */
        private final Map<String, List<Keyframe>> customKeyframes = new LinkedHashMap<>();

        /** Creates an empty track for an entity. The name is trimmed. */
        public Track(String entityName) {
            this.entityName = entityName == null ? "" : entityName.trim();
        }

        /** Returns the name of the entity that the track animates, never {@code null}. */
        public String getEntityName() { return entityName; }

        /**
         * Adds a keyframe and keeps the property's keyframes in time order. Does nothing if either argument
         * is {@code null}.
         */
        public void addKeyframe(Property prop, Keyframe kf) {
            if (prop == null || kf == null) return;
            List<Keyframe> list = keyframes.computeIfAbsent(prop, k -> new ArrayList<>());
            list.add(kf);
            list.sort(java.util.Comparator.comparingDouble(Keyframe::getTimeMs));
        }

        /** Returns an unmodifiable view of a property's keyframes in time order; empty if there are none. */
        public List<Keyframe> getKeyframes(Property prop) {
            List<Keyframe> list = keyframes.get(prop);
            return list != null ? Collections.unmodifiableList(list) : Collections.emptyList();
        }

        /**
         * Adds a keyframe for a property that isn't in {@link Property}, in time order. A blank name or
         * {@code null} keyframe is ignored.
         */
        public void addCustomKeyframe(String propertyKey, Keyframe kf) {
            if (propertyKey == null || propertyKey.isBlank() || kf == null) return;
            List<Keyframe> list = customKeyframes.computeIfAbsent(propertyKey.trim(), k -> new ArrayList<>());
            list.add(kf);
            list.sort(java.util.Comparator.comparingDouble(Keyframe::getTimeMs));
        }

        /**
         * Returns an unmodifiable view of a custom property's keyframes in time order; empty if there are
         * none.
         */
        public List<Keyframe> getCustomKeyframes(String propertyKey) {
            if (propertyKey == null || propertyKey.isBlank()) return Collections.emptyList();
            List<Keyframe> list = customKeyframes.get(propertyKey.trim());
            return list != null ? Collections.unmodifiableList(list) : Collections.emptyList();
        }

        /** Returns whether a property has any keyframes. */
        public boolean hasKeyframes(Property prop) {
            List<Keyframe> list = keyframes.get(prop);
            return list != null && !list.isEmpty();
        }

        /** Returns whether a custom property has any keyframes. */
        public boolean hasCustomKeyframes(String propertyKey) {
            if (propertyKey == null || propertyKey.isBlank()) return false;
            List<Keyframe> list = customKeyframes.get(propertyKey.trim());
            return list != null && !list.isEmpty();
        }

        /** Returns a live view of the keyframes by property. The map can't be changed. */
        public Map<Property, List<Keyframe>> getAllKeyframes() {
            return Collections.unmodifiableMap(keyframes);
        }

        /** Returns a live view of the keyframes by custom property. The map can't be changed. */
        public Map<String, List<Keyframe>> getAllCustomKeyframes() {
            return Collections.unmodifiableMap(customKeyframes);
        }

        /**
         * Returns the value of a property at a time. Between two keyframes it follows the curve of the later
         * one, and before the first and after the last it stays at their values.
         *
         * @param timeMs time in milliseconds from the start
         * @return the value; without keyframes 1 for scales, alpha, visibility and zoom, and 0 for others
         */
        public double getValueAt(Property prop, double timeMs) {
            List<Keyframe> list = keyframes.get(prop);
            return interpolateValue(list, timeMs, getDefaultValue(prop));
        }

        /**
         * Returns a custom property's interpolated value at a time, or {@code defaultValue} if it has no
         * keyframes.
         */
        public double getCustomValueAt(String propertyKey, double timeMs, double defaultValue) {
            if (propertyKey == null || propertyKey.isBlank()) return defaultValue;
            List<Keyframe> list = customKeyframes.get(propertyKey.trim());
            return interpolateValue(list, timeMs, defaultValue);
        }

        /** Returns the value of a property that isn't animated. */
        private static double getDefaultValue(Property prop) {
            return switch (prop) {
                case SCALE_X, SCALE_Y, ALPHA, VISIBILITY, CAMERA_ZOOM -> 1.0;
                default -> 0.0;
            };
        }

        /**
         * Calculates the value at a time from keyframes that are in time order. Without keyframes or with a
         * time that isn't a number, it returns the default.
         */
        private static double interpolateValue(List<Keyframe> list, double timeMs, double defaultValue) {
            if (list == null || list.isEmpty()) return defaultValue;
            if (Double.isNaN(timeMs)) return defaultValue;
            if (timeMs <= list.get(0).getTimeMs()) return list.get(0).getValue();
            if (timeMs >= list.get(list.size() - 1).getTimeMs()) return list.get(list.size() - 1).getValue();

            int nextIndex = lowerBound(list, timeMs);
            Keyframe a = list.get(nextIndex - 1);
            Keyframe b = list.get(nextIndex);
            double span = b.getTimeMs() - a.getTimeMs();
            if (span <= 0) return b.getValue();
            double t = (timeMs - a.getTimeMs()) / span;
            double eased = Easing.applyInterpolation(
                b.getEasingSpec(), b.getInterpolation(), t);
            return Easing.lerp(a.getValue(), b.getValue(), eased);
        }

        /**
         * Returns the index of the first keyframe at or after a time, or the number of keyframes if there is
         * none.
         */
        private static int lowerBound(List<Keyframe> list, double timeMs) {
            int low = 0;
            int high = list.size();
            while (low < high) {
                int mid = (low + high) >>> 1;
                if (list.get(mid).getTimeMs() < timeMs) {
                    low = mid + 1;
                } else {
                    high = mid;
                }
            }
            return low;
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    //  Timeline-level fields and accessors
    // ──────────────────────────────────────────────────────────────────────

    /** Human-readable timeline name (used as lookup key in {@link TimelineRegistry}). */
    private final String name;

    /** Length in milliseconds. It isn't adapted to the keyframes. */
    private final double durationMs;

    /** Ordered list of entity/camera tracks. */
    private final List<Track> tracks = new ArrayList<>();

    /** Audio cues scheduled during playback. */
    private final List<AudioCue> audioCues = new ArrayList<>();

    /** Event cues scheduled during playback. */
    private final List<EventCue> eventCues = new ArrayList<>();

    /** Whether the timeline wraps around when it reaches the end. */
    private boolean looping = false;

    /**
     * Creates an empty timeline that doesn't loop.
     *
     * @param name the name under which it is registered and played
     * @param durationMs length in milliseconds
     */
    public TimelineData(String name, double durationMs) {
        this.name = name;
        this.durationMs = durationMs;
    }

    /** @return the timeline name */
    public String getName() { return name; }

    /** @return the total duration in milliseconds */
    public double getDurationMs() { return durationMs; }

    /** @return {@code true} if the timeline loops */
    public boolean isLooping() { return looping; }

    /** Set whether the timeline loops. */
    public void setLooping(boolean looping) { this.looping = looping; }

    /**
     * Adds a track; {@code null} is ignored. Several tracks for the same entity are possible, and
     * {@link #getTrack} finds the first one.
     */
    public void addTrack(Track track) {
        if (track != null) tracks.add(track);
    }

    /** @return an unmodifiable view of all tracks */
    public List<Track> getTracks() { return Collections.unmodifiableList(tracks); }

    /** Adds an audio cue. One without a file is ignored. */
    public void addAudioCue(AudioCue cue) {
        if (cue != null && !cue.getTrackPath().isBlank()) audioCues.add(cue);
    }

    /** @return an unmodifiable view of all audio cues */
    public List<AudioCue> getAudioCues() {
        return Collections.unmodifiableList(audioCues);
    }

    /** Adds an event cue. One without a type is ignored. */
    public void addEventCue(EventCue cue) {
        if (cue != null && !cue.getType().isBlank()) eventCues.add(cue);
    }

    /** @return an unmodifiable view of all event cues */
    public List<EventCue> getEventCues() {
        return Collections.unmodifiableList(eventCues);
    }

    /** Returns the track of an entity, or {@code null}. Case matters, but spaces around the name don't. */
    public Track getTrack(String entityName) {
        String target = entityName == null ? "" : entityName.trim();
        for (Track t : tracks) {
            if (t.getEntityName().equals(target)) return t;
        }
        return null;
    }
}
