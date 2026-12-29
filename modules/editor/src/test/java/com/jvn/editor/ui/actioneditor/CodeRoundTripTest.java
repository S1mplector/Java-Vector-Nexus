package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.*;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import com.jvn.core.vn.VnEyeFocusProfile;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Round-trip tests: source -> model -> export -> model -> export.
 * Verifies semantic equality and stable output (category A + H).
 */
class CodeRoundTripTest {

    @Test
    void simpleMoveRoundTrip() {
        String original = """
            timeline {
              move "hero" {
                x: 100
                y: 50
                dur: 200
              }
            }
            """;

        // Pass 1: import
        AnimationProject project1 = CodeImporter.importCode("rt_move", original);
        assertNotNull(project1);
        EntityTrack hero1 = project1.getTrack("hero");
        assertNotNull(hero1);
        assertTrue(hero1.hasKeyframes(PropertyType.X));
        assertTrue(hero1.hasKeyframes(PropertyType.Y));

        // Pass 1: export
        String exported1 = CodeExporter.export(project1);
        assertNotNull(exported1);
        assertTrue(exported1.contains("timeline"));

        // Pass 2: import the export
        AnimationProject project2 = CodeImporter.importCode("rt_move_2", exported1);
        assertNotNull(project2);
        EntityTrack hero2 = project2.getTrack("hero");
        assertNotNull(hero2);

        // Pass 2: export again
        String exported2 = CodeExporter.export(project2);
        assertNotNull(exported2);

        // Semantic equality: X at endpoint should match
        assertEquals(
            hero1.getValueAt(PropertyType.X, 200),
            hero2.getValueAt(PropertyType.X, 200),
            0.5, "X at t=200 should match across round-trips"
        );
        assertEquals(
            hero1.getValueAt(PropertyType.Y, 200),
            hero2.getValueAt(PropertyType.Y, 200),
            0.5, "Y at t=200 should match across round-trips"
        );
    }

    @Test
    void sceneMetadataRoundTripRestoresImportedStartKeyframes() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 420, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.X, new Keyframe(500, 640, Easing.Type.EASE_OUT_QUAD));
        hero.addKeyframe(PropertyType.Y, new Keyframe(0, 690, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.Y, new Keyframe(500, 620, Easing.Type.EASE_OUT_QUAD));
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "hero",
            "sprite",
            "assets/characters/hero.png",
            420,
            690,
            240,
            480,
            0.5,
            1.0,
            3,
            true,
            1.0
        )));

        String exported = CodeExporter.exportNamed(project, "hero_reopen");
        assertTrue(exported.contains("@jvn-puppeteer-entity"));

        AnimationProject imported = CodeImporter.importCode("hero_reopen", exported);
        EntityTrack importedHero = imported.getTrack("hero");
        assertNotNull(importedHero);
        assertEquals(420.0, importedHero.getKeyframes(PropertyType.X).get(0).getValue(), 0.001);
        assertEquals(690.0, importedHero.getKeyframes(PropertyType.Y).get(0).getValue(), 0.001);
        assertEquals("assets/characters/hero.png", imported.getSceneEntitySnapshot("hero").imagePath());
    }

    @Test
    void stageMetadataRoundTripPreservesLightingHandoff() {
        AnimationProject project = new AnimationProject();
        project.setStageContext(new AnimationProject.StageContext(
            "sunset_park",
            "config/stage/sunset_park.stagepreset",
            "park_day",
            "hero",
            3,
            1,
            2
        ));

        String exported = CodeExporter.exportNamed(project, "hero_reopen");
        assertTrue(exported.contains("@jvn-puppeteer-stage"));

        AnimationProject imported = CodeImporter.importCode("hero_reopen", exported);
        assertNotNull(imported.getStageContext());
        assertEquals("sunset_park", imported.getStageContext().presetId());
        assertEquals("config/stage/sunset_park.stagepreset", imported.getStageContext().sourcePath());
        assertEquals(3, imported.getStageContext().lightCount());
        assertEquals(1, imported.getStageContext().occluderCount());
        assertEquals(2, imported.getStageContext().responseZoneCount());
    }

    @Test
    void editorMetadataRoundTripPreservesLoopRegionAndOriginalLocalKeyframes() {
        AnimationProject project = new AnimationProject();
        project.setName("rigged_intro");
        project.setTotalDurationMs(1800);
        project.setLooping(true);
        project.setLoopRegion(250, 1250);

        EntityGroup rig = project.getOrCreateGroup("hero_rig");
        rig.setLayerOrder(7);
        rig.getGroupTrack().addKeyframe(PropertyType.X, new Keyframe(0, 100, Easing.Type.LINEAR));
        rig.getGroupTrack().addKeyframe(PropertyType.X, new Keyframe(500, 140.654321, Easing.Type.EASE_OUT_QUAD));

        EntityTrack hand = project.getOrCreateTrack("hero_hand");
        hand.setLayerOrder(2);
        hand.addKeyframe(PropertyType.X, new Keyframe(0, 10, Easing.Type.LINEAR));
        hand.addKeyframe(PropertyType.X, new Keyframe(500, 30.123456, Easing.Type.EASE_IN_OUT_CUBIC));
        project.addEntityToGroup("hero_hand", "hero_rig");

        String exported = CodeExporter.exportNamed(project, "rigged_intro");
        assertTrue(exported.contains("@jvn-puppeteer-project"));
        assertTrue(exported.contains("@jvn-puppeteer-group"));
        assertTrue(exported.contains("@jvn-puppeteer-key"));

        AnimationProject imported = CodeImporter.importCode("rigged_intro", exported);
        assertEquals(1800.0, imported.getTotalDurationMs(), 0.001);
        assertTrue(imported.isLooping());
        assertTrue(imported.hasLoopRegion());
        assertEquals(250.0, imported.getLoopStartMs(), 0.001);
        assertEquals(1250.0, imported.getLoopEndMs(), 0.001);

        EntityGroup importedRig = imported.getGroup("hero_rig");
        EntityTrack importedHand = imported.getTrack("hero_hand");
        assertNotNull(importedRig);
        assertNotNull(importedHand);
        assertEquals("hero_rig", importedHand.getParentGroupName());
        assertEquals(7, importedRig.getLayerOrder());
        assertEquals(2, importedHand.getLayerOrder());
        assertEquals(140.654321, importedRig.getGroupTrack().getValueAt(PropertyType.X, 500), 0.000001);
        assertEquals(30.123456, importedHand.getValueAt(PropertyType.X, 500), 0.000001);
        assertEquals(170.777777, imported.computeValueAt("hero_hand", PropertyType.X, 500), 0.000001);
    }

    @Test
    void editorMetadataRoundTripPreservesRiggingAndToolingState() {
        AnimationProject project = new AnimationProject();
        project.setName("rigged_tooling");

        EntityGroup rig = project.getOrCreateGroup("hero_rig");
        rig.setLocked(true);
        rig.getGroupTrack().addCustomKeyframe("rig.custom", new Keyframe(250, 42, Easing.Type.LINEAR));

        EntityTrack shoulder = project.getOrCreateTrack("shoulder");
        shoulder.addKeyframe(PropertyType.X, new Keyframe(0, 100, Easing.Type.LINEAR));

        EntityTrack hand = project.getOrCreateTrack("hand");
        hand.setLocked(true);
        hand.setVisible(false);
        project.addEntityToGroup("hand", "hero_rig");

        project.setOrbitAnchor("hand", 120, 140);
        project.setOrbitAnchorSource("hand", "shoulder", 10, 15);
        project.setConstraint("hand", Constraint.parentChild("shoulder", 4, 5, false, true));
        project.setAnchor("hand", Anchor.relative("wrist", 0.6, 0.7));

        String exported = CodeExporter.exportNamed(project, "rigged_tooling");
        assertTrue(exported.contains("@jvn-puppeteer-orbit"));
        assertTrue(exported.contains("@jvn-puppeteer-constraint"));
        assertTrue(exported.contains("@jvn-puppeteer-anchor"));

        AnimationProject imported = CodeImporter.importCode("rigged_tooling", exported);
        assertTrue(imported.getGroup("hero_rig").isLocked());
        assertTrue(imported.getTrack("hand").isLocked());
        assertFalse(imported.getTrack("hand").isVisible());
        assertEquals(42.0,
            imported.getGroup("hero_rig").getGroupTrack().getCustomValueAt("rig.custom", 250, 0),
            0.001);

        assertArrayEquals(new double[]{120, 140}, imported.getOrbitAnchor("hand"), 0.001);
        assertEquals("shoulder", imported.getOrbitAnchorSourcesView().get("hand"));
        assertArrayEquals(new double[]{10, 15}, imported.getOrbitAnchorSourceOffsetsView().get("hand"), 0.001);
        assertEquals(Constraint.parentChild("shoulder", 4, 5, false, true), imported.getConstraint("hand"));
        assertEquals(Anchor.relative("wrist", 0.6, 0.7), imported.getAnchor("hand", "wrist"));
    }

    @Test
    void eyeFocusMetadataRoundTripPreservesRig() {
        AnimationProject project = new AnimationProject();
        project.setEyeFocusProfile(new VnEyeFocusProfile(
            "john",
            "neutral",
            "eyes",
            0.52,
            0.25,
            0.11,
            4.0,
            0.75,
            Map.of(
                1, "eyes_01",
                2, "eyes_02",
                3, "eyes_03",
                4, "eyes_04",
                5, "eyes_05",
                6, "eyes_06",
                7, "eyes_07",
                8, "eyes_08",
                9, "eyes_09"
            )
        ));

        String exported = CodeExporter.exportNamed(project, "eye_focus");
        assertTrue(exported.contains("@jvn-puppeteer-eye-focus"));

        AnimationProject imported = CodeImporter.importCode("eye_focus", exported);
        VnEyeFocusProfile profile = imported.getEyeFocusProfile("john", "neutral");
        assertNotNull(profile);
        assertEquals("eyes_06", profile.layerIdFor(6));
        assertEquals(0.52, profile.sourceX(), 0.001);
        assertEquals(0.25, profile.sourceY(), 0.001);
        assertEquals(4.0, profile.maxNudgePx(), 0.001);
    }

    @Test
    void eyeFocusBakeCreatesVisibilityKeysAndSelectedNudgeOnly() {
        AnimationProject project = new AnimationProject();
        VnEyeFocusProfile profile = new VnEyeFocusProfile(
            "john",
            "neutral",
            "eyes",
            0.5,
            0.26,
            0.01,
            3.0,
            1.0,
            Map.of(
                1, "eyes_01",
                2, "eyes_02",
                3, "eyes_03",
                4, "eyes_04",
                5, "eyes_05",
                6, "eyes_06",
                7, "eyes_07",
                8, "eyes_08",
                9, "eyes_09"
            )
        );

        PuppeteerEyeFocusBaker.BakeResult result = PuppeteerEyeFocusBaker.applyAt(project, profile, 125, 0, 0, 1, 0);
        assertNotNull(result);
        assertEquals(6, result.keypadIndex());
        assertEquals("eyes_06", result.selectedLayerId());

        for (int i = 1; i <= 9; i++) {
            String target = PuppeteerEyeFocusBaker.targetName("john", "neutral", "eyes_%02d".formatted(i));
            EntityTrack track = project.getTrack(target);
            assertNotNull(track, "missing track " + target);
            assertEquals(i == 6 ? 1.0 : 0.0, track.getValueAt(PropertyType.VISIBILITY, 125), 0.001);
            if (i == 6) {
                assertTrue(track.hasKeyframes(PropertyType.X));
                assertTrue(track.hasKeyframes(PropertyType.Y));
            } else {
                assertFalse(track.hasKeyframes(PropertyType.X), "non-selected layer should not get X nudge");
                assertFalse(track.hasKeyframes(PropertyType.Y), "non-selected layer should not get Y nudge");
            }
        }
    }

    @Test
    void cameraAndAudioRoundTrip() {
        String original = """
            timeline {
              cameraMove {
                x: 50
                y: -20
                dur: 300
                easing: ease_in_out_sine
              }
              cameraZoom {
                zoom: 1.25
                dur: 300
              }
              playAudio "assets/sfx/click.wav" {
                volume: 0.8
              }
            }
            """;

        AnimationProject project1 = CodeImporter.importCode("rt_cam", original);
        assertNotNull(project1);

        // Verify camera track imported
        EntityTrack camTrack = project1.getTrack("__camera__");
        assertNotNull(camTrack, "Camera track should be imported");
        assertTrue(camTrack.hasKeyframes(PropertyType.CAMERA_X));
        assertTrue(camTrack.hasKeyframes(PropertyType.CAMERA_ZOOM));

        // Verify audio cue imported
        assertEquals(1, project1.getAudioCues().size());
        assertEquals("assets/sfx/click.wav", project1.getAudioCues().get(0).getAudioFile());

        // Export and re-import
        String exported = CodeExporter.export(project1);
        AnimationProject project2 = CodeImporter.importCode("rt_cam_2", exported);
        assertNotNull(project2.getTrack("__camera__"));
    }

    @Test
    void exportedRotateAndScaleReimportWithPuppeteerAliases() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(300, 25, Easing.Type.EASE_OUT_QUAD));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(300, 1.25, Easing.Type.EASE_OUT_QUAD));
        hero.addKeyframe(PropertyType.SCALE_Y, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_Y, new Keyframe(300, 0.85, Easing.Type.EASE_OUT_QUAD));

        String exported = CodeExporter.export(project);
        assertTrue(exported.contains("deg: 25"));
        assertTrue(exported.contains("sx: 1.25"));
        assertTrue(exported.contains("sy: 0.85"));

        AnimationProject imported = CodeImporter.importCode("rt_transform_aliases", exported);
        EntityTrack importedHero = imported.getTrack("hero");
        assertNotNull(importedHero);
        assertEquals(25.0, importedHero.getValueAt(PropertyType.ROTATION, 300), 0.001);
        assertEquals(1.25, importedHero.getValueAt(PropertyType.SCALE_X, 300), 0.001);
        assertEquals(0.85, importedHero.getValueAt(PropertyType.SCALE_Y, 300), 0.001);
    }

    @Test
    void eventCueRoundTrip() {
        String original = """
            timeline {
              wait 100
              event "expression" {
                target: lavender
                value: smile
              }
              wait 50
              event "dialogue_marker" {
                id: beat_1
              }
            }
            """;

        AnimationProject project1 = CodeImporter.importCode("rt_evt", original);
        assertNotNull(project1);
        assertEquals(2, project1.getEditorEventCues().size());

        EditorEventCue e1 = project1.getEditorEventCues().get(0);
        assertEquals("expression", e1.getType());
        assertEquals("lavender", e1.getPayloadValue("target"));

        // Export and check it contains event blocks
        String exported = CodeExporter.export(project1);
        assertTrue(exported.contains("expression \"lavender\""), exported);
        // dialogue_marker cues have no runtime footprint: excluded from the DSL event{} path.
        assertFalse(exported.contains("event \"dialogue_marker\""));

        // Re-import
        AnimationProject project2 = CodeImporter.importCode("rt_evt_2", exported);
        assertEquals(1, project2.getEditorEventCues().size());
        assertEquals("expression", project2.getEditorEventCues().get(0).getType());
    }

    @Test
    void layeredExpressionCueRoundTripPreservesPayload() {
        String original = """
            timeline {
              wait 100
              expression "hero" {
                value: "angry"
                path: "assets/chars/hero/body.png | assets/chars/hero/face_angry.png"
                layers: "body=assets/chars/hero/body.png | face=assets/chars/hero/face_angry.png"
              }
            }
            """;

        AnimationProject project1 = CodeImporter.importCode("rt_layered_expr", original);
        assertEquals(1, project1.getEditorEventCues().size());

        EditorEventCue cue1 = project1.getEditorEventCues().get(0);
        assertEquals("expression", cue1.getType());
        assertEquals("hero", cue1.getPayloadValue("target"));
        assertEquals("angry", cue1.getPayloadValue("value"));
        assertEquals(
            "assets/chars/hero/body.png | assets/chars/hero/face_angry.png",
            cue1.getPayloadValue("path")
        );
        assertEquals(
            "body=assets/chars/hero/body.png | face=assets/chars/hero/face_angry.png",
            cue1.getPayloadValue("layers")
        );

        String exported = CodeExporter.export(project1);
        assertTrue(exported.contains("expression \"hero\""));
        assertTrue(exported.contains("value: \"angry\""));
        assertTrue(exported.contains("layers: \"body=assets/chars/hero/body.png | face=assets/chars/hero/face_angry.png\""));

        AnimationProject project2 = CodeImporter.importCode("rt_layered_expr_2", exported);
        EditorEventCue cue2 = project2.getEditorEventCues().get(0);
        assertEquals("expression", cue2.getType());
        assertEquals("hero", cue2.getPayloadValue("target"));
        assertEquals("angry", cue2.getPayloadValue("value"));
        assertEquals(cue1.getPayloadValue("path"), cue2.getPayloadValue("path"));
        assertEquals(cue1.getPayloadValue("layers"), cue2.getPayloadValue("layers"));
    }

    @Test
    void brightnessRoundTripUsesDedicatedAction() {
        String original = """
            timeline {
              brightness "hero" {
                value: 0.6
                dur: 400
              }
            }
            """;

        AnimationProject project1 = CodeImporter.importCode("rt_brightness", original);
        EntityTrack hero1 = project1.getTrack("hero");
        assertNotNull(hero1);
        assertTrue(hero1.hasKeyframes(PropertyType.BRIGHTNESS));
        assertEquals(0.6, hero1.getValueAt(PropertyType.BRIGHTNESS, 400), 0.001);

        String exported = CodeExporter.export(project1);
        assertTrue(exported.contains("brightness \"hero\""));
        assertTrue(exported.contains("value: 0.6"));
        assertFalse(exported.contains("key: \"effect.brightness\""));

        AnimationProject project2 = CodeImporter.importCode("rt_brightness_2", exported);
        EntityTrack hero2 = project2.getTrack("hero");
        assertNotNull(hero2);
        assertEquals(0.6, hero2.getValueAt(PropertyType.BRIGHTNESS, 400), 0.001);
    }

    @Test
    void puppeteerSnapshotOffsetSubtractedFromMoveOnExport() {
        // Puppeteer places characters at their canvas pixel position (e.g. x=960, y=1080 for a
        // bottom-anchored center character). The game runtime expects offsets from the natural slot
        // position (0, 0). CodeExporter must subtract the snapshot origin so the .jes file contains
        // game-relative coordinates, not Puppeteer-absolute pixel values.
        AnimationProject project = new AnimationProject();
        EntityTrack body = project.getOrCreateTrack("john_neutral_body_default");
        // Puppeteer keyframes: entity starts at (960, 1080) and moves to (461.25, 1080)
        body.addKeyframe(PropertyType.X, new Keyframe(0,    960,    Easing.Type.LINEAR));
        body.addKeyframe(PropertyType.X, new Keyframe(1000, 461.25, Easing.Type.LINEAR));
        body.addKeyframe(PropertyType.Y, new Keyframe(0,    1080,   Easing.Type.LINEAR));
        body.addKeyframe(PropertyType.Y, new Keyframe(1000, 1080,   Easing.Type.LINEAR));

        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "john_neutral_body_default", "sprite",
            "assets/characters/john_doe/body/John_Doe_body_-_default.png",
            960, 1080, 734.4, 918, 0.5, 1.0, 0, true, 1.0
        )));

        String exported = CodeExporter.export(project);

        // Game-relative: 461.25 - 960 = -498.75, 1080 - 1080 = 0
        assertTrue(exported.contains("x: -498.75"),
            "Expected game-relative x: -498.75 but got:\n" + exported);
        // y keyframes both at 1080 → 1080 - 1080 = 0 (entity stays at natural slot y)
        assertTrue(exported.contains("y: 0"),
            "Expected game-relative y: 0 (no vertical offset from slot) but got:\n" + exported);

        // Round-trip: import should restore Puppeteer-absolute values via @jvn-puppeteer-key metadata
        String named = CodeExporter.exportNamed(project, "john_enter");
        AnimationProject imported = CodeImporter.importCode("john_enter", named);
        EntityTrack importedBody = imported.getTrack("john_neutral_body_default");
        assertNotNull(importedBody);
        assertEquals(461.25, importedBody.getValueAt(PropertyType.X, 1000), 0.01,
            "Round-trip via @jvn-puppeteer-key metadata must restore Puppeteer-absolute x");
        assertEquals(1080.0, importedBody.getValueAt(PropertyType.Y, 1000), 0.01,
            "Round-trip via @jvn-puppeteer-key metadata must restore Puppeteer-absolute y");
    }

    @Test
    void newFromSceneExportUsesRuntimeSlotBaselineInsteadOfBakedPreviewPosition() {
        AnimationProject project = new AnimationProject();
        EntityTrack body = project.getOrCreateTrack("john_neutral_body_default");
        body.addKeyframe(PropertyType.X, new Keyframe(0, 1500, Easing.Type.LINEAR));
        body.addKeyframe(PropertyType.X, new Keyframe(500, 980, Easing.Type.EASE_OUT_BACK));
        body.addKeyframe(PropertyType.Y, new Keyframe(0, 1080, Easing.Type.LINEAR));
        body.addKeyframe(PropertyType.Y, new Keyframe(500, 1080, Easing.Type.LINEAR));

        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "john_neutral_body_default", "sprite",
            "assets/characters/john_doe/body/John_Doe_body_-_default.png",
            1500, 1080, 734.4, 918, 0.5, 1.0, 0, true, 1.0,
            1500 - 367.2, 162, 1500 + 367.2, 1080,
            960, 1080
        )));

        String exported = CodeExporter.export(project);

        assertTrue(exported.contains("x: 20"),
            "New From Scene exports must target the VN slot baseline, not the baked preview baseline:\n" + exported);
        assertFalse(exported.contains("x: -520"),
            "Subtracting the baked preview x would replay too far left in runtime:\n" + exported);

        String named = CodeExporter.exportNamed(project, "john_second_move");
        assertTrue(named.contains("rbx=960"), named);
        AnimationProject imported = CodeImporter.importCode("john_second_move", named);
        AnimationProject.SceneEntitySnapshot snap = imported.getSceneEntitySnapshot("john_neutral_body_default");
        assertNotNull(snap);
        assertEquals(1500.0, snap.x(), 0.001);
        assertEquals(960.0, snap.runtimeBaseX(), 0.001);
    }

    @Test
    void orbitAnchoredRotationExportsPivotInsteadOfArcMove() {
        AnimationProject project = new AnimationProject();
        EntityTrack head = project.getOrCreateTrack("head");
        head.addKeyframe(PropertyType.X, new Keyframe(0, 500, Easing.Type.LINEAR));
        head.addKeyframe(PropertyType.X, new Keyframe(1000, 540, Easing.Type.LINEAR));
        head.addKeyframe(PropertyType.Y, new Keyframe(0, 300, Easing.Type.LINEAR));
        head.addKeyframe(PropertyType.Y, new Keyframe(1000, 260, Easing.Type.LINEAR));
        head.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0, Easing.Type.LINEAR));
        head.addKeyframe(PropertyType.ROTATION, new Keyframe(1000, 25, Easing.Type.LINEAR));

        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "head", "sprite", "assets/characters/hero/head.png",
            500, 300, 200, 100, 0.5, 0.5, 0, true, 1.0
        )));
        project.setOrbitAnchor("head", 520, 280);

        String exported = CodeExporter.export(project);

        assertFalse(exported.contains("move \"head\""),
            "Orbit-anchored rotation should not export arc X/Y moves:\n" + exported);
        assertTrue(exported.contains("pivot \"head\""));
        assertTrue(exported.contains("ox: 0.6"));
        assertTrue(exported.contains("oy: 0.3"));
        assertTrue(exported.contains("rotate \"head\""));

        String named = CodeExporter.exportNamed(project, "head_orbit");
        assertTrue(named.contains("@jvn-puppeteer-key target=head kind=entity prop=x"));
        assertTrue(named.contains("@jvn-puppeteer-key target=head kind=entity prop=y"));

        AnimationProject imported = CodeImporter.importCode("head_orbit", named);
        EntityTrack importedHead = imported.getTrack("head");
        assertNotNull(importedHead);
        assertEquals(540.0, importedHead.getValueAt(PropertyType.X, 1000), 0.001);
        assertEquals(260.0, importedHead.getValueAt(PropertyType.Y, 1000), 0.001);
        assertArrayEquals(new double[]{520.0, 280.0}, imported.getOrbitAnchor("head"), 0.001);
    }

    @Test
    void exportedGroupMirrorSeedsSnapshotPivotForVnLayerProxy() {
        AnimationProject project = new AnimationProject();
        EntityGroup group = project.getOrCreateGroup("john_neutral");
        group.getGroupTrack().addKeyframe(PropertyType.MIRROR_X, new Keyframe(0, 0, Easing.Type.LINEAR));
        group.getGroupTrack().addKeyframe(PropertyType.MIRROR_X, new Keyframe(500, 1, Easing.Type.LINEAR));

        EntityTrack body = project.getOrCreateTrack("john_neutral_body_default");
        project.addEntityToGroup("john_neutral_body_default", "john_neutral");
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "john_neutral_body_default", "sprite",
            "assets/characters/john_doe/body/John_Doe_body_-_default.png",
            960, 1080, 734.4, 918, 0.5, 1.0, 0, true, 1.0
        )));

        String exported = CodeExporter.export(project);

        assertTrue(exported.contains("pivot \"john_neutral_body_default\""),
            "Group mirror export must seed the VN proxy pivot from the Puppeteer snapshot:\n" + exported);
        assertTrue(exported.contains("ox: 0.5"), exported);
        assertTrue(exported.contains("oy: 1"), exported);
        assertTrue(exported.contains("scale \"john_neutral_body_default\""), exported);

        TimelineData parsed = TimelineDataParser.parse("john_group_mirror", exported);
        TimelineData.Track parsedBody = parsed.getTrack("john_neutral_body_default");
        assertNotNull(parsedBody);
        assertEquals(0.5, parsedBody.getValueAt(TimelineData.Property.PIVOT_X, 0), 0.001);
        assertEquals(1.0, parsedBody.getValueAt(TimelineData.Property.PIVOT_Y, 0), 0.001);
        assertEquals(-1.0, parsedBody.getValueAt(TimelineData.Property.SCALE_X, 500), 0.001);
        assertFalse(body.hasKeyframes(PropertyType.PIVOT_X),
            "The runtime pivot seed should not require authoring a local pivot keyframe");
    }

    @Test
    void exportedGroupMirrorWithOffsetVisualPivotMatchesRuntimeLayerMath() {
        double snapshotX = 960.0;
        double snapshotY = 1080.0;
        double width = 734.4;
        double height = 918.0;
        double originX = 0.5;
        double originY = 1.0;
        double visualPivotOffset = 6.8109675;
        double visualMinX = snapshotX - originX * width;
        double visualMaxX = 2.0 * (snapshotX + visualPivotOffset) - visualMinX;

        AnimationProject project = new AnimationProject();
        EntityGroup group = project.getOrCreateGroup("john_neutral");
        group.getGroupTrack().addKeyframe(PropertyType.MIRROR_X, new Keyframe(0, 0, Easing.Type.LINEAR));
        group.getGroupTrack().addKeyframe(PropertyType.MIRROR_X, new Keyframe(500, 1, Easing.Type.LINEAR));

        project.getOrCreateTrack("john_neutral_body_default");
        project.addEntityToGroup("john_neutral_body_default", "john_neutral");
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "john_neutral_body_default", "sprite",
            "assets/characters/john_doe/body/John_Doe_body_-_default.png",
            snapshotX,
            snapshotY,
            width,
            height,
            originX,
            originY,
            0,
            true,
            1.0,
            visualMinX,
            snapshotY - height,
            visualMaxX,
            snapshotY
        )));

        String exported = CodeExporter.export(project);

        assertTrue(exported.contains("pivot \"john_neutral_body_default\""), exported);
        assertTrue(exported.contains("x: 13.621935"), exported);
        assertTrue(exported.contains("sx: -1"), exported);

        TimelineData parsed = TimelineDataParser.parse("john_offset_group_mirror", exported);
        TimelineData.Track parsedBody = parsed.getTrack("john_neutral_body_default");
        assertNotNull(parsedBody);
        double exportedOffsetX = parsedBody.getValueAt(TimelineData.Property.X, 500);
        double exportedScaleX = parsedBody.getValueAt(TimelineData.Property.SCALE_X, 500);
        double exportedOriginX = parsedBody.getValueAt(TimelineData.Property.PIVOT_X, 0);

        double runtimeLeftDelta = exportedOffsetX + exportedOriginX * width * (1.0 - exportedScaleX);
        double puppeteerPivotX = snapshotX + visualPivotOffset * (1.0 - exportedScaleX);
        double puppeteerLeftDelta = (puppeteerPivotX - originX * width * exportedScaleX)
            - (snapshotX - originX * width);
        assertEquals(puppeteerLeftDelta, runtimeLeftDelta, 0.000001);
    }

    @Test
    void exportedRuntimeCodePreservesInitialNonDefaultKeyframesWhenParsedInline() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(750);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 40, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.X, new Keyframe(500, 140, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 15, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(500, 45, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1.25, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(500, 1.5, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.VISIBILITY, new Keyframe(250, 0, Easing.Type.LINEAR));

        String exported = CodeExporter.export(project);
        TimelineData parsed = TimelineDataParser.parse("inline_export", exported);
        TimelineData registered = project.toTimelineData("registered");
        TimelineData.Track parsedHero = parsed.getTrack("hero");
        TimelineData.Track registeredHero = registered.getTrack("hero");
        assertNotNull(parsedHero);
        assertNotNull(registeredHero);

        assertEquals(40.0, parsedHero.getValueAt(TimelineData.Property.X, 0), 0.001);
        assertEquals(90.0, parsedHero.getValueAt(TimelineData.Property.X, 250), 0.001);
        assertEquals(140.0, parsedHero.getValueAt(TimelineData.Property.X, 500), 0.001);
        assertEquals(15.0, parsedHero.getValueAt(TimelineData.Property.ROTATION, 0), 0.001);
        assertEquals(30.0, parsedHero.getValueAt(TimelineData.Property.ROTATION, 250), 0.001);
        assertEquals(1.25, parsedHero.getValueAt(TimelineData.Property.SCALE_X, 0), 0.001);
        assertEquals(0.0, parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 0), 0.001);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.X, 250),
            parsedHero.getValueAt(TimelineData.Property.X, 250), 0.001);
        assertEquals(750.0, parsed.getDurationMs(), 0.001);
    }

    @Test
    void exportedRuntimeCodeSeedsVisibilityTogglesWhenParsedInline() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(300, 0, Easing.Type.LINEAR, Easing.Interpolation.HOLD));

        String exported = CodeExporter.export(project);
        TimelineData parsed = TimelineDataParser.parse("inline_visibility_export", exported);
        TimelineData registered = project.toTimelineData("registered_visibility");
        TimelineData.Track parsedHero = parsed.getTrack("hero");
        TimelineData.Track registeredHero = registered.getTrack("hero");
        assertNotNull(parsedHero);
        assertNotNull(registeredHero);

        assertTrue(exported.contains("interp: hold"));
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 0),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 0), 0.001);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 299),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 299), 0.001);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 300),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 300), 0.001);
    }

    @Test
    void exportedRuntimeCodeFlattensInheritedGroupVisibilityWhenParsedInline() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        assertNotNull(hero);
        EntityGroup group = project.getOrCreateGroup("rig");
        group.getGroupTrack().addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 1, Easing.Type.LINEAR));
        group.getGroupTrack().addKeyframe(PropertyType.VISIBILITY,
            new Keyframe(300, 0, Easing.Type.LINEAR, Easing.Interpolation.HOLD));
        project.addEntityToGroup("hero", "rig");

        String exported = CodeExporter.export(project);
        TimelineData parsed = TimelineDataParser.parse("inline_group_visibility_export", exported);
        TimelineData registered = project.toTimelineData("registered_group_visibility");
        TimelineData.Track parsedHero = parsed.getTrack("hero");
        TimelineData.Track registeredHero = registered.getTrack("hero");
        assertNotNull(parsedHero);
        assertNotNull(registeredHero);

        assertTrue(exported.contains("visible \"hero\""));
        assertFalse(exported.contains("visible \"rig\""),
            "Group visibility should be flattened onto runtime entity tracks:\n" + exported);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 0),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 0), 0.001);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 299),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 299), 0.001);
        assertEquals(registeredHero.getValueAt(TimelineData.Property.VISIBILITY, 300),
            parsedHero.getValueAt(TimelineData.Property.VISIBILITY, 300), 0.001);
    }

    @Test
    void exportedRuntimeCodeTweensCustomPropertiesWhenParsedInline() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.BRIGHTNESS, new Keyframe(0, 1.4, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.BRIGHTNESS, new Keyframe(400, 0.6, Easing.Type.LINEAR));
        hero.addCustomKeyframe("color.m04", new Keyframe(0, 0.1, Easing.Type.LINEAR));
        hero.addCustomKeyframe("color.m04", new Keyframe(400, 0.5, Easing.Type.LINEAR));

        String exported = CodeExporter.export(project);
        TimelineData parsed = TimelineDataParser.parse("inline_custom_export", exported);
        TimelineData.Track parsedHero = parsed.getTrack("hero");
        assertNotNull(parsedHero);

        assertTrue(exported.contains("brightness \"hero\""));
        assertTrue(exported.contains("property \"hero\""));
        assertFalse(exported.contains("property {\n"),
            "Entity custom properties must not be duplicated onto the camera track:\n" + exported);
        assertEquals(1.4, parsedHero.getCustomValueAt("effect.brightness", 0, 1.0), 0.001);
        assertEquals(1.0, parsedHero.getCustomValueAt("effect.brightness", 200, 1.0), 0.001);
        assertEquals(0.6, parsedHero.getCustomValueAt("effect.brightness", 400, 1.0), 0.001);
        assertEquals(0.3, parsedHero.getCustomValueAt("color.m04", 200, 0.0), 0.001);
    }

    @Test
    void exportFormattingIsDeterministic() {
        AnimationProject project = new AnimationProject();
        project.setName("deterministic");
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.X, new Keyframe(0, 0, Easing.Type.LINEAR));
        track.addKeyframe(PropertyType.X, new Keyframe(500, 100, Easing.Type.EASE_OUT_QUAD));
        track.addKeyframe(PropertyType.Y, new Keyframe(0, 0, Easing.Type.LINEAR));
        track.addKeyframe(PropertyType.Y, new Keyframe(500, 50, Easing.Type.EASE_OUT_QUAD));

        String export1 = CodeExporter.export(project);
        String export2 = CodeExporter.export(project);
        assertEquals(export1, export2, "Export output should be deterministic");
    }

    @Test
    void exportXOnlyMoveDoesNotEmitY() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.X, new Keyframe(0, 0, Easing.Type.LINEAR));
        track.addKeyframe(PropertyType.X, new Keyframe(500, -1684.8, Easing.Type.EASE_OUT_QUAD));

        String exported = CodeExporter.export(project);

        assertTrue(exported.contains("x: -1684.8"));
        assertFalse(exported.contains("y:"));
    }

    @Test
    void multiActionWithWaitRoundTrip() {
        String original = """
            timeline {
              move "a" {
                x: 100
                dur: 200
              }
              wait 200
              fade "a" {
                alpha: 0.5
                dur: 300
              }
              wait 100
              scale "a" {
                x: 2.0
                y: 2.0
                dur: 150
                easing: ease_in_out_cubic
              }
            }
            """;

        AnimationProject p = CodeImporter.importCode("rt_multi", original);
        assertNotNull(p);
        EntityTrack t = p.getTrack("a");
        assertNotNull(t);
        assertTrue(t.hasKeyframes(PropertyType.X));
        assertTrue(t.hasKeyframes(PropertyType.ALPHA));
        assertTrue(t.hasKeyframes(PropertyType.SCALE_X));
        assertTrue(t.hasKeyframes(PropertyType.SCALE_Y));

        // Values at endpoints
        assertEquals(100.0, t.getValueAt(PropertyType.X, 200), 0.5);
        assertEquals(0.5, t.getValueAt(PropertyType.ALPHA, 500), 0.1);
        assertEquals(2.0, t.getValueAt(PropertyType.SCALE_X, 600 + 150), 0.5);
    }

    @Test
    void interpolationControlModesRoundTrip() {
        String original = """
            timeline {
              move "hero" {
                x: 100
                dur: 200
                interp: hold
              }
            }
            """;

        AnimationProject p1 = CodeImporter.importCode("rt_interp", original);
        EntityTrack t1 = p1.getTrack("hero");
        assertNotNull(t1);
        assertEquals(0.0, t1.getValueAt(PropertyType.X, 100), 0.001);
        assertEquals(100.0, t1.getValueAt(PropertyType.X, 200), 0.001);

        String exported = CodeExporter.export(p1);
        assertTrue(exported.contains("interp: hold"));

        AnimationProject p2 = CodeImporter.importCode("rt_interp_2", exported);
        EntityTrack t2 = p2.getTrack("hero");
        assertNotNull(t2);
        assertEquals(0.0, t2.getValueAt(PropertyType.X, 100), 0.001);
        assertEquals(100.0, t2.getValueAt(PropertyType.X, 200), 0.001);
    }

    @Test
    void springAndNamedCurvesRoundTrip() {
        String original = """
            timeline {
              move "hero" {
                x: 220
                dur: 300
                easing: spring(220, 24, 1.0, 0)
              }
              wait 300
              move "hero" {
                x: 480
                dur: 260
                easing: hero_pop
              }
            }
            """;

        AnimationProject project = CodeImporter.importCode("rt_spring_named", original);
        EntityTrack hero = project.getTrack("hero");
        assertNotNull(hero);

        String exported = CodeExporter.export(project);
        assertTrue(exported.contains("easing: spring(220, 24, 1, 0)"));
        assertTrue(exported.contains("easing: hero_pop"));

        AnimationProject roundTripped = CodeImporter.importCode("rt_spring_named_2", exported);
        EntityTrack hero2 = roundTripped.getTrack("hero");
        assertNotNull(hero2);
        assertEquals(hero.getKeyframes(PropertyType.X).get(1).getEasing(), hero2.getKeyframes(PropertyType.X).get(1).getEasing());
        assertEquals(hero.getKeyframes(PropertyType.X).get(1).getEasingParams()[0],
            hero2.getKeyframes(PropertyType.X).get(1).getEasingParams()[0], 0.001);
        assertEquals(Easing.Type.HERO_POP, hero2.getKeyframes(PropertyType.X).get(2).getEasing());
    }

    @Test
    void dialogueMarkerExportsAsCommentOnlyWithNoRuntimeEvent() {
        AnimationProject project = new AnimationProject();
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", "Aria");
        payload.put("text", "Wait, look out!");
        project.addEditorEventCue(new EditorEventCue(1200, "dialogue_marker", payload));

        String exported = CodeExporter.exportNamed(project, "cue_test");

        assertTrue(exported.contains("@jvn-puppeteer-cue"), "should emit round-trip metadata comment");
        assertTrue(exported.contains("time=1200"), "metadata should carry the cue time");
        assertTrue(exported.contains("// cue:"), "should emit a human-readable inline comment");
        assertFalse(exported.contains("event \"dialogue_marker\""), "dialogue markers must never become a fired DSL event");

        // Confirm the parser sees zero event cues from this export (no runtime footprint).
        TimelineData parsed = TimelineDataParser.parse("cue_test", exported);
        assertTrue(parsed.getEventCues().isEmpty(), "dialogue markers must not appear as TimelineData.EventCue");
    }

    @Test
    void dialogueMarkerRoundTripsThroughMetadataAloneWithNoOtherEditorModel() {
        AnimationProject project = new AnimationProject();
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", "Aria");
        payload.put("text", "Wait, look out!");
        payload.put("id", "intro_beat_3");
        project.addEditorEventCue(new EditorEventCue(1200, "dialogue_marker", payload));

        String exported = CodeExporter.exportNamed(project, "cue_only");
        AnimationProject imported = CodeImporter.importCode("cue_only", exported);

        List<EditorEventCue> cues = imported.getEditorEventCues();
        assertEquals(1, cues.size());
        EditorEventCue cue = cues.get(0);
        assertEquals("dialogue_marker", cue.getType());
        assertEquals(1200.0, cue.getTimeMs(), 0.5);
        assertEquals("Aria", cue.getPayloadValue("speaker"));
        assertEquals("Wait, look out!", cue.getPayloadValue("text"));
        assertEquals("intro_beat_3", cue.getPayloadValue("id"));
    }

    @Test
    void dialogueMarkerRoundTripsAlongsideOtherEditorModel() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 100, Easing.Type.LINEAR));
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", "Bo");
        payload.put("text", "Hello there");
        project.addEditorEventCue(new EditorEventCue(400, "dialogue_marker", payload));

        String exported = CodeExporter.exportNamed(project, "cue_and_track");
        AnimationProject imported = CodeImporter.importCode("cue_and_track", exported);

        assertNotNull(imported.getTrack("hero"));
        List<EditorEventCue> cues = imported.getEditorEventCues();
        assertEquals(1, cues.size());
        assertEquals("Bo", cues.get(0).getPayloadValue("speaker"));
    }

    @Test
    void dialogueMarkerWithBlankIdRoundTripsWithEmptyId() {
        AnimationProject project = new AnimationProject();
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", "Nio");
        payload.put("text", "No id set here");
        // No "id" key at all -- this is the exact path UI-created cues take
        // (TimelinePanel.addDialogueCueAtPlayhead never sets an id).
        project.addEditorEventCue(new EditorEventCue(300, "dialogue_marker", payload));

        String exported = CodeExporter.exportNamed(project, "cue_blank_id");
        assertFalse(exported.contains("id="), "metadata line should omit the id attribute when blank/absent");

        AnimationProject imported = CodeImporter.importCode("cue_blank_id", exported);
        List<EditorEventCue> cues = imported.getEditorEventCues();
        assertEquals(1, cues.size());
        EditorEventCue cue = cues.get(0);
        assertEquals("", cue.getPayloadValue("id"), "id should round-trip as empty string when absent");
        assertEquals("Nio", cue.getPayloadValue("speaker"));
        assertEquals("No id set here", cue.getPayloadValue("text"));
    }

    @Test
    void dialogueMarkerWithEmbeddedNewlineSanitizesInlineCommentButPreservesMetadata() {
        AnimationProject project = new AnimationProject();
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", "Aria");
        payload.put("text", "Wait, look out!\nGet down now!");
        project.addEditorEventCue(new EditorEventCue(600, "dialogue_marker", payload));

        String exported = CodeExporter.exportNamed(project, "cue_newline");

        // The human-readable "// cue: ..." comment line must be a single clean
        // line with no bare, unescaped newline breaking it into an uncommented
        // line outside any timeline {} block.
        String[] lines = exported.split("\n", -1);
        boolean foundCleanCueComment = false;
        for (String line : lines) {
            if (line.startsWith("// cue:")) {
                assertFalse(line.contains("\r"), "inline cue comment must not contain a carriage return");
                foundCleanCueComment = true;
            }
        }
        assertTrue(foundCleanCueComment, "should emit a // cue: inline comment line");
        // No line derived from the raw text may appear uncommented.
        assertFalse(exported.lines().anyMatch(line -> line.equals("Get down now!")),
            "the second physical line of the text must not leak out as a bare uncommented line");

        // The machine-readable metadata line must still carry the original
        // multi-line text intact via URL-encoding, unaffected by the comment fix.
        AnimationProject imported = CodeImporter.importCode("cue_newline", exported);
        List<EditorEventCue> cues = imported.getEditorEventCues();
        assertEquals(1, cues.size());
        assertEquals("Wait, look out!\nGet down now!", cues.get(0).getPayloadValue("text"),
            "machine-readable metadata must round-trip the original text with the newline intact");
    }

    @Test
    void roundingCombinedCoordinatesDoesNotDetachAnUneditedRig() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack rig = project.getOrCreateGroup("rig").getGroupTrack();
        EntityTrack hero = project.getOrCreateTrack("hero");
        rig.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        rig.addKeyframe(PropertyType.X, new Keyframe(1000, 140.65432147));
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 30.12345647));
        project.addEntityToGroup("hero", "rig");
        String exported = CodeExporter.exportNamed(project, "rigged");
        String older = exported.replace(" precision=full", "")
            .replace("140.65432147", "140.654321").replace("30.12345647", "30.123456");
        for (String code : List.of(exported, older)) {
            AnimationProject imported = CodeImporter.importCode("rigged", code);
            assertEquals("rig", imported.getTrack("hero").getParentGroupName());
        }
        String edited = replaceOnce(exported, "x: 170.777778\n", "x: 170.778\n");
        AnimationProject imported = CodeImporter.importCode("rigged", edited);
        assertEquals(170.778, imported.computeValueAt("hero", PropertyType.X, 1000), 1e-7);
    }

    @Test
    void importKeepsFineEditsEvenAtLargeCoordinates() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 1000));
        String original = CodeExporter.exportNamed(project, "edit");
        for (String value : List.of("1000.005", "1000.00001")) {
            String edited = replaceOnce(original, "x: 1000\n", "x: " + value + "\n");
            AnimationProject imported = CodeImporter.importCode("edit", edited);
            assertEquals(Double.parseDouble(value), imported.getTrack("hero").getValueAt(PropertyType.X, 1000), 1e-7);
            assertTrue(CodeExporter.exportNamed(imported, "edit").contains("x: " + value + "\n"));
        }
    }

    @Test
    void handEditedMovesAreRelativeToTheEntitysPlaceInTheScene() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 200, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 300, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.Y, new Keyframe(0, 360, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.Y, new Keyframe(1000, 500, Easing.Type.LINEAR));
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "hero", "sprite", "hero.png", 200, 360, 100, 100, 0.5, 1.0, 0, true, 1.0)));
        String exported = CodeExporter.exportNamed(project, "edit");

        String edited = replaceOnce(replaceOnce(exported, "x: 100\n", "x: 70\n"), "y: 140\n", "y: 250\n");
        EntityTrack imported = CodeImporter.importCode("edit", edited).getTrack("hero");

        assertEquals(270, imported.getValueAt(PropertyType.X, 1000), 1e-6);
        assertEquals(610, imported.getValueAt(PropertyType.Y, 1000), 1e-6);
        assertEquals(360, imported.getValueAt(PropertyType.Y, 0), 1e-6);
    }

    @Test
    void exportedDecimalsDoNotDependOnTheComputersLanguage() {
        AnimationProject project = new AnimationProject();
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(1000, 1.5, Easing.Type.LINEAR));
        java.util.Locale before = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY);
            String exported = CodeExporter.exportNamed(project, "decimals");
            assertTrue(exported.contains("sx: 1.5\n"), exported);
            assertEquals(1.5, CodeImporter.importCode("decimals", exported)
                .getTrack("hero").getValueAt(PropertyType.SCALE_X, 1000), 1e-9);
        } finally {
            java.util.Locale.setDefault(before);
        }
    }

    @Test
    void handEditedValuesTimesAndDeletionsReplaceTheMetadata() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        project.setSceneEntitySnapshots(java.util.List.of(new AnimationProject.SceneEntitySnapshot(
            "hero", "sprite", "hero.png", 640, 360, 100, 200, 0.5, 1.0, 0, true, 1.0)));
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 640));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 740));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0));
        hero.addKeyframe(PropertyType.ROTATION, new Keyframe(1000, 45, Easing.Type.EASE_OUT_QUAD));
        String exported = CodeExporter.exportNamed(project, "edit");

        AnimationProject moved = CodeImporter.importCode("edit", replaceOnce(exported, "x: 100\n", "x: 250\n"));
        assertEquals(640, moved.getTrack("hero").getValueAt(PropertyType.X, 0), 0.001);
        assertEquals(890, moved.getTrack("hero").getValueAt(PropertyType.X, 1000), 0.001);
        assertEquals(Easing.Type.EASE_OUT_QUAD,
            moved.getTrack("hero").getKeyframes(PropertyType.ROTATION).get(1).getEasing());

        AnimationProject longer = CodeImporter.importCode("edit",
            exported.replace("dur: 1000", "dur: 1500").replace("wait 1000", "wait 1500"));
        assertEquals(1500, longer.getTotalDurationMs(), 0.001);
        assertEquals(740, longer.getTrack("hero").getValueAt(PropertyType.X, 1500), 0.001);

        AnimationProject deleted = CodeImporter.importCode("edit",
            exported.replaceAll("rotate \"hero\" \\{[^}]*\\}", ""));
        assertFalse(deleted.getTrack("hero").hasKeyframes(PropertyType.ROTATION));
        assertTrue(deleted.getTrack("hero").hasKeyframes(PropertyType.X));
    }

    @Test
    void handEditedGroupMemberMovesAsWrittenAndLeavesOthersGrouped() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(500);
        EntityGroup rig = project.getOrCreateGroup("rig");
        rig.getGroupTrack().addKeyframe(PropertyType.X, new Keyframe(0, 0));
        rig.getGroupTrack().addKeyframe(PropertyType.X, new Keyframe(500, 40));
        for (String name : new String[] {"hand", "foot"}) {
            EntityTrack part = project.getOrCreateTrack(name);
            part.addKeyframe(PropertyType.X, new Keyframe(0, 0));
            part.addKeyframe(PropertyType.X, new Keyframe(500, "hand".equals(name) ? 10 : 20));
            project.addEntityToGroup(name, "rig");
        }
        String exported = CodeExporter.exportNamed(project, "rigged");

        AnimationProject imported = CodeImporter.importCode("rigged", replaceOnce(exported, "x: 50\n", "x: 300\n"));

        assertEquals(300, imported.computeValueAt("hand", PropertyType.X, 500), 0.001);
        assertFalse(imported.getTrack("hand").hasParent());
        assertEquals("rig", imported.getTrack("foot").getParentGroupName());
        assertEquals(60, imported.computeValueAt("foot", PropertyType.X, 500), 0.001);
    }

    @Test
    void handEditedCameraReplacesTheMetadata() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(500);
        EntityTrack camera = project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
        camera.addKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(0, 1));
        camera.addKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(500, 2));
        String exported = CodeExporter.exportNamed(project, "camera");

        AnimationProject imported = CodeImporter.importCode("camera", replaceOnce(exported, "zoom: 2\n", "zoom: 3\n"));

        assertEquals(3, imported.getTrack(TimelinePanel.RUNTIME_CAMERA_TARGET)
            .getValueAt(PropertyType.CAMERA_ZOOM, 500), 0.001);
    }

    @Test
    void uneditedExportOfAComplexRigImportsUnchanged() {
        AnimationProject project = new AnimationProject();
        project.setName("rig");
        project.setTotalDurationMs(1234.567);
        project.setSceneEntitySnapshots(java.util.List.of(
            new AnimationProject.SceneEntitySnapshot("hand", "sprite", "h.png", 640.12, 360.34, 100, 200, 0.5, 1.0, 0, true, 1.0),
            new AnimationProject.SceneEntitySnapshot("arm", "sprite", "a.png", 600, 300, 100, 200, 0.5, 0.5, 0, true, 1.0)));
        for (String name : new String[] {"outer", "inner"}) {
            EntityTrack group = project.getOrCreateGroup(name).getGroupTrack();
            group.addKeyframe(PropertyType.X, new Keyframe(0, 0));
            group.addKeyframe(PropertyType.X, new Keyframe(700.333, 40.98765, Easing.Type.EASE_OUT_QUAD));
            group.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0));
            group.addKeyframe(PropertyType.ROTATION, new Keyframe(1200, 33.33333, Easing.Type.EASE_IN_OUT_CUBIC));
            group.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1));
            group.addKeyframe(PropertyType.SCALE_X, new Keyframe(900, 1.23456));
        }
        project.addGroupToGroup("inner", "outer");
        for (String name : new String[] {"hand", "arm"}) {
            EntityTrack part = project.getOrCreateTrack(name);
            part.addKeyframe(PropertyType.X, new Keyframe(0, 640.12));
            part.addKeyframe(PropertyType.X, new Keyframe(333.333, 712345.6789, Easing.Type.EASE_IN_QUAD));
            part.addKeyframe(PropertyType.Y, new Keyframe(0, 360.34));
            part.addKeyframe(PropertyType.Y, new Keyframe(800, -20.5));
            part.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 0));
            part.addKeyframe(PropertyType.ALPHA, new Keyframe(500, 0.77777));
            part.addKeyframe(PropertyType.ROTATION, new Keyframe(100, 5));
            part.addKeyframe(PropertyType.ROTATION, new Keyframe(600, -45));
            part.addCustomKeyframe("glow", new Keyframe(0, 0));
            part.addCustomKeyframe("glow", new Keyframe(500, 1.5));
            project.addEntityToGroup(name, "inner");
        }
        project.setOrbitAnchor("hand", 620, 340);
        EntityTrack camera = project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
        camera.addKeyframe(PropertyType.CAMERA_X, new Keyframe(0, 0));
        camera.addKeyframe(PropertyType.CAMERA_X, new Keyframe(400, 55.5));

        for (boolean nested : new boolean[] {false, true}) {
            String exported = CodeExporter.exportNamed(project, "rig", nested);
            AnimationProject imported = CodeImporter.importCode("rig", exported);

            for (String name : new String[] {"hand", "arm"}) {
                assertEquals("inner", imported.getTrack(name).getParentGroupName(), "nested " + nested);
                for (PropertyType property : project.getTrack(name).getAnimatedProperties()) {
                    var expected = project.getTrack(name).getKeyframes(property);
                    var actual = imported.getTrack(name).getKeyframes(property);
                    assertEquals(expected.size(), actual.size(), name + " " + property + " nested " + nested);
                    for (int i = 0; i < expected.size(); i++) {
                        assertEquals(expected.get(i).getTimeMs(), actual.get(i).getTimeMs(), 0.001);
                        assertEquals(expected.get(i).getValue(), actual.get(i).getValue(), 0.001);
                    }
                }
            }
            assertNotNull(imported.getOrbitAnchor("hand"));
            assertEquals(exported, CodeExporter.exportNamed(imported, "rig", nested));
        }
    }

    private static String replaceOnce(String text, String from, String to) {
        assertEquals(1, text.split(java.util.regex.Pattern.quote(from), -1).length - 1, text);
        return text.replace(from, to);
    }

    @Test
    void audioChannelAndFadeInRoundTrip() {
        AnimationProject project = new AnimationProject();
        project.setName("voice");
        AudioCue voice = new AudioCue(0, "assets/voice/hello.ogg", "voice");
        voice.setFadeIn(true);
        voice.setFadeDurationMs(250);
        project.addAudioCue(voice);
        project.addAudioCue(new AudioCue(100, "assets/sfx/click.wav", "sound"));

        for (String code : java.util.List.of(CodeExporter.export(project), CodeExporter.exportCompact(project))) {
            // Without the metadata comments, only the timeline code itself is read.
            String bare = code.lines().filter(line -> !line.strip().startsWith("//"))
                .collect(java.util.stream.Collectors.joining("\n"));
            AnimationProject read = CodeImporter.importCode("voice", bare);
            assertEquals("voice", read.getAudioCues().get(0).getChannel());
            assertTrue(read.getAudioCues().get(0).isFadeIn());
            assertEquals(250.0, read.getAudioCues().get(0).getFadeDurationMs(), 0.001);
            assertEquals("sound", read.getAudioCues().get(1).getChannel());
            assertFalse(read.getAudioCues().get(1).isFadeIn());
        }
    }

    @Test
    void axesWithTheirOwnEasingAndTimesPlayInTheGameAsInThePreview() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 0, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 100, Easing.Type.EASE_IN_QUAD));
        hero.addKeyframe(PropertyType.Y, new Keyframe(0, 0, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.Y, new Keyframe(1000, 100, Easing.Type.EASE_OUT_QUAD));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_X, new Keyframe(1000, 2, Easing.Type.EASE_IN_QUAD));
        hero.addKeyframe(PropertyType.SCALE_Y, new Keyframe(0, 1, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.SCALE_Y, new Keyframe(400, 3, Easing.Type.EASE_OUT_QUAD));

        TimelineData game = TimelineDataParser.parse("arc", CodeExporter.export(project));

        TimelineData.Track track = game.getTrack("hero");
        for (double time = 0; time <= 1000; time += 50) {
            assertEquals(hero.getValueAt(PropertyType.X, time), track.getValueAt(TimelineData.Property.X, time), 0.01);
            assertEquals(hero.getValueAt(PropertyType.Y, time), track.getValueAt(TimelineData.Property.Y, time), 0.01);
            assertEquals(hero.getValueAt(PropertyType.SCALE_X, time),
                track.getValueAt(TimelineData.Property.SCALE_X, time), 0.01);
            assertEquals(hero.getValueAt(PropertyType.SCALE_Y, time),
                track.getValueAt(TimelineData.Property.SCALE_Y, time), 0.01);
        }
    }

    @Test
    void codeFromOlderVersionsThatJoinedTheAxesStillRestoresTheProject() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 0, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 100, Easing.Type.EASE_IN_QUAD));
        hero.addKeyframe(PropertyType.Y, new Keyframe(0, 0, Easing.Type.LINEAR));
        hero.addKeyframe(PropertyType.Y, new Keyframe(400, 100, Easing.Type.EASE_OUT_QUAD));
        String current = CodeExporter.exportEditableInline(project, false);
        String older = current.replace(
            CodeExporter.export(project).substring("timeline {".length()),
            CodeExporter.export(project, false, CodeExporter.Format.JOINED_AXES).substring("timeline {".length()));
        assertNotEquals(current, older);

        for (String code : List.of(current, older)) {
            EntityTrack restored = CodeImporter.importCode("arc", code).getTrack("hero");
            assertEquals(2, restored.getKeyframes(PropertyType.X).size());
            assertEquals(Easing.Type.EASE_IN_QUAD, restored.getKeyframes(PropertyType.X).get(1).getEasing());
            assertEquals(Easing.Type.EASE_OUT_QUAD, restored.getKeyframes(PropertyType.Y).get(1).getEasing());
        }
    }

    @Test
    void codeFromOlderVersionsWithOneEasingPerStretchStillRestoresTheProject() {
        AnimationProject project = projectWithPivotAndGroup();
        String current = CodeExporter.exportEditableInline(project, false);
        String older = current.replace(
            CodeExporter.export(project).substring("timeline {".length()),
            CodeExporter.export(project, false, CodeExporter.Format.ONE_EASING_PER_STRETCH).substring("timeline {".length()));
        assertNotEquals(current, older);

        for (String code : List.of(current, older)) {
            AnimationProject restored = CodeImporter.importCode("rig", code);
            assertEquals("rig", restored.getEntityParentGroupName("arm"));
            for (String entity : List.of("arm", "hero")) {
                List<Keyframe> expected = project.getTrack(entity).getKeyframes(PropertyType.X);
                List<Keyframe> actual = restored.getTrack(entity).getKeyframes(PropertyType.X);
                assertEquals(expected.size(), actual.size(), entity);
                for (int i = 0; i < expected.size(); i++) {
                    assertEquals(expected.get(i).getValue(), actual.get(i).getValue(), 0.0001, entity);
                    assertEquals(expected.get(i).getEasing(), actual.get(i).getEasing(), entity);
                }
            }
        }
    }

    @Test
    void handEditedPivotKeepsTheWrittenMovement() {
        String code = CodeExporter.exportEditableInline(projectWithPivotAndGroup(), false);
        String edited = code.replaceFirst("ox: 0\\.2", "ox: 0.4");
        assertNotEquals(code, edited);

        AnimationProject restored = CodeImporter.importCode("rig", edited);

        assertEquals(0.4, restored.getTrack("hero").getValueAt(PropertyType.PIVOT_X, 0), 0.0001);
        TimelineData before = TimelineDataParser.parse("rig", code);
        TimelineData after = TimelineDataParser.parse("rig", CodeExporter.export(restored));
        for (double time : new double[] {0, 250, 500, 1000}) {
            assertEquals(before.getTrack("hero").getValueAt(TimelineData.Property.X, time),
                after.getTrack("hero").getValueAt(TimelineData.Property.X, time), 0.001);
        }
    }

    /** {@code hero} moves with another pivot than usual, and {@code arm} moves in a group that also moves. */
    private static AnimationProject projectWithPivotAndGroup() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.X, new Keyframe(0, 270));
        hero.addKeyframe(PropertyType.X, new Keyframe(1000, 400, Easing.Type.EASE_IN_QUAD));
        hero.addKeyframe(PropertyType.PIVOT_X, new Keyframe(0, 0.2));
        project.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
            "hero", "sprite", "hero.png", 300, 400, 100, 200, 0.5, 1, 0, true, 1,
            250, 200, 350, 400, 300, 400)));
        project.getOrCreateGroup("rig");
        EntityTrack arm = project.getOrCreateTrack("arm");
        project.addEntityToGroup("arm", "rig");
        arm.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        arm.addKeyframe(PropertyType.X, new Keyframe(500, 100));
        EntityTrack group = project.getGroup("rig").getGroupTrack();
        group.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        group.addKeyframe(PropertyType.X, new Keyframe(1000, 300, Easing.Type.EASE_IN_OUT_CUBIC));
        return project;
    }
}
