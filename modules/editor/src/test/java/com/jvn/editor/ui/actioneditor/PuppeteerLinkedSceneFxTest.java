package com.jvn.editor.ui.actioneditor;

import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.ui.FileEditorTab;
import com.jvn.editor.ui.ProjectViewportSpec.Dimensions;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import javafx.scene.control.Button;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class PuppeteerLinkedSceneFxTest {
    @Test void applyIsOneEditorUndoAndSurvivesReopening(@TempDir Path root) throws Exception {
        Path path = Files.writeString(root.resolve("intro.vns"), "@label start\nNarrator: Hello\n[end]\n");
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            var tab = new FileEditorTab[] { new FileEditorTab(path.toFile()) };
            try {
                String original = tab[0].getCurrentTextSnapshot();
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot(original, 0);
                window.setProjectRoot(root.toFile());
                window.setTimelineName("intro");
                window.setScene(scene("hero"));
                window.project.getTrack("hero").addKeyframe(PropertyType.X, new Keyframe(100, 42));
                window.refreshExportPreviewAndMarkDirty();
                new PuppeteerSourceSession(window, tab[0], () -> tab[0], snapshot, false);
                Button apply = (Button) window.getScene().getRoot().lookup("#puppeteer-apply-script");
                assertFalse(apply.isDisabled());
                apply.fire();
                var area = tab[0].getVnsEditor().getCodeArea();
                String first = area.getText();
                assertTrue(first.contains("timeline {"), first);
                assertTrue(first.indexOf("timeline {") < first.indexOf("Narrator: Hello"));
                assertEquals(original, Files.readString(path));
                assertDoesNotThrow(() -> new VnScriptParser().parseFromString(first));
                area.undo();
                assertEquals(original, area.getText());
                area.redo();
                area.insertText(0, "# line moved\n");
                tab[0].saveTo(path.toFile());
                tab[0].dispose();
                tab[0] = new FileEditorTab(path.toFile());
                window.project.getTrack("hero").addKeyframe(PropertyType.X, new Keyframe(400, 180));
                window.refreshExportPreviewAndMarkDirty();
                apply.fire();
                var result = tab[0].getCurrentTextSnapshot();
                assertEquals(1, result.lines().filter(line -> line.startsWith("timeline {")).count());
                var reopened = PuppeteerLauncherPanel.resolveSnapshot(result, 3);
                var model = CodeImporter.importCode("intro", "timeline {\n" + reopened.inlineTimelineBody + "}");
                assertEquals(180, model.getTrack("hero").getValueAt(PropertyType.X, 400), 0.001);
                assertTrue(tab[0].isDirty());
            } finally {
                tab[0].dispose();
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test void anAnimationIsAppliedSavedAndFoundAgainWithoutLookingForTheScript(@TempDir Path root) throws Exception {
        Path path = Files.writeString(root.resolve("intro.vns"), "@label start\nNarrator: Hello\n[end]\n");
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            var tab = new FileEditorTab(path.toFile());
            var editor = new javafx.stage.Stage();
            editor.setScene(new javafx.scene.Scene(tab, 600, 400));
            try {
                window.setProjectRoot(root.toFile());
                window.setScene(scene("hero"));
                var sessions = new PuppeteerSessions();
                var session = new PuppeteerSourceSession(window, tab, () -> tab,
                    PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), 1), false);
                sessions.add(session);
                assertSame(session, sessions.find(tab, 1, false).orElseThrow());
                assertTrue(sessions.find(tab, 0, false).isEmpty());
                assertTrue(sessions.find(tab, 1, true).isEmpty());

                var back = (Button) window.getScene().getRoot().lookup("#puppeteer-apply-return");
                var save = (Button) window.getScene().getRoot().lookup("#puppeteer-save-script");
                assertFalse(save.isVisible());
                window.project.getTrack("hero").addKeyframe(PropertyType.X, new Keyframe(100, 42));
                window.refreshExportPreviewAndMarkDirty();
                tab.navigateToLine(1);
                back.fire();
                var lines = tab.getCurrentTextSnapshot().lines().toList();
                int block = lines.indexOf("timeline {");
                assertTrue(block > lines.indexOf("Narrator: Hello"));
                assertEquals(block, tab.getVnsCaretLine());

                // The same place is now an existing animation, also after lines were added above it.
                tab.getVnsEditor().getCodeArea().insertText(0, "# note\n");
                assertSame(session, sessions.find(tab, block + 1, true).orElseThrow());
                assertTrue(sessions.find(tab, 2, false).isEmpty());

                assertTrue(save.isVisible());
                save.fire();
                assertFalse(save.isVisible());
                assertFalse(tab.isDirty());
                assertEquals(tab.getCurrentTextSnapshot(), Files.readString(path));

                // Without changes, going back must not touch the script.
                tab.navigateToLine(1);
                assertFalse(back.isDisabled());
                back.fire();
                assertEquals(block + 1, tab.getVnsCaretLine());
                assertFalse(tab.isDirty());

                window.show();
                PuppeteerWindows.closeWithoutSaving(window);
                assertTrue(sessions.find(tab, block + 1, true).isEmpty());
            } finally {
                tab.dispose();
                editor.close();
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test void aNewAnimationBelowLinesThatBelongTogetherIsFoundFromEachOfThem(@TempDir Path root) throws Exception {
        Path path = Files.writeString(root.resolve("intro.vns"), """
            Narrator: Well?
            > Left -> a
            > Right -> b
            @label a
            @label b
            [end]
            """);
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            var tab = new FileEditorTab(path.toFile());
            try {
                var session = new PuppeteerSourceSession(window, tab, () -> tab,
                    PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), 1), false);
                var sessions = new PuppeteerSessions();
                sessions.add(session);
                assertSame(session, sessions.find(tab, 1, false).orElseThrow());
                assertSame(session, sessions.find(tab, 2, false).orElseThrow());
                assertTrue(sessions.find(tab, 0, false).isEmpty());
                assertTrue(sessions.find(tab, 3, false).isEmpty());
            } finally {
                tab.dispose();
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test void insertedDeclarationsKeepTheScriptReadable(@TempDir Path root) throws Exception {
        for (String start : java.util.List.of("", "# Chapter one\n@scenario intro\n")) {
            Path path = Files.writeString(root.resolve("intro.vns"), start + "@label start\nNarrator: Hello\n[end]\n");
            FxToolkit.runFx(() -> {
                var window = new PuppeteerWindow();
                var tab = new FileEditorTab(path.toFile());
                try {
                    int hello = (int) start.lines().count() + 1;
                    var session = new PuppeteerSourceSession(window, tab, () -> tab,
                        PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), hello), false);
                    session.insertDeclarations("@character hero \"Hero\"\n@charimg hero calm calm.png");
                    String text = tab.getCurrentTextSnapshot();
                    assertDoesNotThrow(() -> new VnScriptParser().parseFromString(text), text);
                    assertTrue(text.startsWith(start), text);
                    assertTrue(text.contains("@charimg hero calm calm.png"), text);
                    assertEquals("Narrator: Hello", text.lines().toList().get(session.line(tab)));
                } finally {
                    tab.dispose();
                    PuppeteerWindows.closeWithoutSaving(window);
                }
                return null;
            });
        }
    }

    @Test void theWindowNoticesWhenTheScriptShowsAnotherScene(@TempDir Path root) throws Exception {
        Path path = Files.writeString(root.resolve("intro.vns"), """
            @character hero "Hero"
            @charimg hero calm calm.png
            @charimg hero happy happy.png
            [show hero left calm]
            Narrator: Hello
            [end]
            """);
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            var tab = new FileEditorTab(path.toFile());
            var editor = new javafx.stage.Stage();
            editor.setScene(new javafx.scene.Scene(tab, 600, 400));
            try {
                window.setProjectRoot(root.toFile());
                var launched = PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), 4);
                window.setLaunchSceneSnapshot(launched);
                window.setScene(scene("hero"));
                var session = new PuppeteerSourceSession(window, tab, () -> tab, launched, false);
                session.setSceneReader((script, line) ->
                    PuppeteerLauncherPanel.resolveSnapshot(script.getCurrentTextSnapshot(), line));
                var refresh = window.getScene().getRoot().lookupAll(".button").stream().map(Button.class::cast)
                    .filter(button -> "Refresh Scene".equals(button.getText())).findFirst().orElseThrow();
                var area = tab.getVnsEditor().getCodeArea();

                // Another line of dialogue and applying the animation don't change the picture.
                area.insertText(0, "# note\n");
                session.checkScene();
                assertEquals("Refresh Scene", refresh.getText());
                window.project.getTrack("hero").addKeyframe(PropertyType.X, new Keyframe(100, 42));
                window.refreshExportPreviewAndMarkDirty();
                ((Button) window.getScene().getRoot().lookup("#puppeteer-apply-script")).fire();
                session.checkScene();
                assertEquals("Refresh Scene", refresh.getText());

                int expression = area.getText().indexOf("left calm");
                area.replaceText(expression, expression + 9, "left happy");
                session.checkScene();
                assertEquals("Scene changed · Refresh", refresh.getText());

                var next = PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), session.line(tab));
                session.destination(next, session.line(tab));
                session.checkScene();
                assertEquals("Scene changed · Refresh", refresh.getText(), "the refresh isn't confirmed yet");
                window.refreshScene(next, scene("hero"), java.util.Map.of(), new Dimensions(1920, 1080),
                    java.util.Map.of(), false, "Linked script");
                assertEquals("Refresh Scene", refresh.getText());
                assertTrue(window.project.getTrack("hero").hasKeyframes(PropertyType.X));
                window.executeUndo();
                assertEquals("Scene changed · Refresh", refresh.getText());
            } finally {
                tab.dispose();
                editor.close();
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test void linkedReusableRegistrationPreservesWaitAndUpdatesExactlyOnce(@TempDir Path root) throws Exception {
        Path file = Files.writeString(root.resolve("intro.vns"), "@label start\n@external jes_timeline wave wait\n[end]\n");
        FxToolkit.runFx(() -> {
            var tab = new FileEditorTab(file.toFile());
            var window = new PuppeteerWindow();
            try {
                window.setProjectRoot(root.toFile());
                window.setTimelineName("wave");
                window.setScene(scene("hero"));
                window.project.getTrack("hero").addKeyframe(PropertyType.X, new Keyframe(200, 60));
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot(tab.getCurrentTextSnapshot(), 1);
                new PuppeteerSourceSession(window, tab, () -> tab, snapshot, true);
                var apply = (Button) window.getScene().getRoot().lookup("#puppeteer-apply-script");
                for (int i = 0; i < 2; i++) {
                    apply.fire();
                    window.overlayDialog.lookupAll(".button").stream().filter(Button.class::isInstance)
                        .map(Button.class::cast).filter(b -> "Save and Apply".equals(b.getText())).findFirst().orElseThrow().fire();
                }
                String text = tab.getCurrentTextSnapshot();
                assertEquals(1, text.lines().filter(line -> line.equals("@external jes_timeline wave wait")).count());
                assertEquals(1, text.lines().filter(line -> line.startsWith("# @jvn-puppeteer-id")).count());
                var code = Files.readString(root.resolve("scripts/timelines/wave.jes"));
                assertTrue(code.contains("@external jes_timeline wave wait"));
                assertEquals(new Dimensions(1920, 1080), CodeImporter.importCode("wave", code).authoredSize());
                assertTrue(tab.isDirty());
            } finally {
                tab.dispose();
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @Test void remapScaleAndUndoRetainSelectionAndEarlierCommands() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setScene(scene("hero"));
                var track = window.project.getTrack("hero");
                var key = new Keyframe(250, 140);
                window.commandStack.execute(PuppeteerCommand.addKeyframe(track, PropertyType.X, key));
                window.project.setOrbitAnchor("hero", 20, 32);
                window.timelinePanel.setSelectedEntity("hero");
                window.timelinePanel.setPlayhead(250);
                window.timelinePanel.getSelectionModel().select(KeyframeSelectionModel.ref("hero", PropertyType.X, key));
                window.animationPreview.setViewPanAndZoom(15, 26, 1.5);
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot("[show actor center]", 0);
                var next = scene("actor");
                window.refreshScene(snapshot, next, PuppeteerTimelineBaselines.captureRuntimeExportBaselines(next),
                    new Dimensions(960, 540), Map.of("hero", "actor"), true, "Linked script");
                assertEquals(250, window.project.getPlayheadMs());
                assertEquals("actor", window.timelinePanel.getSelectedEntity());
                assertEquals(70, window.timelinePanel.getSelectedKeyframes().iterator().next().getValue());
                assertArrayEquals(new double[]{10, 16}, window.project.getOrbitAnchor("actor"));
                assertEquals(1.5, window.animationPreview.getViewZoomFactor());
                assertEquals(15, window.animationPreview.getViewPanX());
                window.executeUndo();
                assertSame(track, window.project.getTrack("hero"));
                assertEquals(140, window.timelinePanel.getSelectedKeyframes().iterator().next().getValue());
                assertArrayEquals(new double[]{20, 32}, window.project.getOrbitAnchor("hero"));
                window.executeUndo();
                assertFalse(track.hasKeyframes(PropertyType.X));
                window.executeRedo();
                window.executeRedo();
                assertEquals(70, window.project.getTrack("actor").getValueAt(PropertyType.X, 250));
                assertEquals(960, window.animationPreview.getViewportDimensions().width());
            } finally { PuppeteerWindows.closeWithoutSaving(window); }
            return null;
        });
    }

    @Test void importerFindsUnsavedExpressionsAndPlacesAWholeSelectionWithOneUndo(@TempDir Path root) throws Exception {
        Path art = Files.createDirectories(root.resolve("assets"));
        Path script = Files.writeString(root.resolve("story.vns"), "# declarations are in the open editor");
        var image = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (String id : java.util.List.of("a", "b", "c")) javax.imageio.ImageIO.write(image, "png", art.resolve(id + ".png").toFile());
        String source = "@charimg hero smile assets/a.png\n@charimg hero sad assets/b.png\n[show hero center smile]";
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setProjectRoot(root.toFile());
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 2);
                window.setLaunchSceneSnapshot(snapshot);
                window.setScene(new PuppeteerSnapshotSceneBuilder(root.toFile(), new ImageDimensions()).buildSceneFromSnapshot(snapshot));
                window.timelinePanel.setPlayhead(350);
                var panel = new AssetPickerPanel();
                panel.configureImporter(window::placeAssets, window::cueAsset, path -> path.equals(script) ? source : null, null);
                panel.setProjectRoot(root.toFile());
                new javafx.scene.Scene(panel, 920, 720);
                panel.applyCss();
                var filter = (javafx.scene.control.ComboBox<?>) panel.lookup("#asset-character");
                assertTrue(filter.getItems().contains("hero"));
                filter.getSelectionModel().select(1);
                var list = (javafx.scene.control.ListView<?>) panel.lookup("#asset-results");
                assertEquals(2, list.getItems().size());
                list.getSelectionModel().clearAndSelect(1);
                var entry = (AssetPickerPanel.AssetEntry) list.getSelectionModel().getSelectedItem();
                assertEquals("hero/sad", entry.cueOptions().getFirst());
                assertTrue(window.cueAsset(entry, "hero/sad").contains("350"));
                assertEquals("sad", window.project.getEditorEventCues().getFirst().getPayloadValue("value"));
                list.getSelectionModel().select(0);
                panel.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> "Add 2 Props".equals(button.getText())).findFirst().orElseThrow().fire();
                var scene = window.animationPreview.getJesScene();
                assertTrue(scene.find("a").getX() < scene.find("b").getX());
                window.executeUndo();
                assertNull(scene.find("a"));
                assertNull(scene.find("b"));
                assertNotNull(scene.find("hero"));
                assertEquals(1, window.project.getEditorEventCues().size());
                window.executeUndo();
                assertTrue(window.project.getEditorEventCues().isEmpty());
                window.executeRedo();
                window.executeRedo();
                assertNotNull(scene.find("a"));
                assertNotNull(scene.find("b"));
                var refreshed = new PuppeteerSnapshotSceneBuilder(root.toFile(), new ImageDimensions()).buildSceneFromSnapshot(snapshot);
                window.reviewSceneRefresh(snapshot, refreshed, Map.of(), false, "Linked script");
                assertSame(refreshed, window.animationPreview.getJesScene());
                assertNotNull(refreshed.find("a"));
                assertNotNull(refreshed.find("b"));
            } finally { PuppeteerWindows.closeWithoutSaving(window); }
            return null;
        });
    }

    @Test void gameFrameFollowsCameraWhileWholeStageStaysSteadyDuringPlayback() throws Exception {
        FxToolkit.runFx(() -> {
            var preview = new AnimationPreview();
            try {
                var scene = scene("hero");
                preview.resize(960, 540);
                preview.setScene(scene);
                preview.showGameFrame(true);
                var convert = AnimationPreview.class.getDeclaredMethod("screenToWorld", double.class, double.class);
                convert.setAccessible(true);
                preview.getCamera().setPosition(120, 65);
                preview.getCamera().setZoom(2);
                preview.render();
                assertArrayEquals(new double[]{120, 65}, (double[]) convert.invoke(preview, 0.0, 0.0), 0.001);
                assertArrayEquals(new double[]{1080, 605}, (double[]) convert.invoke(preview, 960.0, 540.0), 0.001);
                preview.showGameFrame(false);
                preview.lockPlaybackBounds(true);
                preview.render();
                var origin = (double[]) convert.invoke(preview, 0.0, 0.0);
                scene.find("hero").setPosition(6000, 4000);
                preview.render();
                assertArrayEquals(origin, (double[]) convert.invoke(preview, 0.0, 0.0), 0.001);
                preview.lockPlaybackBounds(false);
                preview.render();
                assertTrue(((double[]) convert.invoke(preview, 960.0, 540.0))[0] > 6000);
            } finally { preview.dispose(); }
            return null;
        });
    }

    private static JesScene2D scene(String name) {
        var scene = new JesScene2D();
        var entity = new Panel2D(80, 90);
        scene.add(entity);
        scene.registerEntity(name, entity);
        return scene;
    }
}
