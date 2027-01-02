package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.SceneAccessor;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import com.jvn.core.animation.TimelineRunner;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Sprite2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/**
 * Checks for many {@link RandomAnimationProjects} that exported code plays in the game like the project, and that
 * importing it gives the project back. The seeds are fixed, so the test always does the same.
 *
 * <p>A failure names the seed. Fix the cause and add its smallest case to {@link TimelineExportFidelityTest}.
 */
@SuppressWarnings("NullAway")
class TimelineRoundTripPropertyTest {
    /** Enough for each run. After changing the export or import, run this once with 1500, which takes about 3 minutes. */
    private static final int SEEDS = 150;
    /** Number of times at which movements are compared, from the start to the end of the timeline. */
    private static final int SAMPLES = 60;
    /** Times in code are rounded to a thousandth of a millisecond, and a jump can be at either side of it. */
    private static final double ROUNDED_TIME_MS = 0.005;
    /** {@link KeyframeFitter} doesn't divide shorter stretches, so a baked jump takes up to this long. */
    private static final double BAKED_JUMP_MS = 2.1;

    private final List<String> failures = new ArrayList<>();

    @Test
    void gamePlaysWhatTheProjectShows() {
        forEachProject((seed, project) -> comparePlayback(seed, project, CodeExporter.export(project)));
    }

    /** Group blocks and the short form are only another notation. */
    @Test
    void everyFormOfTheCodePlaysTheSame() {
        forEachProject((seed, project) -> {
            String expected = describe(TimelineDataParser.parse("game", CodeExporter.export(project)));
            Map<String, String> forms = new LinkedHashMap<>(editableForms(project));
            forms.put("nested", CodeExporter.export(project, true));
            forms.put("compact", CodeExporter.exportCompact(project));
            forms.forEach((form, code) ->
                compare(seed, form, expected, describe(TimelineDataParser.parse("game", code))));
        });
    }

    @Test
    void importGivesTheProjectBack() {
        forEachProject((seed, project) -> {
            String expected = describe(project);
            editableForms(project).forEach((form, code) -> {
                AnimationProject imported = CodeImporter.importCode("random", code);
                compare(seed, form, expected, describe(imported));
                compare(seed, form + " exported again", code, editableForms(imported).get(form));
            });
        });
    }

    /** Without the comments only the movement is left, with the members of groups moving on their own. */
    @Test
    void importWithoutCommentsKeepsTheMovement() {
        forEachProject((seed, project) -> {
            for (boolean nested : new boolean[] {false, true}) {
                String code = CodeExporter.export(project, nested);
                TimelineData expected = TimelineDataParser.parse("game", code);
                AnimationProject imported = CodeImporter.importCode("random", code);
                TimelineData actual = TimelineDataParser.parse("game", CodeExporter.export(imported, nested));
                compareMovement(seed, expected, actual);
                compare(seed, "cues", String.join("\n", AnimationProjectText.cues(project, false)),
                    String.join("\n", AnimationProjectText.cues(imported, false)));
            }
        });
    }

    /** {@link HandEditedTimeline} must not take code for edited only because an older version wrote it. */
    @Test
    void codeFromOlderVersionsGivesTheProjectBack() {
        forEachProject((seed, project) -> {
            String code = CodeExporter.exportNamed(project, "random");
            String body = CodeExporter.export(project);
            assertTrue(code.endsWith(body));
            for (CodeExporter.Format format : CodeExporter.Format.values()) {
                String older = code.substring(0, code.length() - body.length())
                    + CodeExporter.export(project, false, format);
                compare(seed, format.name(), describe(project), describe(CodeImporter.importCode("random", older)));
            }
        });
    }

    /** Only an opacity that overshoots because of its easing and is baked for a group leads to a warning. */
    @Test
    void diagnosticsAcceptExportedCode() {
        forEachProject((seed, project) -> {
            for (String code : editableForms(project).values()) {
                TimelineDiagnostic.diagnoseDsl(code).stream()
                    .filter(message -> message.severity() != TimelineDiagnostic.Severity.INFO)
                    .filter(message -> !message.description().matches("Alpha .* is out of \\[0,1] range"))
                    .forEach(message -> failures.add("seed " + seed + ": " + message));
            }
        });
    }

    private interface Check {
        void run(long seed, AnimationProject project);
    }

    private void forEachProject(Check check) {
        for (long seed = 0; seed < SEEDS && failures.size() < 5; seed++) {
            check.run(seed, RandomAnimationProjects.create(seed));
        }
        assertTrue(failures.isEmpty(), () -> String.join("\n", failures));
    }

    /** Returns the code that an author saves or pastes into a script, by a name for it. */
    private static Map<String, String> editableForms(AnimationProject project) {
        return Map.of(
            "file", CodeExporter.exportNamed(project, "random", false),
            "file with groups", CodeExporter.exportNamed(project, "random", true),
            "file that blocks", CodeExporter.exportNamed(project, "random", false, true),
            "inline", CodeExporter.exportEditableInline(project, false),
            "inline with groups", CodeExporter.exportEditableInline(project, true));
    }

    private static String describe(AnimationProject project) {
        return String.join("\n", AnimationProjectText.describe(project));
    }

    /** Returns all keyframes and cues of a timeline, in an order that doesn't depend on that of the code. */
    private static String describe(TimelineData timeline) {
        TreeSet<String> lines = new TreeSet<>();
        lines.add(String.format(java.util.Locale.ROOT, "duration %.3f", timeline.getDurationMs()));
        for (TimelineData.Track track : timeline.getTracks()) {
            Map<Object, List<TimelineData.Keyframe>> channels = new LinkedHashMap<>(track.getAllKeyframes());
            channels.putAll(track.getAllCustomKeyframes());
            channels.forEach((property, keyframes) -> {
                StringBuilder line = new StringBuilder(track.getEntityName() + " " + property);
                for (TimelineData.Keyframe keyframe : keyframes) {
                    line.append(String.format(java.util.Locale.ROOT, "; %.3f = %.6f %s %s", keyframe.getTimeMs(),
                        keyframe.getValue(), keyframe.getEasingSpec(), keyframe.getInterpolation()));
                }
                lines.add(line.toString());
            });
        }
        lines.addAll(AnimationProjectText.cues(CodeImporter.fromTimelineData(timeline), false));
        return String.join("\n", lines);
    }

    /** Adds a failure with the first line that differs. */
    private void compare(long seed, String what, String expected, String actual) {
        if (expected.equals(actual)) return;
        String[] before = expected.split("\n");
        String[] after = actual.split("\n");
        int line = 0;
        while (line < before.length && line < after.length && before[line].equals(after[line])) line++;
        failures.add("seed " + seed + ", " + what
            + "\n  expected: " + (line < before.length ? before[line] : "nothing more")
            + "\n  actual:   " + (line < after.length ? after[line] : "nothing more"));
    }

    private void compareMovement(long seed, TimelineData expected, TimelineData actual) {
        for (TimelineData.Track before : expected.getTracks()) {
            TimelineData.Track after = actual.getTrack(before.getEntityName());
            if (after == null) after = new TimelineData.Track(before.getEntityName());
            for (TimelineData.Property property : before.getAllKeyframes().keySet()) {
                String what = before.getEntityName() + " " + property;
                if (!after.hasKeyframes(property)) failures.add("seed " + seed + ", " + what + " is lost");
                TimelineData.Track imported = after;
                compareCurves(seed, what, expected.getDurationMs(), time -> before.getValueAt(property, time),
                    time -> imported.getValueAt(property, time));
            }
            for (String key : before.getAllCustomKeyframes().keySet()) {
                String what = before.getEntityName() + " " + key;
                if (!after.hasCustomKeyframes(key)) failures.add("seed " + seed + ", " + what + " is lost");
                TimelineData.Track imported = after;
                compareCurves(seed, what, expected.getDurationMs(), time -> before.getCustomValueAt(key, time, 0),
                    time -> imported.getCustomValueAt(key, time, 0));
            }
        }
    }

    private void compareCurves(
            long seed, String what, double duration, DoubleUnaryOperator expected, DoubleUnaryOperator actual) {
        for (int i = 0; i <= SAMPLES; i++) {
            double time = duration * i / SAMPLES;
            if (!expectValue(seed, what, time, actual.applyAsDouble(time), expected, 0.0025, ROUNDED_TIME_MS, List.of())) {
                return;
            }
        }
    }

    /** Plays the code in a scene like the one of the project and compares every property of every entity. */
    private void comparePlayback(long seed, AnimationProject project, String code) {
        Game game = new Game(project, TimelineDataParser.parse("game", code));
        List<Double> keyTimes = new ArrayList<>();
        project.getTracks().forEach(track -> addTimes(keyTimes, track));
        project.getGroups().forEach(group -> addTimes(keyTimes, group.getGroupTrack()));
        for (int i = 0; i <= SAMPLES; i++) {
            double time = project.getTotalDurationMs() * i / SAMPLES;
            game.runner.applyFrame(time);
            for (EntityTrack track : project.getTracks()) {
                String name = track.getEntityName();
                boolean baked = track.hasParent() || project.getConstraint(name) != null;
                for (Map.Entry<PropertyType, Double> value : game.values(track).entrySet()) {
                    PropertyType property = value.getKey();
                    // The pivot is moved to an orbit anchor instead of the position.
                    if (project.hasOrbitAnchor(name) && (PivotOffsets.pivotOf(property) != null
                            || property == PropertyType.PIVOT_X || property == PropertyType.PIVOT_Y)) continue;
                    boolean fitted = baked || PivotOffsets.applies(track, property);
                    boolean same = expectValue(seed, name + " " + property, time, value.getValue(),
                        moment -> expected(project, track, property, moment), tolerance(track, property, fitted),
                        fitted ? BAKED_JUMP_MS : ROUNDED_TIME_MS, keyTimes);
                    if (!same) return;
                }
                for (String key : track.getAnimatedCustomProperties()) {
                    boolean same = expectValue(seed, name + " " + key, time, game.custom(name, key),
                        moment -> track.getCustomValueAt(key, moment, 0), 0.005, ROUNDED_TIME_MS, keyTimes);
                    if (!same) return;
                }
            }
        }
    }

    private static void addTimes(List<Double> times, EntityTrack track) {
        for (PropertyType property : track.getAnimatedProperties()) {
            track.getKeyframes(property).forEach(keyframe -> times.add(keyframe.getTimeMs()));
        }
    }

    /** Returns the value that the preview shows, with positions relative to the entity's place like in the game. */
    private static double expected(AnimationProject project, EntityTrack track, PropertyType property, double time) {
        if (!property.isEntityProperty() || property.isTimelineCustomProperty()) return track.getValueAt(property, time);
        String name = track.getEntityName();
        double value = project.computeEffectiveEntityTransform(name, time).value(property);
        AnimationProject.SceneEntitySnapshot snapshot = project.getSceneEntitySnapshot(name);
        return switch (property) {
            case X, Y -> snapshot == null ? value : value - PivotOffsets.at(project, name, property, time)
                - (property == PropertyType.X ? snapshot.runtimeBaseX() : snapshot.runtimeBaseY());
            case PIVOT_X, PIVOT_Y -> AnimationProject.clamp01(value);
            case VISIBILITY -> value >= 0.5 ? 1 : 0;
            default -> value;
        };
    }

    /**
     * Returns the largest difference that is allowed. Code has six decimals and leaves out changes up to 0.001, and
     * the parameters of its easings have four decimals. Fitted movements can be a bit further off.
     */
    private static double tolerance(EntityTrack track, PropertyType property, boolean fitted) {
        double largest = track.getKeyframes(property).stream().mapToDouble(key -> Math.abs(key.getValue())).max().orElse(0);
        double exact = 0.0025 + largest * 0.0003;
        if (!fitted) return exact;
        return exact + switch (property) {
            case X, Y -> 2 * PivotOffsets.POSITION_TOLERANCE;
            case ROTATION -> 0.1;
            case Z -> 0.01;
            default -> 0.01;
        };
    }

    /**
     * Adds a failure if a value isn't within the range of the expected curve around a time. At a jump, the values of
     * both sides are right.
     *
     * @param window how far around the time to look
     * @param keyTimes times at which the curve can have a value for only a moment
     * @return whether the value is right
     */
    private boolean expectValue(long seed, String what, double time, double actual, DoubleUnaryOperator expected,
            double tolerance, double window, List<Double> keyTimes) {
        double exact = expected.applyAsDouble(time);
        if (Math.abs(actual - exact) <= tolerance) return true;
        double low = exact;
        double high = exact;
        List<Double> moments = new ArrayList<>();
        for (int i = -10; i <= 10; i++) moments.add(Math.max(0, time + window * i / 10));
        keyTimes.stream().filter(keyTime -> Math.abs(keyTime - time) <= window).forEach(moments::add);
        for (double moment : moments) {
            double value = expected.applyAsDouble(moment);
            low = Math.min(low, value);
            high = Math.max(high, value);
        }
        if (actual >= low - tolerance && actual <= high + tolerance) return true;
        failures.add("seed " + seed + ", " + what + " at " + time + " ms: expected " + exact + ", actual " + actual);
        return false;
    }

    /**
     * The game's side: a scene of its own that the exported timeline moves. Entities are at first like in the project's
     * scene. Where the project doesn't know the scene, every property with keyframes has an unusual value, so that
     * the code has to set it.
     */
    private static final class Game implements SceneAccessor {
        private static final double UNUSUAL = 0.345;

        private final Map<String, Entity2D> entities = new HashMap<>();
        private final Map<String, Double> custom = new HashMap<>();
        private final TimelineRunner runner;

        Game(AnimationProject project, TimelineData timeline) {
            for (EntityTrack track : project.getTracks()) entities.put(track.getEntityName(), sprite(project, track));
            runner = new TimelineRunner(timeline, this);
        }

        private static Sprite2D sprite(AnimationProject project, EntityTrack track) {
            String name = track.getEntityName();
            Map<PropertyType, Double> start = new HashMap<>();
            for (PropertyType property : PropertyType.values()) {
                Double resting = RestingValues.inCode(project, name, property);
                boolean unknown = resting == null && track.hasKeyframes(property);
                start.put(property, unknown ? UNUSUAL : resting == null ? property.getDefaultValue() : resting);
            }
            Sprite2D sprite = new Sprite2D("hero.png", 100, 200);
            sprite.setPosition(start.get(PropertyType.X), start.get(PropertyType.Y));
            sprite.setZ(start.get(PropertyType.Z));
            sprite.setOrigin(start.get(PropertyType.PIVOT_X), start.get(PropertyType.PIVOT_Y));
            sprite.setRotationDeg(start.get(PropertyType.ROTATION));
            sprite.setScale(start.get(PropertyType.SCALE_X), start.get(PropertyType.SCALE_Y));
            sprite.setAlpha(start.get(PropertyType.ALPHA));
            sprite.setVisible(start.get(PropertyType.VISIBILITY) >= 0.5);
            return sprite;
        }

        /** Returns the current values of an entity, and of the camera and special properties if the track has them. */
        Map<PropertyType, Double> values(EntityTrack track) {
            Map<PropertyType, Double> values = new LinkedHashMap<>();
            for (PropertyType property : track.getAnimatedProperties()) {
                if (property.isCameraProperty()) {
                    String key = property.isTimelineCustomProperty() ? property.getTimelineCustomKey() : property.name();
                    values.put(property, custom(TimelinePanel.RUNTIME_CAMERA_TARGET, key));
                } else if (property.isTimelineCustomProperty()) {
                    values.put(property, custom(track.getEntityName(), property.getTimelineCustomKey()));
                }
            }
            if (TimelinePanel.RUNTIME_CAMERA_TARGET.equals(track.getEntityName())) return values;
            Sprite2D sprite = (Sprite2D) entities.get(track.getEntityName());
            values.put(PropertyType.X, sprite.getX());
            values.put(PropertyType.Y, sprite.getY());
            values.put(PropertyType.Z, sprite.getZ());
            values.put(PropertyType.PIVOT_X, sprite.getOriginX());
            values.put(PropertyType.PIVOT_Y, sprite.getOriginY());
            values.put(PropertyType.ROTATION, sprite.getRotationDeg());
            values.put(PropertyType.SCALE_X, sprite.getScaleX());
            values.put(PropertyType.SCALE_Y, sprite.getScaleY());
            values.put(PropertyType.ALPHA, sprite.getAlpha());
            values.put(PropertyType.VISIBILITY, sprite.isVisible() ? 1.0 : 0.0);
            return values;
        }

        /** Returns a custom property, or an unusual value if the timeline has never set it. */
        double custom(String target, String key) {
            return custom.getOrDefault(target + " " + key, UNUSUAL);
        }

        @Override
        public Entity2D findEntity(String name) {
            return entities.get(name);
        }

        @Override
        public void setCameraX(double x) {
            applyCustomProperty(TimelinePanel.RUNTIME_CAMERA_TARGET, PropertyType.CAMERA_X.name(), x);
        }

        @Override
        public void setCameraY(double y) {
            applyCustomProperty(TimelinePanel.RUNTIME_CAMERA_TARGET, PropertyType.CAMERA_Y.name(), y);
        }

        @Override
        public void setCameraZoom(double zoom) {
            applyCustomProperty(TimelinePanel.RUNTIME_CAMERA_TARGET, PropertyType.CAMERA_ZOOM.name(), zoom);
        }

        @Override
        public void applyCustomProperty(String target, String propertyKey, double value) {
            custom.put(target + " " + propertyKey, value);
        }
    }
}
