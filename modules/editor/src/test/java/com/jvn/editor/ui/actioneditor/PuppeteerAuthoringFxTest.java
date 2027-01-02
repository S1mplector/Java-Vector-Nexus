package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.editor.ui.PuppeteerAeroIcon;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class PuppeteerAuthoringFxTest {
    @TempDir Path root;

    private void withActor(Consumer<PuppeteerWindow> check) throws Exception {
        for (String name : List.of("thoughtful", "happy")) {
            try (var image = getClass().getResourceAsStream("/com/jvn/editor/templates/new-project/assets/tutorial/juniper_" + name + ".png")) {
                Files.copy(image, root.resolve(name + ".png"));
            }
        }
        var reads = new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.CompletableFuture<Void>>();
        try {
            FxToolkit.runFx(() -> {
                var window = new PuppeteerWindow();
                try {
                    window.setProjectRoot(root.toFile());
                    window.setTimelineName("arrival");
                    var scene = new JesScene2D();
                    var actor = new Sprite2D("thoughtful.png", 100, 300);
                    actor.setPosition(310, 420);
                    scene.add(actor);
                    scene.registerEntity("juniper", actor);
                    var backdrop = new Panel2D(1920, 1080);
                    scene.add(backdrop);
                    scene.registerEntity("bg_current", backdrop);
                    window.setLaunchSceneSnapshot(PuppeteerLauncherPanel.resolveSnapshot("""
                        @character juniper "Juniper"
                        @charimg juniper thoughtful thoughtful.png
                        @charimg juniper happy happy.png
                        [show juniper right thoughtful]
                        Narrator: Hello.
                        """, 4));
                    window.setScene(scene);
                    window.timelinePanel.setSelectedEntity("juniper");
                    window.timelinePanel.setSelectedProperty(PropertyType.X);
                    window.getScene().getRoot().applyCss();
                    window.getScene().getRoot().layout();
                    check.accept(window);
                } finally {
                    reads.set(window.releaseThumbnails());
                    PuppeteerWindows.closeWithoutSaving(window);
                }
                return null;
            });
        } finally {
            // JUnit can only remove the temporary project once Windows has released both PNGs.
            if (reads.get() != null) reads.get().get(10, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    @Test void emptyApplyAndClearingAReplacementAreGuarded() throws Exception {
        withActor(w -> {
            var writes = new ArrayList<String>();
            w.setOnUpdateSource(writes::add);
            var apply = (Button) w.getScene().getRoot().lookup("#puppeteer-apply-script");
            assertTrue(apply.isDisabled());
            w.buildWorkflowMenu().getItems().get(6).fire();
            assertTrue(writes.isEmpty());
            w.timelinePanel.addKeyframeAtPlayhead();
            apply.fire();
            assertEquals(1, writes.size());
            w.timelinePanel.deleteSelectedKeyframe();
            apply.fire();
            assertEquals(1, writes.size());
            dialogButton(w, "Cancel").fire();
            assertEquals(1, writes.size());
            apply.fire();
            dialogButton(w, "Clear animation").fire();
            assertEquals(2, writes.size());
        });
    }

    @Test void anExplicitPauseExportsAndReopensWithoutAnyKeys() throws Exception {
        withActor(w -> {
            var writes = new ArrayList<String>();
            w.setOnUpdateSource(writes::add);
            ((Button) w.getScene().getRoot().lookup("#puppeteer-add-wait")).fire();
            ((TextField) w.overlayDialog.lookup("#puppeteer-wait-ms")).setText("720");
            dialogButton(w, "Add wait").fire();
            w.executeUndo();
            assertFalse(w.project.hasTimelineContent());
            w.executeRedo();
            ((Button) w.getScene().getRoot().lookup("#puppeteer-apply-script")).fire();
            assertEquals(1, writes.size());
            assertTrue(writes.get(0).contains("wait 720"), writes.toString());
            var restored = CodeImporter.importCode("pause", writes.get(0));
            assertTrue(restored.hasIntentionalWait());
            assertTrue(CodeExporter.export(restored, true).contains("wait 720"));
        });
    }

    @Test void audioAloneCanBeApplied() throws Exception {
        Files.writeString(root.resolve("click.wav"), "stub");
        withActor(w -> {
            var writes = new ArrayList<String>();
            w.setOnUpdateSource(writes::add);
            w.project.addAudioCue(new AudioCue(200, "click.wav", "sound"));
            w.refreshExportPreviewAndMarkDirty();
            ((Button) w.getScene().getRoot().lookup("#puppeteer-apply-script")).fire();
            assertEquals(1, writes.size());
            assertTrue(writes.get(0).contains("click.wav"));
        });
    }

    private static Button dialogButton(PuppeteerWindow w, String title) {
        return w.overlayDialog.lookupAll(".button").stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(b -> title.equals(b.getText())).findFirst().orElseThrow();
    }

    @Test void scriptBarAndEntityTypesHavePaintedArtwork() throws Exception {
        withActor(w -> {
            var root = w.getScene().getRoot();
            var tree = (EntitySelector) root.lookup("EntitySelector");
            assertEquals("character", tree.entityType("juniper"));
            assertEquals("background", tree.entityType("bg_current"));
            assertFalse(w.isCodePaneVisible());
            assertNotNull(root.lookup(".puppeteer-icon-refresh .image-view"));
            for (String name : List.of("play", "pause", "auto-key", "pose", "revert", "assets", "scene",
                    "locate", "apply", "code", "character", "sprite", "group", "prop",
                    "animation", "panel", "label", "particles", "tiles", "button", "slider", "debug",
                    "physics", "entities", "object")) {
                assertNotNull(PuppeteerAeroIcon.artwork(name, 16).lookup("ImageView"), name);
            }
        });
    }

    @Test void singleSpriteExpressionPreviewsAndKeysAtThePlayhead() throws Exception {
        withActor(w -> {
            w.project.setPlayheadMs(550);
            var root = w.getScene().getRoot();
            var list = (ListView<?>) root.lookup("#puppeteer-expressions");
            list.getSelectionModel().select(list.getItems().indexOf("happy"));
            assertTrue(w.isExpressionPreviewActive());
            var sprite = (Sprite2D) w.scene.find("juniper");
            assertTrue(sprite.getImagePath().endsWith("happy.png"));
            ((Button) root.lookup("#puppeteer-key-expression")).fire();
            assertFalse(w.isExpressionPreviewActive());
            assertEquals(550, w.project.getEditorEventCues().getFirst().getTimeMs());
            w.keyExpression("juniper", "thoughtful");
            assertEquals(1, w.project.getEditorEventCues().size());
            w.executeUndo();
            assertTrue(sprite.getImagePath().endsWith("happy.png"));
            w.executeUndo();
            assertTrue(w.project.getEditorEventCues().isEmpty());
            assertEquals("thoughtful.png", sprite.getImagePath());
        });
    }

    @Test void fineNudgeRippleAndLoopRespectSelectionAndUndo() throws Exception {
        withActor(w -> {
            var panel = w.timelinePanel;
            var track = w.project.getTrack("juniper");
            for (double t : new double[]{100, 500, 1300}) track.addKeyframe(PropertyType.X, new Keyframe(t, t));
            panel.setSnapEnabled(true);
            panel.setSnapStepMs(50);
            panel.selectKeyframesAtTime(100, 1);
            w.getScene().getAccelerators().get(new KeyCodeCombination(KeyCode.RIGHT,
                KeyCombination.ALT_DOWN, KeyCombination.SHIFT_DOWN)).run();
            assertEquals(101, track.getKeyframes(PropertyType.X).getFirst().getTimeMs());
            w.executeUndo();
            panel.setRippleRetimeEnabled(true);
            panel.nudgeSelectedKeyframes(50);
            assertEquals(550, track.getKeyframes(PropertyType.X).get(1).getTimeMs());
            w.executeUndo();
            assertEquals(500, track.getKeyframes(PropertyType.X).get(1).getTimeMs());
            panel.nudgeSelectedKeyframes(2);
            assertFalse(w.commandStack.canUndo());
            panel.selectKeyframesAtTime(500, 1);
            ((Button) w.getScene().getRoot().lookup("#puppeteer-loop-selection")).fire();
            assertEquals(100, w.project.getLoopStartMs());
            assertEquals(500, w.project.getLoopEndMs());
            w.executeUndo();
            assertFalse(w.project.hasLoopRegion());
        });
    }

    @Test void bulkRetimeRestoresEachOriginalKeyAndItsSelection() throws Exception {
        withActor(w -> {
            var panel = w.timelinePanel;
            var track = w.project.getTrack("juniper");
            var keys = List.of(new Keyframe(100, 1), new Keyframe(500, 2), new Keyframe(1300, 3));
            for (var key : keys) {
                track.addKeyframe(PropertyType.X, key);
                panel.getSelectionModel().select(KeyframeSelectionModel.ref("juniper", PropertyType.X, key));
            }
            assertTrue(panel.distributeSelectedKeyframes());
            assertTrue(panel.reverseSelectedKeyframes());
            assertTrue(panel.stretchSelectedKeyframes(2));
            for (int i = 0; i < 3; i++) w.executeUndo();
            assertEquals(keys, track.getKeyframes(PropertyType.X));
            assertEquals(500, keys.get(1).getTimeMs());
            assertEquals(3, panel.getSelectionCount());
            for (int i = 0; i < 3; i++) w.executeRedo();
            assertEquals(2500, keys.getFirst().getTimeMs());
        });
    }
}
