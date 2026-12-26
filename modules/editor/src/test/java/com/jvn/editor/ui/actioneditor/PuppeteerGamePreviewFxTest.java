package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.EditorApp;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.runtime.RuntimeVnInterop;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Plays the same event cue of one small story in the game and in Puppeteer's preview, and compares the images. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerGamePreviewFxTest {
    /** {@code hero} is made of layers; {@code mia} has one image for each expression. */
    private static final String STORY = """
        @scenario cues
        @background park park.png
        @background beach beach.png
        @character hero "Hero"
        @charlayer hero body body.png
        @charlayer hero eyes eyes.png
        @charlayer hero eyes_happy happy.png
        @charpreset hero neutral $body | $eyes
        @charpreset hero happy $body | $eyes_happy
        @character mia "Mia"
        @charimg mia smile smile.png
        @charimg mia sad sad.png
        @label start
        [background park]
        [show hero left neutral]
        [show mia right smile]
        Narrator: Here.
        [end]
        """;

    @Test
    void withoutCuesBothShowTheScriptsScene() throws Exception {
        assertBothShow(List.of("body.png", "eyes.png", "park.png", "smile.png"), null, Map.of());
    }

    @Test
    void hidingACharacterWithOneImage() throws Exception {
        assertBothShow(List.of("body.png", "eyes.png", "park.png"), "hide", Map.of("target", "mia"));
    }

    @Test
    void changingTheBackgroundById() throws Exception {
        assertBothShow(List.of("beach.png", "body.png", "eyes.png", "smile.png"), "scene", Map.of("id", "beach"));
    }

    @Test
    void hidingACharacterMadeOfLayers() throws Exception {
        assertBothShow(List.of("park.png", "smile.png"), "hide", Map.of("target", "hero"));
    }

    @Test
    void showingAHiddenCharacterMadeOfLayersAgain() throws Exception {
        List<EditorEventCue> cues = List.of(new EditorEventCue(0, "hide", Map.of("target", "hero")),
            new EditorEventCue(1, "show", Map.of("target", "hero")));
        assertEquals(List.of("body.png", "eyes.png", "park.png", "smile.png"), inPreview(cues, 2));
        assertEquals(List.of("park.png", "smile.png"), inPreview(cues, 0));
    }

    @Test
    void changingTheBackgroundByValue() throws Exception {
        assertBothShow(List.of("beach.png", "body.png", "eyes.png", "smile.png"), "scene", Map.of("value", "beach"));
    }

    @Test
    void changingExpressions() throws Exception {
        for (String type : List.of("expression", "show", "replace")) {
            assertBothShow(List.of("body.png", "eyes.png", "park.png", "sad.png"), type,
                Map.of("target", "mia", "value", "sad"));
            assertBothShow(List.of("body.png", "happy.png", "park.png", "smile.png"), type,
                Map.of("target", "hero", "value", "happy"));
        }
    }

    private static void assertBothShow(List<String> expected, String type, Map<String, String> payload) throws Exception {
        EditorEventCue cue = type == null ? null : new EditorEventCue(0, type, payload);
        assertEquals(expected, inGame(cue), "game, " + type + " " + payload);
        assertEquals(expected, inPreview(cue), "preview, " + type + " " + payload);
    }

    /** Plays the code that Puppeteer exports for the cue and returns the images of the story's state, sorted. */
    private static List<String> inGame(EditorEventCue cue) throws Exception {
        Engine engine = new Engine(ApplicationConfig.builder().build());
        VnScene story = new VnScene(new VnScriptParser().parseFromString(STORY));
        RuntimeVnInterop interop = new RuntimeVnInterop(engine);
        story.setInterop(interop);
        engine.scenes().push(story);
        if (cue != null) {
            AnimationProject project = new AnimationProject();
            project.addEditorEventCue(cue);
            interop.handle(new VnExternalCommand("jes_timeline_inline", CodeExporter.export(project)), story);
            story.getState().updateTimelineRunners(1);
        }
        story.getState().updateCharacterAnimations(60_000);

        List<String> images = new ArrayList<>();
        images.add(story.getScenario().getBackground(story.getState().getCurrentBackgroundId()).getImagePath());
        for (var slot : story.getState().getVisibleCharacters().values()) {
            String paths = story.getScenario().getCharacter(slot.getCharacterId()).getExpressionPath(slot.getExpression());
            for (String path : paths.split("\\|")) images.add(path.trim());
        }
        return images.stream().sorted().toList();
    }

    /** Opens the story's line in Puppeteer with the cue and returns the visible images, sorted. */
    private static List<String> inPreview(EditorEventCue cue) throws Exception {
        return inPreview(cue == null ? List.of() : List.of(cue), 0);
    }

    private static List<String> inPreview(List<EditorEventCue> cues, double timeMs) throws Exception {
        List<String> lines = STORY.lines().toList();
        SceneSnapshot snapshot = PuppeteerLauncherPanel.resolveSnapshot(STORY, lines.indexOf("Narrator: Here.") + 1);
        return FxToolkit.runFx(() -> {
            var build = EditorApp.class.getDeclaredMethod("buildSceneFromSnapshot", SceneSnapshot.class);
            build.setAccessible(true);
            var scene = (JesScene2D) build.invoke(new EditorApp(), snapshot);
            var window = new PuppeteerWindow();
            try {
                window.setLaunchSceneSnapshot(snapshot);
                window.setScene(scene);
                cues.forEach(window.project::addEditorEventCue);
                window.project.setPlayheadMs(timeMs);
                window.updatePreview();
                return scene.names().stream().map(scene::find).distinct()
                    .filter(entity -> entity instanceof Sprite2D sprite && sprite.isVisible())
                    .map(entity -> ((Sprite2D) entity).getImagePath()).sorted().toList();
            } finally {
                window.close();
            }
        });
    }
}
