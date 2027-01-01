package com.jvn.editor.ui.actioneditor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * Tests for TimelineDiagnostic: value range checks, unknown entities,
 * easing validation, quick-fix suggestions (category G + H).
 */
class TimelineDiagnosticTest {

    @Test
    void detectsOutOfRangeAlpha() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1.5));
        track.addKeyframe(PropertyType.ALPHA, new Keyframe(100, -0.3));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertEquals(2, msgs.size());
        assertTrue(msgs.stream().allMatch(m -> m.severity() == TimelineDiagnostic.Severity.WARNING));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("1.5")));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("-0.3")));
        // Quick fixes should suggest clamped values
        assertTrue(msgs.stream().allMatch(m -> m.quickFix() != null));
    }

    /** The messages have to match what the parser of the game does with the exported code. */
    @Test
    void warnsAboutNamesThatTheGameCantRead() {
        for (String name : List.of("the \"cat\"", "a{b", "it's #1 }")) {
            AnimationProject project = new AnimationProject();
            project.getOrCreateTrack(name).addKeyframe(PropertyType.ALPHA, new Keyframe(0, 0.5));
            project.addAudioCue(new AudioCue(0, name, "sound"));
            project.addEditorEventCue(new EditorEventCue(0, "hide", Map.of("target", name)));
            TimelineData game = TimelineDataParser.parse("test", CodeExporter.export(project));

            long found = TimelineDiagnostic.diagnose(project, null).stream()
                .filter(message -> message.description().contains("can't be exported")).count();

            boolean readable = game.getTrack(name) != null;
            assertEquals(readable ? 0 : 3, found, name);
            assertEquals(readable, !game.getAudioCues().isEmpty(), name);
            assertEquals(readable, !game.getEventCues().isEmpty(), name);
            assertEquals(readable, name.startsWith("it's"));
        }
    }

    @Test
    void warnsAboutPayloadKeysThatTheGameGetsInAnotherForm() {
        Map<String, String> payload = new java.util.TreeMap<>(Map.of("lookAt", "x", "look-at", "x", "look_at", "x"));
        AnimationProject project = new AnimationProject();
        project.addEditorEventCue(new EditorEventCue(0, "custom", payload));
        TimelineData game = TimelineDataParser.parse("test", CodeExporter.export(project));

        List<String> warnings = TimelineDiagnostic.diagnose(project, null).stream()
            .map(TimelineDiagnostic.Message::description).toList();

        assertEquals(java.util.Set.of("lookat", "look_at"), game.getEventCues().get(0).getPayload().keySet());
        assertEquals(List.of("Payload key 'look-at' of the event cue at 0ms can't be exported",
            "Payload key 'lookAt' of the event cue at 0ms reaches the game as 'lookat'"), warnings);
    }

    @Test
    void quotedTextIsNotReadAsACommentOrABlock() {
        AnimationProject project = new AnimationProject();
        project.addAudioCue(new AudioCue(0, "music/take #2.ogg", "sound"));
        project.addEditorEventCue(new EditorEventCue(0, "custom", Map.of("value", "open { // here", "say", "a \"b\" # }")));

        assertEquals(List.of(), TimelineDiagnostic.diagnoseDsl(CodeExporter.export(project)));
    }

    @Test
    void detectsNonPositiveCameraZoom() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("__camera__");
        track.addKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(0, 0.0));
        track.addKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(100, -1.0));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertTrue(msgs.size() >= 2);
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("non-positive")));
    }

    @Test
    void detectsExcessiveCameraZoom() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("__camera__");
        track.addKeyframe(PropertyType.CAMERA_ZOOM, new Keyframe(0, 15.0));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("unusually large")));
    }

    @Test
    void detectsOutOfRangePivot() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.PIVOT_X, new Keyframe(0, 1.5));
        track.addKeyframe(PropertyType.PIVOT_Y, new Keyframe(0, -0.2));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertEquals(2, msgs.size());
        assertTrue(msgs.stream().allMatch(m -> m.quickFix() != null));
    }

    @Test
    void detectsVisibilityTweenAndFractionalVisibility() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.VISIBILITY, new Keyframe(0, 0, Easing.Type.LINEAR, Easing.Interpolation.HOLD));
        track.addKeyframe(PropertyType.VISIBILITY, new Keyframe(500, 0.5, Easing.Type.LINEAR, Easing.Interpolation.TWEEN));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, Set.of("sprite"));

        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("Visibility value 0.5")
                && m.severity() == TimelineDiagnostic.Severity.INFO));
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("Visibility uses TWEEN")
                && m.severity() == TimelineDiagnostic.Severity.WARNING));
    }

    @Test
    void detectsNearZeroScaleAndSubFrameTweens() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1));
        track.addKeyframe(PropertyType.SCALE_X, new Keyframe(8, 0));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, Set.of("sprite"));

        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("Scale X is near zero")));
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("shorter than one 60fps frame")));
    }

    @Test
    void detectsOverlappingKeyframesWithDifferentValues() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.setKeyframes(PropertyType.X, List.of(
            new Keyframe(100, 0),
            new Keyframe(100.5, 80)));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, Set.of("sprite"));

        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("Position X has two different values within 0.5ms")));
    }

    @Test
    void detectsMissingEntity() {
        AnimationProject project = new AnimationProject();
        project.getOrCreateTrack("ghost");

        Set<String> known = Set.of("hero", "guide");
        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, known);
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("ghost") && m.description().contains("not found")));
    }

    @Test
    void doesNotFlagCameraTrackAsMissingEntity() {
        AnimationProject project = new AnimationProject();
        project.getOrCreateTrack("__camera__");

        Set<String> known = Set.of("hero");
        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, known);
        assertTrue(msgs.stream().noneMatch(m ->
            m.description().contains("__camera__") && m.description().contains("not found")));
    }

    @Test
    void detectsEmptyEventCueType() {
        AnimationProject project = new AnimationProject();
        project.addEditorEventCue(new EditorEventCue(100, "", null));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertTrue(msgs.stream().anyMatch(m ->
            m.severity() == TimelineDiagnostic.Severity.ERROR
            && m.description().contains("empty type")));
    }

    @Test
    void detectsEventCuesThatWouldDoNothingAtRuntime() {
        AnimationProject project = new AnimationProject();
        project.addEditorEventCue(new EditorEventCue(100, "expression", java.util.Map.of("target", "hero")));
        project.addEditorEventCue(new EditorEventCue(200, "hide", java.util.Map.of()));
        project.addEditorEventCue(new EditorEventCue(300, "script_call", java.util.Map.of("count", "4")));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);

        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("has no expression or image path")));
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("has no target")));
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("has no handler")));
    }

    @Test
    void layeredExpressionCueDoesNotWarnAsNoOp() {
        AnimationProject project = new AnimationProject();
        project.addEditorEventCue(new EditorEventCue(100, "expression", java.util.Map.of(
            "target", "hero",
            "layers", "body=assets/chars/hero/body.png | face=assets/chars/hero/face_angry.png"
        )));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, Set.of("hero"));

        assertTrue(msgs.stream().noneMatch(m ->
            m.description().contains("has no expression or image path")));
    }

    @Test
    void detectsAudioCueConsistencyProblems() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);

        AudioCue emptyPath = new AudioCue(100, "", "music");
        AudioCue duplicateA = new AudioCue(220, "assets/audio/a.wav", "sound");
        AudioCue duplicateB = new AudioCue(220, "assets/audio/b.wav", "sound");
        AudioCue unknownChannel = new AudioCue(340, "assets/audio/c.wav", "ambience");
        AudioCue fadeWithoutDuration = new AudioCue(420, "assets/audio/d.wav", "music");
        fadeWithoutDuration.setFadeIn(true);
        fadeWithoutDuration.setFadeDurationMs(0);
        AudioCue beyondDuration = new AudioCue(1400, "assets/audio/e.wav", "voice");

        project.addAudioCue(emptyPath);
        project.addAudioCue(duplicateA);
        project.addAudioCue(duplicateB);
        project.addAudioCue(unknownChannel);
        project.addAudioCue(fadeWithoutDuration);
        project.addAudioCue(beyondDuration);

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, null);
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("empty audio path")));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("Multiple audio cues share channel 'sound'")));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("channel 'ambience'")));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("fade-in is enabled")));
        assertTrue(msgs.stream().anyMatch(m -> m.description().contains("exceeds timeline duration")));
    }

    @Test
    void detectsKeyframeBeyondTimelineDuration() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(800);
        EntityTrack track = project.getOrCreateTrack("hero");
        track.addKeyframe(PropertyType.X, new Keyframe(1600, 400));

        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, Set.of("hero"));
        assertTrue(msgs.stream().anyMatch(m ->
            m.description().contains("keyframe") && m.description().contains("exceeds timeline duration")));
    }

    @Test
    void cleanProjectProducesNoDiagnostics() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("hero");
        track.addKeyframe(PropertyType.X, new Keyframe(0, 100));
        track.addKeyframe(PropertyType.Y, new Keyframe(0, 200));
        track.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 0.5));

        Set<String> known = Set.of("hero");
        List<TimelineDiagnostic.Message> msgs = TimelineDiagnostic.diagnose(project, known);
        assertTrue(msgs.isEmpty(), "Clean project should have no diagnostics");
    }

    @Test
    void suggestEasingFindsCloseMatch() {
        assertEquals("linear", TimelineDiagnostic.suggestEasing("linar"));
        assertEquals("ease_out_quad", TimelineDiagnostic.suggestEasing("ease_out_qad"));
        assertNotNull(TimelineDiagnostic.suggestEasing(""));
    }

    @Test
    void suggestEasingRejectsGarbage() {
        assertNull(TimelineDiagnostic.suggestEasing("xyzzyfoobarbaz"));
    }
}
