package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.text.TextValues;

/**
 * A reusable piece of animation: the keyframes of a part of a track, with times counted from the start of the
 * clip. It can be added to another entity or group at any time and stretched while doing so.
 *
 * <p>A clip holds built-in properties only; custom properties of a track are left out. It knows nothing about
 * the entity it came from, so its values are used as they are, for example as positions on the stage.
 *
 * <p>Clips are saved as text files with a {@code key=value} pair on each line, see {@link #serialize}.
 * {@link AnimationClipLibrary} manages the files of a project.
 */
public class AnimationClip {
    private String name;
    /** Length of the captured part of the timeline. It can be longer than the time of the last keyframe. */
    private double durationMs;
    private final Map<PropertyType, List<ClipKeyframe>> channels = new LinkedHashMap<>();

    /** A keyframe of a clip, with its time counted from the start of the clip. It can't be changed. */
    public static class ClipKeyframe {
        private final double offsetMs;
        private final double value;
        private final EasingSpec easingSpec;
        private final Easing.Interpolation interpolation;

        /** Creates a keyframe with an easing and its default parameters. */
        public ClipKeyframe(double offsetMs, double value, Easing.Type easing) {
            this(offsetMs, value, easing, Easing.Interpolation.TWEEN, null);
        }

        /**
         * Creates a keyframe from the separate parts of its easing.
         *
         * @param offsetMs time since the start of the clip in milliseconds
         * @param value value of the property
         * @param easing type of the easing on the way to this keyframe
         * @param interpolation how the value changes on the way; {@code null} for {@code TWEEN}
         * @param easingParams parameters of the easing; {@code null} for its defaults
         */
        public ClipKeyframe(
            double offsetMs,
            double value,
            Easing.Type easing,
            Easing.Interpolation interpolation,
            double[] easingParams
        ) {
            this(offsetMs, value, EasingSpec.of(easing, easingParams), interpolation);
        }

        /**
         * Creates a keyframe. A {@code null} easing is linear, and a {@code null} interpolation is
         * {@code TWEEN}.
         */
        public ClipKeyframe(
            double offsetMs,
            double value,
            EasingSpec easingSpec,
            Easing.Interpolation interpolation
        ) {
            this.offsetMs = offsetMs;
            this.value = value;
            this.easingSpec = easingSpec != null ? easingSpec : EasingSpec.of(Easing.Type.LINEAR);
            this.interpolation = interpolation != null ? interpolation : Easing.Interpolation.TWEEN;
        }

        /** Returns the time since the start of the clip in milliseconds. */
        public double getOffsetMs() { return offsetMs; }
        /** Returns the property's value. */
        public double getValue() { return value; }
        /**
         * Returns the type of the easing without its parameters. It is {@code LINEAR} for an easing from a
         * plugin.
         */
        public Easing.Type getEasing() { return easingSpec.getType(); }
        /** Returns the easing with its parameters, never {@code null}. */
        public EasingSpec getEasingSpec() { return easingSpec; }
        /** Returns how the value changes on the way to this keyframe. */
        public Easing.Interpolation getInterpolation() { return interpolation; }
        /** Returns whether the easing is a cubic Bézier curve with its four numbers. */
        public boolean hasBezierParams() {
            return getEasing() == Easing.Type.CUSTOM
                && easingSpec.hasParameters()
                && easingSpec.getParameters().length == 4;
        }
        /**
         * Returns the control points of a cubic Bézier easing as x1, y1, x2 and y2, or {@code null} for any
         * other easing.
         */
        public double[] getBezierParams() {
            if (!hasBezierParams()) return null;
            return easingSpec.getParameters();
        }
    }

    /** Creates an empty clip of length 0. A {@code null} name becomes "Untitled Clip". */
    public AnimationClip(String name) {
        this.name = name != null ? name : "Untitled Clip";
        this.durationMs = 0;
    }

    /** Returns the name shown to the user, never {@code null}. */
    public String getName() { return name; }
    /** Sets the name; {@code null} becomes "Untitled Clip". The clip's file isn't renamed. */
    public void setName(String name) { this.name = name != null ? name : "Untitled Clip"; }
    /** Returns the length of the clip in milliseconds. */
    public double getDurationMs() { return durationMs; }

    /**
     * Returns an unmodifiable view of the keyframes by property. Properties without keyframes are missing. The
     * lists themselves aren't protected and must not be changed.
     */
    public Map<PropertyType, List<ClipKeyframe>> getChannels() {
        return Collections.unmodifiableMap(channels);
    }

    /** Returns the number of keyframes of all properties together. */
    public int getKeyframeCount() {
        int total = 0;
        for (List<ClipKeyframe> keyframes : channels.values()) {
            total += keyframes.size();
        }
        return total;
    }

    /**
     * Replaces the contents of the clip by the keyframes of a part of a track. Keyframes up to half a
     * millisecond outside of the range are included, so that rounded times aren't missed.
     *
     * @param track the source track, which isn't changed
     * @param startMs start of the range in milliseconds; it becomes time 0 of the clip
     * @param endMs end of the range in milliseconds
     */
    public void captureFromTrack(EntityTrack track, double startMs, double endMs) {
        channels.clear();
        this.durationMs = Math.max(0, endMs - startMs);
        for (PropertyType prop : PropertyType.values()) {
            List<Keyframe> src = track.getKeyframes(prop);
            if (src.isEmpty()) continue;
            List<ClipKeyframe> clipKfs = new ArrayList<>();
            for (Keyframe kf : src) {
                if (kf.getTimeMs() >= startMs - 0.5 && kf.getTimeMs() <= endMs + 0.5) {
                    clipKfs.add(new ClipKeyframe(
                        kf.getTimeMs() - startMs,
                        kf.getValue(),
                        kf.getEasingSpec(),
                        kf.getInterpolation()));
                }
            }
            if (!clipKfs.isEmpty()) {
                channels.put(prop, clipKfs);
            }
        }
    }

    /**
     * Adds the clip's keyframes to a track. Where the track already has a keyframe at the same time, that one
     * gets the clip's value but keeps its own easing, see {@link EntityTrack#upsertKeyframe}. This bypasses the
     * command history.
     *
     * @param target the track to add keyframes to
     * @param insertTimeMs time in milliseconds at which the clip starts
     * @param durationScale 1 for the original speed, 2 for twice the duration; at least 0.01
     */
    public void applyToTrack(EntityTrack target, double insertTimeMs, double durationScale) {
        double scale = Math.max(0.01, durationScale);
        for (Map.Entry<PropertyType, List<ClipKeyframe>> entry : channels.entrySet()) {
            PropertyType prop = entry.getKey();
            for (ClipKeyframe ckf : entry.getValue()) {
                double time = insertTimeMs + ckf.getOffsetMs() * scale;
                Keyframe kf = new Keyframe(time, ckf.getValue(), ckf.getEasingSpec(), ckf.getInterpolation());
                target.addKeyframe(prop, kf);
            }
        }
    }

    /**
     * Returns a copy that runs backwards and has "_reversed" added to its name, for example to use an entrance
     * as an exit. This clip isn't changed.
     *
     * <p>The destination key owns each segment's curve. Move it to the other end of the segment
     * and reflect its easing about (0.5, 0.5). Springs and plugin easings have no general reverse
     * representation and retain their original shape on the reversed segment.
     */
    public AnimationClip reversed() {
        AnimationClip reversed = new AnimationClip(name + "_reversed");
        reversed.durationMs = durationMs;
        for (var entry : channels.entrySet()) {
            List<ClipKeyframe> source = new ArrayList<>(entry.getValue());
            source.sort(Comparator.comparingDouble(ClipKeyframe::getOffsetMs));
            List<ClipKeyframe> mirrored = new ArrayList<>(source.size());
            for (int i = source.size() - 1; i >= 0; i--) {
                ClipKeyframe key = source.get(i);
                // The first key has no incoming segment. Keep its metadata for a second reversal.
                boolean first = mirrored.isEmpty();
                ClipKeyframe incoming = source.get(first ? 0 : i + 1);
                mirrored.add(new ClipKeyframe(
                    Math.max(0.0, durationMs - key.getOffsetMs()),
                    key.getValue(),
                    first ? incoming.getEasingSpec() : reverseCurve(incoming.getEasingSpec()),
                    first ? incoming.getInterpolation() : switch (incoming.getInterpolation()) {
                        case HOLD -> Easing.Interpolation.STEP;
                        case STEP -> Easing.Interpolation.HOLD;
                        case TWEEN -> Easing.Interpolation.TWEEN;
                    }));
            }
            reversed.channels.put(entry.getKey(), mirrored);
        }
        return reversed;
    }

    private static EasingSpec reverseCurve(EasingSpec spec) {
        Easing.Type type = spec.getType();
        if (type == Easing.Type.UI_SOFT_IN) return reverseCurve(Easing.namedCurveSpec(type));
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

    // ---- Serialization ----

    /**
     * Writes the clip as text. Each line is a {@code key=value} pair: {@code clip.name},
     * {@code clip.durationMs}, and for each property {@code clip.channel.<property>.count} and the numbered
     * keyframes with {@code offset}, {@code value}, {@code easing}, {@code interp} and, if the easing has any,
     * {@code params}. Numbers have a decimal point and up to four decimals.
     */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append("clip.name=").append(name).append("\n");
        sb.append("clip.durationMs=").append(formatNum(durationMs)).append("\n");
        for (Map.Entry<PropertyType, List<ClipKeyframe>> entry : channels.entrySet()) {
            String propKey = entry.getKey().getCode();
            List<ClipKeyframe> kfs = entry.getValue();
            sb.append("clip.channel.").append(propKey).append(".count=").append(kfs.size()).append("\n");
            for (int i = 0; i < kfs.size(); i++) {
                ClipKeyframe ckf = kfs.get(i);
                String prefix = "clip.channel." + propKey + "." + i;
                sb.append(prefix).append(".offset=").append(formatNum(ckf.getOffsetMs())).append("\n");
                sb.append(prefix).append(".value=").append(formatNum(ckf.getValue())).append("\n");
                sb.append(prefix).append(".easing=").append(ckf.getEasingSpec().toDslString()).append("\n");
                sb.append(prefix).append(".interp=").append(ckf.getInterpolation().name().toLowerCase(Locale.ROOT)).append("\n");
                // Plugin parameters are named and already included in the DSL string.
                double[] params = ckf.getEasingSpec().getParameters();
                if (params != null && params.length > 0) {
                    sb.append(prefix).append(".params=");
                    for (int p = 0; p < params.length; p++) {
                        if (p > 0) sb.append(",");
                        sb.append(formatNum(params[p]));
                    }
                    sb.append("\n");
                }
            }
        }
        return sb.toString();
    }

    /**
     * Reads a clip from the text written by {@link #serialize}. It never fails: missing or malformed numbers
     * become 0, unknown easings linear, and unknown keys are ignored. Files with the older {@code bezier} key
     * and with decimal commas are understood as well.
     *
     * @param text text of a clip file
     * @return the clip; an empty one named "Empty" for blank text
     */
    public static AnimationClip deserialize(String text) {
        if (text == null || text.isBlank()) return new AnimationClip("Empty");
        Map<String, String> props = new LinkedHashMap<>();
        for (String line : text.split("\\r?\\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                props.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
        AnimationClip clip = new AnimationClip(props.getOrDefault("clip.name", "Untitled"));
        clip.durationMs = parseNumber(props.get("clip.durationMs"));

        for (PropertyType pt : PropertyType.values()) {
            String countKey = "clip.channel." + pt.getCode() + ".count";
            int count = parseInt(props.get(countKey), 0);
            if (count <= 0) continue;
            List<ClipKeyframe> kfs = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String prefix = "clip.channel." + pt.getCode() + "." + i;
                double offset = parseNumber(props.get(prefix + ".offset"));
                double value = parseNumber(props.get(prefix + ".value"));
                EasingSpec easingSpec = parseEasingSpec(
                    props.get(prefix + ".easing"),
                    props.get(prefix + ".params"),
                    props.get(prefix + ".bezier"));
                Easing.Interpolation interpolation = parseInterpolation(props.get(prefix + ".interp"));
                kfs.add(new ClipKeyframe(offset, value, easingSpec, interpolation));
            }
            clip.channels.put(pt, kfs);
        }
        return clip;
    }

    /**
     * Saves the clip as a text file and creates the folders above it. An interrupted save keeps the old file.
     *
     * @throws IOException if the folder or file can't be written
     */
    public void saveTo(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        EditorFiles.write(path, serialize());
    }

    /**
     * Loads a clip from a file, see {@link #deserialize}.
     *
     * @throws IOException if the file can't be read or isn't UTF-8
     */
    public static AnimationClip loadFrom(Path path) throws IOException {
        return deserialize(Files.readString(path));
    }

    /**
     * Formats a number independently of the computer's locale, without decimals if it is almost whole and
     * otherwise with up to four and no trailing zeros.
     */
    private static String formatNum(double v) {
        if (Math.abs(v - Math.round(v)) < 0.0001) return Long.toString(Math.round(v));
        return String.format(Locale.ROOT, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /**
     * Reads a number, or 0 if it is missing or malformed. Older versions wrote a decimal comma on some
     * computers.
     */
    private static double parseNumber(String text) {
        return TextValues.parseDouble(text == null ? null : text.replace(',', '.'), 0);
    }

    /** Reads a whole number, or returns the default if it is missing or malformed. */
    private static int parseInt(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }

    /**
     * Reads the easing of a keyframe from the forms that clip files have had. Parameters inside the easing
     * text, as in {@code spring(...)}, win over those of the separate keys.
     *
     * @param easingValue the {@code easing} key; may be missing
     * @param paramsValue the {@code params} key with numbers separated by commas; may be missing
     * @param bezierValue the {@code bezier} key of older files; may be missing
     * @return the easing; linear if nothing can be read
     */
    private static EasingSpec parseEasingSpec(String easingValue, String paramsValue, String bezierValue) {
        if ((easingValue == null || easingValue.isBlank()) && bezierValue != null && !bezierValue.isBlank()) {
            return EasingSpec.of(Easing.Type.CUSTOM, parseParams(bezierValue));
        }
        EasingSpec parsed = EasingSpec.tryParse(easingValue);
        if (parsed != null && parsed.hasParameters()) return parsed;
        if (parsed != null && !parsed.hasParameters() && paramsValue != null && !paramsValue.isBlank()) {
            return EasingSpec.of(parsed.getType(), parseParams(paramsValue));
        }
        if (parsed != null && parsed.getType() == Easing.Type.CUSTOM && bezierValue != null && !bezierValue.isBlank()) {
            return EasingSpec.of(Easing.Type.CUSTOM, parseParams(bezierValue));
        }
        if (parsed != null) return parsed;
        double[] legacyBezier = parseParams(bezierValue);
        if (legacyBezier != null && legacyBezier.length == 4) {
            return EasingSpec.of(Easing.Type.CUSTOM, legacyBezier);
        }
        return EasingSpec.of(Easing.Type.LINEAR);
    }

    /** Reads an interpolation in any case, or returns {@code TWEEN} if it is missing or unknown. */
    private static Easing.Interpolation parseInterpolation(String s) {
        if (s == null || s.isBlank()) return Easing.Interpolation.TWEEN;
        try {
            return Easing.Interpolation.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return Easing.Interpolation.TWEEN;
        }
    }

    /** Reads numbers separated by commas, or returns {@code null} if there are none or any of them is malformed. */
    private static double[] parseParams(String s) {
        if (s == null || s.isBlank()) return null;
        String[] parts = s.split(",");
        if (parts.length == 0) return null;
        try {
            double[] values = new double[parts.length];
            for (int i = 0; i < parts.length; i++) {
                values[i] = Double.parseDouble(parts[i].trim());
            }
            return values;
        } catch (Exception e) {
            return null;
        }
    }
}
