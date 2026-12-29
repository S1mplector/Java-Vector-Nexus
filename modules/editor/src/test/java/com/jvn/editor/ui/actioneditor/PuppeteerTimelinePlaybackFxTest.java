package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.SceneAccessor;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import com.jvn.core.animation.TimelineRunner;
import com.jvn.core.graphics.Camera2D;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Plays the same keyframes in Puppeteer's preview and, through the exported code, in the game's
 * {@link TimelineRunner}, and compares every value of every entity. {@link PuppeteerStoryPictureFxTest} compares what
 * a story then draws from such values.
 */
@ExtendWith(FxToolkitExtension.class)
@SuppressWarnings("NullAway")
class PuppeteerTimelinePlaybackFxTest {
    private static final int DURATION_MS = 1000;
    private static final int STEP_MS = 25;
    private static final double TOLERANCE = 0.01;

    /** Properties whose exported value is the same in every kind of scene, with a start and an end value. */
    private static final Map<PropertyType, double[]> PROPERTIES = Map.ofEntries(
        Map.entry(PropertyType.X, new double[] {120, 520}),
        Map.entry(PropertyType.Y, new double[] {90, 410}),
        Map.entry(PropertyType.Z, new double[] {1, 9}),
        Map.entry(PropertyType.ROTATION, new double[] {-30, 90}),
        Map.entry(PropertyType.SCALE_X, new double[] {0.5, 2}),
        Map.entry(PropertyType.SCALE_Y, new double[] {2, 0.5}),
        Map.entry(PropertyType.MIRROR_X, new double[] {0.1, 0.9}),
        Map.entry(PropertyType.ALPHA, new double[] {0.1, 0.9}),
        Map.entry(PropertyType.MATRIX_MXX, new double[] {0.5, 2}),
        Map.entry(PropertyType.MATRIX_MXY, new double[] {0.1, 0.6}),
        Map.entry(PropertyType.MATRIX_MYX, new double[] {0.1, 0.6}),
        Map.entry(PropertyType.MATRIX_MYY, new double[] {0.5, 2}),
        Map.entry(PropertyType.MATRIX_TX, new double[] {5, 50}),
        Map.entry(PropertyType.MATRIX_TY, new double[] {5, 50}),
        Map.entry(PropertyType.BLUR, new double[] {2, 20}),
        Map.entry(PropertyType.BRIGHTNESS, new double[] {0.5, 2}));

    private static final List<PropertyType> GROUP_PROPERTIES = List.of(PropertyType.X, PropertyType.Y, PropertyType.Z,
        PropertyType.ROTATION, PropertyType.SCALE_X, PropertyType.SCALE_Y, PropertyType.ALPHA);

    @Test
    void everyPropertyWithEveryArrangementOfKeyframes() throws Exception {
        assertSamePlayback(project -> PROPERTIES.forEach((property, range) -> {
            double from = range[0];
            double to = range[1];
            key(track(project, property + "_whole"), property, 0, from, 1000, to);
            key(track(project, property + "_middle"), property, 300, from, 700, to);
            key(track(project, property + "_one_at_start"), property, 0, to);
            key(track(project, property + "_one_later"), property, 500, to);
            key(track(project, property + "_uneven"), property, 100, to, 450.5, from, 900, to);
        }));
    }

    @Test
    void everyEasingAndInterpolation() throws Exception {
        assertSamePlayback(project -> {
            for (Easing.Type easing : Easing.Type.values()) {
                for (Easing.Interpolation interpolation : Easing.Interpolation.values()) {
                    for (PropertyType property : List.of(PropertyType.X, PropertyType.ALPHA, PropertyType.BLUR)) {
                        double[] range = PROPERTIES.get(property);
                        EntityTrack track = track(project, easing + "_" + interpolation + "_" + property);
                        double[] times = {0, 400, 1000};
                        for (int i = 0; i < times.length; i++) {
                            track.upsertKeyframe(property, new Keyframe(times[i], range[i % 2], easing, interpolation));
                        }
                    }
                }
            }
        });
    }

    @Test
    void axesWithDifferentTimesAndEasings() throws Exception {
        assertSamePlayback(project -> {
            EntityTrack track = track(project, "hero");
            key(track, PropertyType.X, 0, 100, 600, 500);
            track.upsertKeyframe(PropertyType.Y, new Keyframe(200, 50));
            track.upsertKeyframe(PropertyType.Y, new Keyframe(1000, 300, Easing.Type.EASE_IN_OUT_CUBIC));
            key(track, PropertyType.SCALE_X, 0, 1, 1000, 2);
            key(track, PropertyType.MIRROR_X, 200, 0, 800, 1);
        });
    }

    @Test
    void cutsOfVisibility() throws Exception {
        assertSamePlayback(project -> {
            for (Easing.Interpolation cut : List.of(Easing.Interpolation.HOLD, Easing.Interpolation.STEP)) {
                EntityTrack track = track(project, "hero_" + cut);
                double[] values = {1, 0, 1};
                for (int i = 0; i < values.length; i++) {
                    track.upsertKeyframe(PropertyType.VISIBILITY,
                        new Keyframe(i * 400, values[i], Easing.Type.LINEAR, cut));
                }
            }
        });
    }

    @Test
    void theCamera() throws Exception {
        assertSamePlayback(project -> {
            EntityTrack camera = project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
            key(camera, PropertyType.CAMERA_X, 0, 10, 1000, 200);
            key(camera, PropertyType.CAMERA_Y, 300, 20, 700, 90);
            camera.upsertKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(0, 0.5));
            camera.upsertKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(800, 2, Easing.Type.EASE_OUT_BACK));
            key(camera, PropertyType.CAMERA_DOF_FOCUS, 0, 1, 1000, 5);
            key(camera, PropertyType.CAMERA_DOF_STRENGTH, 0, 1, 1000, 3);
            key(camera, PropertyType.CAMERA_DOF_MAX_BLUR, 0, 2, 1000, 12);
        });
    }

    @Test
    void groupsMoveTheirMembers() throws Exception {
        for (PropertyType property : GROUP_PROPERTIES) {
            assertSamePlayback("group " + property, project -> moveGroup(project, property));
        }
    }

    /**
     * Known difference: the export takes one easing for each stretch between keyframes, so it is only roughly right
     * while a group and its member both move with different easings. Once this is fixed, expect no difference here.
     */
    @Test
    void groupAndMemberMovingWithDifferentEasingsStillDiffer() throws Exception {
        for (PropertyType property : List.of(PropertyType.X, PropertyType.Y, PropertyType.ALPHA)) {
            Map<String, Difference> differences = play(project -> {
                moveGroup(project, property);
                double[] range = PROPERTIES.get(property);
                key(project.getTrack("hero"), property, 0, range[1], 500, range[0]);
            });
            assertEquals(Set.of("hero " + property), differences.keySet());
        }
    }

    /**
     * Known difference: the preview switches halfway to the next keyframe, and the game at that keyframe. Puppeteer
     * warns about such keyframes. Once this is fixed, move the case to {@link #cutsOfVisibility}.
     */
    @Test
    void tweenedVisibilityStillDiffers() throws Exception {
        Map<String, Difference> differences = play(
            project -> key(track(project, "hero"), PropertyType.VISIBILITY, 0, 1, 1000, 0));
        assertEquals(Set.of("hero VISIBILITY"), differences.keySet());
    }

    /** Puts {@code hero} in a group whose property changes with an easing. */
    private static void moveGroup(AnimationProject project, PropertyType property) {
        track(project, "hero");
        project.getOrCreateGroup("rig");
        project.addEntityToGroup("hero", "rig");
        double[] range = PROPERTIES.get(property);
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        group.upsertKeyframe(property, new Keyframe(0, range[0]));
        group.upsertKeyframe(property, new Keyframe(1000, range[1], Easing.Type.EASE_IN_OUT_CUBIC));
    }

    private static EntityTrack track(AnimationProject project, String entity) {
        return project.getOrCreateTrack(entity);
    }

    /** Adds linear keyframes, given as pairs of a time and a value. */
    private static void key(EntityTrack track, PropertyType property, double... timesAndValues) {
        for (int i = 0; i < timesAndValues.length; i += 2) {
            track.upsertKeyframe(property, new Keyframe(timesAndValues[i], timesAndValues[i + 1]));
        }
    }

    private static void assertSamePlayback(Consumer<AnimationProject> edit) throws Exception {
        assertSamePlayback("", edit);
    }

    private static void assertSamePlayback(String description, Consumer<AnimationProject> edit) throws Exception {
        List<String> lines = new ArrayList<>();
        play(edit).forEach((name, difference) -> lines.add(name + ": " + difference));
        assertTrue(lines.isEmpty(), description + "\n" + String.join("\n", lines));
    }

    /** Plays the edited project on both sides and returns the largest difference of each value that differs. */
    private static Map<String, Difference> play(Consumer<AnimationProject> edit) throws Exception {
        return FxToolkit.runFx(() -> {
            AnimationProject named = new AnimationProject();
            edit.accept(named);
            JesScene2D scene = new JesScene2D();
            for (EntityTrack track : named.getTracks()) {
                if (!TimelinePanel.RUNTIME_CAMERA_TARGET.equals(track.getEntityName())) {
                    scene.registerEntity(track.getEntityName(), sprite());
                }
            }
            var window = new PuppeteerWindow();
            try {
                window.setScene(scene);
                window.project.setTotalDurationMs(DURATION_MS);
                edit.accept(window.project);
                window.project.setSceneEntitySnapshots(List.of());
                TimelineData exported = TimelineDataParser.parse("test", CodeExporter.export(window.project));
                return compare(window, scene, new Game(scene.names(), exported));
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
        });
    }

    private static Map<String, Difference> compare(PuppeteerWindow window, JesScene2D scene, Game game) {
        Camera2D previewCamera = window.animationPreview.getCamera();
        Map<String, Difference> differences = new LinkedHashMap<>();
        for (int time = 0; time <= DURATION_MS; time += STEP_MS) {
            game.runner.update(time == 0 ? 0 : STEP_MS);
            window.project.setPlayheadMs(time);
            window.updatePreview();
            Map<String, Double> expected = values(game.entities, game.camera);
            Map<String, Entity2D> previewed = new LinkedHashMap<>();
            for (String name : scene.names()) previewed.put(name, scene.find(name));
            Map<String, Double> actual = values(previewed, previewCamera);
            assertEquals(expected.keySet(), actual.keySet());
            for (String name : expected.keySet()) {
                var difference = new Difference(time, expected.get(name), actual.get(name));
                if (difference.size() > TOLERANCE) {
                    differences.merge(name, difference, (a, b) -> a.size() >= b.size() ? a : b);
                }
            }
        }
        return differences;
    }

    private static Map<String, Double> values(Map<String, Entity2D> entities, Camera2D camera) {
        Map<String, Double> values = new LinkedHashMap<>();
        entities.forEach((name, entity) -> PuppeteerTimelineBaselines.captureEntityProperties(entity)
            .forEach((property, value) -> values.put(name + " " + property, value)));
        values.put("camera x", camera.getX());
        values.put("camera y", camera.getY());
        values.put("camera zoom", camera.getZoom());
        values.put("camera focus", camera.getFocusDepth());
        values.put("camera strength", camera.getDepthOfFieldStrength());
        values.put("camera blur", camera.getDepthOfFieldMaxBlur());
        return values;
    }

    private static Sprite2D sprite() {
        Sprite2D sprite = new Sprite2D("hero.png", 100, 200);
        sprite.setPosition(300, 400);
        sprite.setOrigin(0.5, 1);
        return sprite;
    }

    private record Difference(int timeMs, double game, double preview) {
        double size() {
            return Math.abs(game - preview);
        }
    }

    /** The game's side: its own entities and camera, moved by the exported timeline. */
    private static final class Game implements SceneAccessor {
        private final Map<String, Entity2D> entities = new LinkedHashMap<>();
        private final Camera2D camera = new Camera2D();
        private final TimelineRunner runner;

        Game(Iterable<String> names, TimelineData timeline) {
            for (String name : names) entities.put(name, sprite());
            runner = new TimelineRunner(timeline, this);
        }

        @Override
        public Entity2D findEntity(String name) {
            return entities.get(name);
        }

        @Override
        public void setCameraX(double x) {
            camera.setPosition(x, camera.getY());
        }

        @Override
        public void setCameraY(double y) {
            camera.setPosition(camera.getX(), y);
        }

        @Override
        public void setCameraZoom(double zoom) {
            camera.setZoom(zoom);
        }

        @Override
        public void applyCustomProperty(String target, String propertyKey, double value) {
            if (TimelinePanel.RUNTIME_CAMERA_TARGET.equals(target)) camera.applyCustomProperty(propertyKey, value);
            else SceneAccessor.super.applyCustomProperty(target, propertyKey, value);
        }
    }
}
