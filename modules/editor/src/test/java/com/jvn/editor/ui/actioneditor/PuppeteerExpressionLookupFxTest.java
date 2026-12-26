package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene2d.Sprite2D;
import com.jvn.editor.EditorApp;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.editor.ui.PuppeteerLauncherPanel.CharacterEntry;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** How the window finds characters, expressions and their images, seen through its dialogs and preview. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerExpressionLookupFxTest {
    private static final String LAYERED = """
        @charlayer hero body body.png
        @charlayer hero eyes eyes.png
        @charlayer hero eyes_happy happy.png
        @charpreset hero neutral $body | $eyes
        @charpreset hero happy $body | $eyes_happy
        [show hero center neutral]
        """;

    @TempDir Path root;

    @Test
    void layeredCharactersComeFromTheStoryAndTheProject() throws Exception {
        Path scripts = Files.createDirectories(root.resolve("scripts/definitions"));
        Files.writeString(scripts.resolve("characters.vns"), """
            @charlayer john body john/body.png
            @charlayer john mouth_open john/open.png
            @charpreset john talking $body | $mouth_open
            """);
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setProjectRoot(root.toFile());
                window.setLaunchSceneSnapshot(layeredSnapshot());

                window.showExpressionKeyframeDialog(null, "happy");
                List<ComboBox<String>> combos = combos(window.overlayDialog);
                assertEquals("hero", combos.get(0).getValue());
                assertTrue(combos.get(0).getItems().containsAll(List.of("hero", "john")));
                assertEquals("happy", combos.get(1).getValue());
                assertEquals(List.of("neutral", "happy"), combos.get(1).getItems());
                assertEquals(Map.of("target", "hero", "value", "happy", "path", "body.png | happy.png",
                    "layers", "body=body.png | eyes_happy=happy.png"),
                    add(window));

                window.showExpressionKeyframeDialog("john_body", null);
                assertEquals(List.of("talking"), combos(window.overlayDialog).get(1).getItems());
                Map<String, String> john = add(window);
                assertEquals("talking", john.get("value"));
                assertTrue(john.get("layers").contains("=john/body.png | "), john.toString());
                assertTrue(john.get("layers").endsWith("=john/open.png"), john.toString());
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test
    void singleAndCompositeImagesComeFromTheStory() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setLaunchSceneSnapshot(new SceneSnapshot(null, null, null, -1,
                    List.of(new CharacterEntry("mia", "left", "smile", 1)), 1, Map.of(),
                    Map.of("mia/smile", "mia/smile.png", "mia/both", "mia/a.png | mia/b.png"),
                    null, -1, null, -1, null));

                window.showExpressionKeyframeDialog("mia_smile", null);
                assertEquals("smile", combos(window.overlayDialog).get(1).getValue());
                assertEquals(Map.of("target", "mia_smile", "value", "smile", "path", "mia/smile.png"), add(window));

                window.showExpressionKeyframeDialog("mia", "both");
                assertEquals(Map.of("target", "mia", "value", "both", "path", "mia/a.png | mia/b.png",
                    "layers", "layer1=mia/a.png | layer2=mia/b.png"), add(window));

                window.setLaunchSceneSnapshot(null);
                window.showExpressionKeyframeDialog("mia", null);
                assertEquals(List.of("neutral"), combos(window.overlayDialog).get(1).getItems());
            } finally {
                window.close();
            }
            return null;
        });
    }

    @Test
    void previewingAnExpressionSwapsTheLayersUntilCleared() throws Exception {
        FxToolkit.runFx(() -> {
            var snapshot = layeredSnapshot();
            var method = EditorApp.class.getDeclaredMethod("buildSceneFromSnapshot", SceneSnapshot.class);
            method.setAccessible(true);
            var scene = (JesScene2D) method.invoke(new EditorApp(), snapshot);
            var window = new PuppeteerWindow();
            try {
                window.setLaunchSceneSnapshot(snapshot);
                window.setScene(scene);
                List<String> before = images(scene);
                window.previewExpression("hero", "happy");
                assertTrue(window.isExpressionPreviewActive());
                assertTrue(images(scene).contains("happy.png"), images(scene).toString());
                assertFalse(images(scene).contains("eyes.png"), images(scene).toString());
                window.clearExpressionPreview();
                assertEquals(before, images(scene));
            } finally {
                window.close();
            }
            return null;
        });
    }

    /** The game puts the cue's path on the sprite that the cue names, whatever other sprites exist. */
    @Test
    void aCueForASpriteChangesOnlyThatSprite() throws Exception {
        for (String type : List.of("expression", "show", "replace")) {
            FxToolkit.runFx(() -> {
                var scene = new JesScene2D();
                for (String name : List.of("hero", "hero_sword", "hero_hat")) {
                    var sprite = new Sprite2D(name + ".png", 10, 10);
                    scene.add(sprite);
                    scene.registerEntity(name, sprite);
                }
                var window = new PuppeteerWindow();
                try {
                    window.setScene(scene);
                    window.project.addEditorEventCue(new EditorEventCue(0, type, Map.of(
                        "target", "hero", "value", "happy", "path", "mine.png", "layers", "sword=other.png")));
                    window.updatePreview();
                    assertEquals(List.of("hero_hat.png", "hero_sword.png", "mine.png"),
                        images(scene).stream().sorted().toList(), type);
                } finally {
                    window.close();
                }
                return null;
            });
        }
    }

    /** A story goes by the names of expressions and backgrounds and ignores a cue's images, so the preview must too. */
    @Test
    void storyCuesShowTheNamedExpressionAndBackground() throws Exception {
        for (String type : List.of("expression", "show", "replace")) {
            Map<String, String> cue = Map.of(
                "target", "hero", "value", "happy", "path", "mine.png", "layers", "body=mine.png | eyes=mine.png");
            assertEquals(List.of("body.png", "happy.png"), previewStory(layeredSnapshot(), type, cue), type);
        }
        var snapshot = new SceneSnapshot(null, "park", null, 1,
            List.of(new CharacterEntry("mia", "left", "smile", 2)), 2,
            Map.of("park", "park.png", "beach", "beach.png"),
            Map.of("mia/smile", "smile.png", "mia/sad", "sad.png"), null, -1, null, -1, null);
        for (String type : List.of("expression", "show", "replace")) {
            assertEquals(List.of("park.png", "sad.png"), previewStory(snapshot, type,
                Map.of("target", "mia", "value", "sad", "path", "mine.png", "layers", "face=mine.png")), type);
        }
        assertEquals(List.of("beach.png", "smile.png"),
            previewStory(snapshot, "scene", Map.of("id", "beach", "path", "mine.png")));
    }

    /** RuntimeTimelineEventInteropTest checks the same cues in the game. */
    @Test
    void hideCueHidesItsCharacterInAStory() throws Exception {
        var snapshot = new SceneSnapshot(null, "park", null, 1,
            List.of(new CharacterEntry("mia", "left", "smile", 2), new CharacterEntry("leo", "right", "calm", 3)), 3,
            Map.of("park", "park.png"), Map.of("mia/smile", "smile.png", "leo/calm", "calm.png"),
            null, -1, null, -1, null);
        assertEquals(List.of("calm.png", "park.png"), previewStory(snapshot, "hide", Map.of("target", "mia")));
    }

    /** RuntimeTimelineEventInteropTest checks the same cues in the game. */
    @Test
    void cuesInASceneApplyOnceThePlayheadReachesThem() throws Exception {
        FxToolkit.runFx(() -> {
            var scene = new JesScene2D();
            for (String name : List.of("bg_room", "john")) {
                var sprite = new Sprite2D(name + ".png", 10, 10);
                scene.add(sprite);
                scene.registerEntity(name, sprite);
            }
            var window = new PuppeteerWindow();
            try {
                window.setScene(scene);
                window.project.addEditorEventCue(new EditorEventCue(200, "hide", Map.of("target", "john")));
                window.project.addEditorEventCue(new EditorEventCue(400, "scene", Map.of("path", "park.png")));
                for (var step : Map.of(
                    100, List.of("bg_room.png", "john.png"),
                    200, List.of("bg_room.png"),
                    400, List.of("park.png")).entrySet()) {
                    window.project.setPlayheadMs(step.getKey());
                    window.updatePreview();
                    assertEquals(step.getValue(), images(scene).stream().sorted().toList(), "at " + step.getKey());
                }
            } finally {
                window.close();
            }
            return null;
        });
    }

    @Test
    void theKeyframeDialogDescribesWhatAStoryWillShow() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setLaunchSceneSnapshot(new SceneSnapshot(null, null, null, -1,
                    List.of(new CharacterEntry("mia", "left", "smile", 1)), 1, Map.of(),
                    Map.of("mia/smile", "smile.png"), null, -1, null, -1, null));
                window.showExpressionKeyframeDialog("mia", "smile");
                all(window.overlayDialog, TextField.class).stream()
                    .filter(field -> "optional path override".equals(field.getPromptText())).findFirst().orElseThrow()
                    .setText("mine.png");
                List<String> labels = all(window.overlayDialog, Label.class).stream().map(Label::getText).toList();
                assertTrue(labels.contains("Sprite path resolved: smile.png"), labels.toString());
                assertTrue(labels.contains("Sprite path override (JES scenes only)"), labels.toString());
            } finally {
                window.close();
            }
            return null;
        });
    }

    /** Opens a story position with one cue and returns the images shown, sorted. */
    private static List<String> previewStory(SceneSnapshot snapshot, String type, Map<String, String> payload)
            throws Exception {
        return FxToolkit.runFx(() -> {
            var method = EditorApp.class.getDeclaredMethod("buildSceneFromSnapshot", SceneSnapshot.class);
            method.setAccessible(true);
            var scene = (JesScene2D) method.invoke(new EditorApp(), snapshot);
            var window = new PuppeteerWindow();
            try {
                window.setLaunchSceneSnapshot(snapshot);
                window.setScene(scene);
                window.project.addEditorEventCue(new EditorEventCue(0, type, payload));
                window.updatePreview();
                return images(scene).stream().distinct().sorted().toList();
            } finally {
                window.close();
            }
        });
    }

    private static SceneSnapshot layeredSnapshot() {
        return PuppeteerLauncherPanel.resolveSnapshot(LAYERED, LAYERED.split("\n", -1).length - 1);
    }

    private static List<String> images(JesScene2D scene) {
        List<String> images = new ArrayList<>();
        for (String name : scene.names()) {
            if (scene.find(name) instanceof Sprite2D sprite && sprite.isVisible()) images.add(sprite.getImagePath());
        }
        return images;
    }

    /** Presses Add Keyframe and returns what was added. */
    private static Map<String, String> add(PuppeteerWindow window) {
        var before = List.copyOf(window.project.getEditorEventCues());
        all(window.overlayDialog, Button.class).stream()
            .filter(button -> "Add Keyframe".equals(button.getText())).findFirst().orElseThrow().fire();
        var added = new ArrayList<>(window.project.getEditorEventCues());
        added.removeAll(before);
        assertEquals(1, added.size());
        return added.get(0).getPayloadView();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<ComboBox<String>> combos(Node overlay) {
        return (List) all(overlay, ComboBox.class);
    }

    private static <T> List<T> all(Node node, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (type.isInstance(node)) found.add(type.cast(node));
        if (node instanceof ScrollPane scroll && scroll.getContent() != null) found.addAll(all(scroll.getContent(), type));
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) found.addAll(all(child, type));
        }
        return found;
    }
}
