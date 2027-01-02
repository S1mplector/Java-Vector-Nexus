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

    @Test
    void neutralValuesAreWrittenForEntitiesThatHaveOtherOnes() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        // An earlier timeline has moved the entity by 40, 10, turned it, and made it half transparent and invisible.
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot("hero", "sprite", "hero.png",
            340, 410, 100, 200, 0.5, 1, 3, false, 0.5, 290, 210, 390, 410, 300, 400)));
        project.setInitialSnapshot(Map.of("hero", Map.of(PropertyType.ROTATION, 30.0)));
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 300));
        hero.addKeyframe(PropertyType.Y, new Keyframe(0, 400));
        hero.addKeyframe(PropertyType.Z, new Keyframe(200, 0));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1));
        hero.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 1));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("hero");

        for (var property : List.of(TimelineData.Property.X, TimelineData.Property.Y, TimelineData.Property.Z,
            TimelineData.Property.ROTATION, TimelineData.Property.ALPHA, TimelineData.Property.VISIBILITY)) {
            assertTrue(game.hasKeyframes(property), property.name());
        }
        assertEquals(0, game.getValueAt(TimelineData.Property.X, 0), 0.0001);
        assertEquals(1, game.getValueAt(TimelineData.Property.ALPHA, 0), 0.0001);
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void timelineThatOnlyResetsValuesIsNotEmpty() {
        String code = """
            timeline {
              cameraZoom {
                zoom: 1
              }
              fade "hero" {
                alpha: 1
              }
              property "hero" {
                key: "effect.blur"
                value: 0
              }
              wait 100
            }
            """;

        TimelineData game = game(CodeExporter.export(CodeImporter.importCode("reset", code)));

        assertTrue(game.getTrack("__camera__").hasKeyframes(TimelineData.Property.CAMERA_ZOOM));
        assertTrue(game.getTrack("hero").hasKeyframes(TimelineData.Property.ALPHA));
        assertTrue(game.getTrack("hero").hasCustomKeyframes("effect.blur"));
    }

    @Test
    void neutralValuesThatTheEntityAlreadyHasAreStillLeftOut() {
        AnimationProject project = rig();
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.X, new Keyframe(0, 300));
        arm.addKeyframe(PropertyType.Y, new Keyframe(0, 400));
        arm.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1));
        arm.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 1));

        assertEquals("timeline {\n  wait 1000\n}\n", CodeExporter.export(project));
    }

    @Test
    void entityAppearsAfterTheKeyframeBeforeItsStep() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.VISIBILITY, new Keyframe(200, 0));
        hero.addKeyframe(PropertyType.VISIBILITY, new Keyframe(400, 0));
        hero.addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(800, 1, Easing.Type.LINEAR, Easing.Interpolation.STEP));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("hero");

        assertEquals(0, game.getValueAt(TimelineData.Property.VISIBILITY, 390), 0.0001);
        assertEquals(1, game.getValueAt(TimelineData.Property.VISIBILITY, 410), 0.0001);
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void memberAppearsAndDisappearsWithItsGroupAndOnItsOwn() {
        AnimationProject project = rig();
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 0));
        arm.addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(800, 1, Easing.Type.LINEAR, Easing.Interpolation.STEP));
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        group.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 1));
        group.addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(400, 0, Easing.Type.LINEAR, Easing.Interpolation.HOLD));
        group.addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(600, 1, Easing.Type.LINEAR, Easing.Interpolation.HOLD));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("arm");

        for (double time = 5; time <= 1000; time += 10) {
            assertEquals(time < 400 || time > 600 ? 1 : 0,
                game.getValueAt(TimelineData.Property.VISIBILITY, time), 0.0001, "at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void membersOfNestedGroupsMoveAtTheSameTime() {
        AnimationProject project = twoMembersAndCues();

        String code = CodeExporter.export(project, true);

        assertTrue(code.contains("[group rig]") && code.contains("[character leg]"), code);
        TimelineData game = game(code);
        assertEquals(1000, game.getDurationMs(), 0.001);
        assertEquals(50, game.getTrack("arm").getValueAt(TimelineData.Property.X, 250), 0.001);
        assertEquals(0.5, game.getTrack("leg").getValueAt(TimelineData.Property.ALPHA, 450), 0.001);
        assertEquals(300, game.getEventCues().get(0).getTimeMs(), 0.001);
        assertEquals(250, game.getAudioCues().get(0).getTimeMs(), 0.001);
    }

    /** Older versions wrote one member after the other, and each time the code was opened, the cues came later. */
    @Test
    void codeFromOlderVersionsWithNestedGroupsKeepsItsTimes() {
        AnimationProject project = twoMembersAndCues();
        String body = """
            timeline {
              [group rig]
                [character arm]
                  move "arm" {
                    x: 100
                    dur: 500
                  }
                  wait 300
                  expression "arm" {
                    value: "smile"
                  }
                  wait 700
                [/character]
                [character leg]
                  wait 200
                  fade "leg" {
                    alpha: 0
                    dur: 500
                  }
                  wait 800
                [/character]
              [/group]
              wait 250
              playAudio "hit.wav" {
                volume: 1
                loop: false
                bgm: false
              }
              wait 750
            }
            """;
        String code = CodeExporter.exportNamed(project, "older", true).replace(CodeExporter.export(project, true), body);
        assertTrue(code.endsWith(body));

        assertEquals(describe(project), describe(CodeImporter.importCode("older", code)));
        // Edits by hand are still found, also without the comments.
        AnimationProject edited = CodeImporter.importCode("older", code.replace("alpha: 0", "alpha: 0.5"));
        assertEquals(0.5, edited.getTrack("leg").getValueAt(PropertyType.ALPHA, 700), 0.001);
        assertEquals(1000, edited.getTotalDurationMs(), 0.001);
        assertEquals(0.5, CodeImporter.importCode("older", body).getTrack("leg").getValueAt(PropertyType.ALPHA, 450), 0.001);
    }

    @Test
    void nestedExportKeepsTheDurationOfATimelineWithoutChanges() {
        AnimationProject project = rig();
        project.getTrack("arm").addKeyframe(PropertyType.X, new Keyframe(0, 300));

        assertEquals(1000, game(CodeExporter.export(project, true)).getDurationMs(), 0.001);
    }

    @Test
    void changeOfTheBackgroundIsKeptInEveryForm() {
        AnimationProject project = new AnimationProject();
        for (String type : List.of("scene", "Scene")) {
            project.addEditorEventCue(new EditorEventCue(100, type, Map.of("id", "beach")));
        }

        for (String code : List.of(CodeExporter.export(project), CodeExporter.exportCompact(project))) {
            assertEquals(2, game(code).getEventCues().size(), code);
        }
    }

    @Test
    void simultaneousActionsKeepTheirOrderAfterAnImport() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(200.0003, 1));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(700, 0));
        project.addAudioCue(new AudioCue(200.0004, "hit.wav", "sound"));
        String code = CodeExporter.exportNamed(project, "order");

        assertEquals(code, CodeExporter.exportNamed(CodeImporter.importCode("order", code), "order"));
    }

    /** The game limits pivots to the picture, so the movement along the arc has to be exported instead. */
    @Test
    void entityTurnsAroundAPointOutsideOfItsPicture() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "moon", "sprite", "moon.png", 500, 300, 50, 50, 0.5, 0.5, 0, true, 1)));
        project.setOrbitAnchor("moon", 300, 300);
        EntityTrack moon = project.getOrCreateTrack("moon");
        for (int i = 0; i <= 10; i++) {
            double angle = Math.PI * i / 10;
            moon.addKeyframe(PropertyType.X, new Keyframe(i * 100, 300 + 200 * Math.cos(angle)));
            moon.addKeyframe(PropertyType.Y, new Keyframe(i * 100, 300 + 200 * Math.sin(angle)));
            moon.addKeyframe(PropertyType.ROTATION, new Keyframe(i * 100, Math.toDegrees(angle)));
        }

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("moon");

        assertEquals(-200, game.getValueAt(TimelineData.Property.X, 500), 0.001);
        assertEquals(200, game.getValueAt(TimelineData.Property.Y, 500), 0.001);
        assertEquals(0.5, game.getValueAt(TimelineData.Property.PIVOT_X, 500), 0.001);
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void axesOfAGroupMemberKeepTheirOwnEasings() {
        AnimationProject project = rig();
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.X, new Keyframe(0, 300));
        arm.addKeyframe(PropertyType.X, new Keyframe(1000, 800));
        arm.addKeyframe(PropertyType.Y, new Keyframe(0, 400));
        arm.addKeyframe(PropertyType.Y, new Keyframe(600, 500, Easing.Type.EASE_IN_EXPO));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("arm");

        for (double time = 0; time <= 1000; time += 50) {
            assertEquals(time / 2, game.getValueAt(TimelineData.Property.X, time), 0.001, "x at " + time);
            assertEquals(arm.getValueAt(PropertyType.Y, time) - 400, game.getValueAt(TimelineData.Property.Y, time), 0.001,
                "y at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void attachedEntityFollowsAChainOfOthers() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack body = project.getOrCreateTrack("body");
        body.addKeyframe(PropertyType.X, new Keyframe(0, 100));
        body.addKeyframe(PropertyType.X, new Keyframe(1000, 900, Easing.Type.EASE_IN_OUT_CUBIC));
        body.addKeyframe(PropertyType.ROTATION, new Keyframe(200, 0));
        body.addKeyframe(PropertyType.ROTATION, new Keyframe(800, 90));
        project.getOrCreateTrack("arm");
        project.getOrCreateTrack("hand");
        project.setConstraint("arm", Constraint.parentChild("body", 50, 10, true, true));
        project.setConstraint("hand", Constraint.parentChild("arm", 30, 0, true, true));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("hand");

        for (double time = 0; time <= 1000; time += 25) {
            var preview = project.computeEffectiveEntityTransform("hand", time);
            assertEquals(preview.x(), game.getValueAt(TimelineData.Property.X, time), 1, "x at " + time);
            assertEquals(preview.y(), game.getValueAt(TimelineData.Property.Y, time), 1, "y at " + time);
            assertEquals(preview.rotationDeg(), game.getValueAt(TimelineData.Property.ROTATION, time), 0.2, "at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    @Test
    void attachedEntityIsMirroredWithTheOther() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack body = project.getOrCreateTrack("body");
        body.addKeyframe(PropertyType.MIRROR_X, new Keyframe(0, 0));
        body.addKeyframe(PropertyType.MIRROR_X, new Keyframe(1000, 1));
        project.getOrCreateTrack("hand");
        project.setConstraint("hand", Constraint.parentChild("body", 30, 0, true, true));

        TimelineData.Track game = game(CodeExporter.export(project)).getTrack("hand");

        assertEquals(1, game.getValueAt(TimelineData.Property.SCALE_X, 0), 0.005);
        assertEquals(0, game.getValueAt(TimelineData.Property.SCALE_X, 500), 0.005);
        assertEquals(-1, game.getValueAt(TimelineData.Property.SCALE_X, 1000), 0.005);
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    /** The editor does this with every timeline that it opens at a position of a story. */
    @Test
    void startKeyframesWithNeutralValuesSurviveBeingFittedToTheScene() {
        AnimationProject project = rig();
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1));
        arm.addKeyframe(PropertyType.ALPHA, new Keyframe(500, 0));
        Map<String, Map<PropertyType, Double>> halfTransparent = Map.of("arm", Map.of(PropertyType.ALPHA, 0.5));

        AnimationProject restored = CodeImporter.importCode("rig", CodeExporter.exportNamed(project, "rig"));
        restored.rebaseAutogeneratedStartKeyframes(halfTransparent);
        AnimationProject withoutComments = CodeImporter.importCode("rig", CodeExporter.export(project));
        withoutComments.rebaseAutogeneratedStartKeyframes(halfTransparent);

        assertEquals(1, restored.getTrack("arm").getValueAt(PropertyType.ALPHA, 0), 0.0001);
        assertEquals(0.5, withoutComments.getTrack("arm").getValueAt(PropertyType.ALPHA, 0), 0.0001);
    }

    @Test
    void closeKeyframesKeepTheirOwnInterpolation() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(100, 50));
        hero.addKeyframe(PropertyType.X, new Keyframe(100.4, 300, Easing.Type.LINEAR, Easing.Interpolation.HOLD));

        List<TimelineData.Keyframe> game =
            game(CodeExporter.export(project)).getTrack("hero").getKeyframes(TimelineData.Property.X);

        assertEquals(Easing.Interpolation.HOLD, game.get(game.size() - 1).getInterpolation());
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    /** {@code arm} moves and {@code leg} fades out in the same group, with a sound and a change of expression. */
    private static AnimationProject twoMembersAndCues() {
        AnimationProject project = rig();
        project.getOrCreateTrack("leg");
        project.addEntityToGroup("leg", "rig");
        EntityTrack arm = project.getTrack("arm");
        arm.addKeyframe(PropertyType.X, new Keyframe(0, 300));
        arm.addKeyframe(PropertyType.X, new Keyframe(500, 400));
        EntityTrack leg = project.getTrack("leg");
        leg.addKeyframe(PropertyType.ALPHA, new Keyframe(200, 1));
        leg.addKeyframe(PropertyType.ALPHA, new Keyframe(700, 0));
        project.addAudioCue(new AudioCue(250, "hit.wav", "sound"));
        project.addEditorEventCue(new EditorEventCue(300, "expression", Map.of("target", "arm", "value", "smile")));
        return project;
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
