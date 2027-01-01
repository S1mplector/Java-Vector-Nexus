package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Small cases in which an exported timeline once played differently in the game than in Puppeteer, or came back
 * changed. {@link TimelineRoundTripPropertyTest} finds such cases, and each that was fixed has a test here.
 */
@SuppressWarnings("NullAway")
class TimelineExportFidelityTest {

    @Test
    void easingIsKeptOnTheWayToAKeyframeBetweenTwoMicroseconds() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(400);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(177.4020541, 0, Easing.Type.EASE_IN_CUBIC));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(300, 1));

        TimelineData game = game(CodeExporter.export(project));

        for (double time = 0; time <= 400; time += 10) {
            assertEquals(hero.getValueAt(PropertyType.ALPHA, time),
                game.getTrack("hero").getValueAt(TimelineData.Property.ALPHA, time), 0.001, "at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void memberThatIsRotatedInTheSceneStaysInItsGroup() {
        AnimationProject project = rig();
        project.setInitialSnapshot(Map.of("arm", Map.of(
            PropertyType.X, 300.0, PropertyType.Y, 400.0,
            PropertyType.ROTATION, 12.5, PropertyType.SCALE_X, 1.1, PropertyType.SCALE_Y, 0.9)));
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        for (PropertyType property : List.of(PropertyType.ROTATION, PropertyType.SCALE_X, PropertyType.SCALE_Y)) {
            group.addKeyframe(property, new Keyframe(0, 1));
            group.addKeyframe(property, new Keyframe(1000, 2));
        }

        AnimationProject restored = CodeImporter.importCode("rig", CodeExporter.exportNamed(project, "rig"));

        assertEquals("rig", restored.getEntityParentGroupName("arm"));
        assertEquals(describe(project), describe(restored));
        assertEquals(12.5 + 1.5, restored.computeValueAt("arm", PropertyType.ROTATION, 500), 0.0001);
    }

    @Test
    void memberStaysInAGroupThatMovesAlongADrawnCurve() {
        AnimationProject project = rig();
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        group.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        group.addKeyframe(PropertyType.X, new Keyframe(1000, 900,
            EasingSpec.cubicBezier(0.123456789, 1.100049, 0.9648499, 0.53034999), Easing.Interpolation.TWEEN));
        project.getTrack("arm").addKeyframe(PropertyType.X, new Keyframe(0, 300));
        project.getTrack("arm").addKeyframe(PropertyType.X, new Keyframe(700, 350));

        String code = CodeExporter.exportNamed(project, "rig");
        assertEquals(describe(project), describe(CodeImporter.importCode("rig", code)));

        // Older versions wrote the easing in the comments with four decimals, like in the code.
        String older = code.replace(" easings=full", "")
            .replace("0.123456789", "0.1235").replace("1.100049", "1.1").replace("0.9648499", "0.9648")
            .replace("0.53034999", "0.5303");
        assertNotEquals(code, older);
        AnimationProject restored = CodeImporter.importCode("rig", older);
        assertEquals("rig", restored.getEntityParentGroupName("arm"));
        assertEquals(2, restored.getTrack("arm").getKeyframes(PropertyType.X).size());
    }

    @Test
    void mirroredMemberOfAScaledGroupIsMirroredOnce() {
        AnimationProject project = rig();
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.MIRROR_X, new Keyframe(0, 1));
        arm.addKeyframe(PropertyType.MIRROR_X, new Keyframe(1000, 0));
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        group.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1));
        group.addKeyframe(PropertyType.SCALE_X, new Keyframe(1000, 2));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("arm");

        for (double time = 0; time <= 1000; time += 100) {
            double mirrored = Math.cos(Math.PI * game.getValueAt(TimelineData.Property.MIRROR_X, time));
            assertEquals(project.computeEffectiveEntityTransform("arm", time).scaleX(),
                mirrored * game.getValueAt(TimelineData.Property.SCALE_X, time), 0.005, "at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void manyTinyChangesAddUp() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        for (int i = 0; i <= 100; i++) {
            hero.addKeyframe(PropertyType.ALPHA, new Keyframe(i * 10, 1 - i * 0.0009));
            hero.addCustomKeyframe("glow", new Keyframe(i * 10, 2 + i * 0.0009));
        }

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("hero");

        for (double time = 0; time <= 1000; time += 25) {
            assertEquals(hero.getValueAt(PropertyType.ALPHA, time),
                game.getValueAt(TimelineData.Property.ALPHA, time), 0.0015, "alpha at " + time);
            assertEquals(hero.getCustomValueAt("glow", time, 0), game.getCustomValueAt("glow", time, 0), 0.0015,
                "glow at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void customPropertiesOfTheCameraAreWrittenOnce() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack camera = project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
        camera.addCustomKeyframe("shake", new Keyframe(0, 1));
        camera.addCustomKeyframe("shake", new Keyframe(500, 3));

        assertEquals(3, CodeExporter.export(project).split("shake|value: 3", -1).length - 1);
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void customPropertiesOfAnEntityThatMovesTheCameraStayWithIt() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.CAMERA_X, new Keyframe(0, 10));
        hero.addCustomKeyframe("glow", new Keyframe(0, 1));

        TimelineData game = game(CodeExporter.export(project));

        assertTrue(game.getTrack("hero").hasCustomKeyframes("glow"));
        assertFalse(game.getTrack(TimelinePanel.RUNTIME_CAMERA_TARGET).hasCustomKeyframes("glow"));
    }

    /** {@code arm} is at (300, 400) in the scene and belongs to the group {@code rig}, which has no keyframes yet. */
    private static AnimationProject rig() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "arm", "sprite", "arm.png", 300, 400, 100, 200, 0.5, 1, 0, true, 1)));
        project.getOrCreateTrack("arm");
        project.getOrCreateGroup("rig");
        project.addEntityToGroup("arm", "rig");
        return project;
    }

    private static TimelineData game(String code) {
        return TimelineDataParser.parse("test", code);
    }

    /** Checks that code which an older version wrote for the project isn't taken for edited by hand. */
    private static void assertOlderCodeRestores(AnimationProject project, boolean nested, CodeExporter.Format format) {
        String body = CodeExporter.export(project, nested, format);
        assertNotEquals(CodeExporter.export(project, nested), body, "the case should depend on the format");
        String code = CodeExporter.exportNamed(project, "older", nested)
            .replace(CodeExporter.export(project, nested), body);
        assertTrue(code.endsWith(body));
        assertEquals(describe(project), describe(CodeImporter.importCode("older", code)));
    }

    private static String describe(AnimationProject project) {
        return String.join("\n", AnimationProjectText.describe(project));
    }
}
