package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene2d.Sprite2D;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Edits made by dragging in the preview and with anchors, sent to the window like the preview sends them. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerPreviewEditingFxTest {
    @Test void savedThreePaneLayoutRestoresBothDividers(@org.junit.jupiter.api.io.TempDir java.nio.file.Path root) throws Exception {
        var prefs = PuppeteerWorkspacePrefs.load(root.toFile());
        prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_SLOT_PREFIX + "expression-preview", "expression-preview");
        prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_HIDDEN_ITEMS, "code");
        prefs.setDivider(PuppeteerWorkspacePrefs.DIVIDER_TOP, 0.27);
        prefs.setDivider(PuppeteerWorkspacePrefs.DIVIDER_TOP_RIGHT, 0.79);
        assertTrue(prefs.save());
        withWindow(window -> {
            window.setProjectRoot(root.toFile());
            javafx.scene.control.SplitPane top = Callbacks.get(window, "topWorkspaceSplit");
            assertArrayEquals(new double[]{0.27, 0.79}, top.getDividerPositions(), 0.001);
            top.setDividerPositions(0.22, 0.74);
            window.setCodePaneVisible(true);
            var saved = PuppeteerWorkspacePrefs.load(root.toFile());
            assertEquals(0.22, saved.getDivider(PuppeteerWorkspacePrefs.DIVIDER_TOP).orElseThrow(), 0.001);
            assertEquals(0.74, saved.getDivider(PuppeteerWorkspacePrefs.DIVIDER_TOP_RIGHT).orElseThrow(), 0.001);
        });
    }

    @Test void steppingPausesPlaybackAndSamplesTheFrameGridWithoutAddingKeys() throws Exception {
        withWindow(window -> {
            var track = window.project.getTrack("a");
            track.addKeyframe(PropertyType.Y, new Keyframe(0, 20));
            track.addKeyframe(PropertyType.Y, new Keyframe(1000, 170));
            window.timelinePanel.setSelectedEntity("a");
            window.animationPreview.setOnionSkinning(true);
            window.animationPreview.setShowInterpolationGhosts(true);
            window.project.setPlayheadMs(18);
            window.play();
            window.stepFrame(true);
            assertFalse(window.project.isPlaying());
            assertEquals(1000.0 / 15, window.project.getPlayheadMs(), 0.001);
            assertEquals(10.0, window.scene.find("a").getX(), 0.001);
            assertEquals(30.0, window.scene.find("a").getY(), 0.001);
            window.stepFrame(false);
            assertEquals(0.0, window.project.getPlayheadMs(), 0.001);
            assertEquals(2, track.getKeyframes(PropertyType.Y).size());
            assertFalse(track.hasKeyframes(PropertyType.X));
        });
    }

    @Test void snappingPastedAndDuplicatedBlocksPreservesSubframeTimingAndOverlappingValues() throws Exception {
        withWindow(window -> {
            var timeline = window.timelinePanel;
            var track = window.project.getTrack("a");
            timeline.setSelectedEntity("a");
            timeline.setSelectedProperty(PropertyType.X);
            timeline.setSnapEnabled(true);
            timeline.setSnapStepMs(50);
            timeline.setCopiedKeyframes(java.util.List.of(
                new TimelinePanel.ClipboardEntry("a", false, PropertyType.X, new Keyframe(0, 20), 0),
                new TimelinePanel.ClipboardEntry("a", false, PropertyType.X, new Keyframe(12, 30), 12),
                new TimelinePanel.ClipboardEntry("a", false, PropertyType.X, new Keyframe(50, 40), 50)));
            window.project.setPlayheadMs(102);
            assertTrue(timeline.pasteCopiedKeyframesAtPlayhead());
            assertEquals(3, timeline.getSelectedKeyframes().size());
            assertEquals(30, track.findKeyframeAt(PropertyType.X, 112).getValue());
            assertTrue(timeline.duplicateSelectedKeyframes(50));
            assertEquals(20, track.findKeyframeAt(PropertyType.X, 150).getValue());
            assertEquals(30, track.findKeyframeAt(PropertyType.X, 162).getValue());
            assertEquals(40, track.findKeyframeAt(PropertyType.X, 200).getValue());
            window.executeUndo();
            assertEquals(40, track.findKeyframeAt(PropertyType.X, 150).getValue());
        });
    }

    @Test void firstKeyAndSetPoseKeepTheLocalTransformUnderAGroup() throws Exception {
        withWindow(window -> {
            var track = window.project.getTrack("a");
            var group = window.project.getOrCreateGroup("pair");
            group.addChildEntity("a");
            track.setParentGroupName("pair");
            group.getGroupTrack().addKeyframe(PropertyType.X, new Keyframe(0, 125));
            group.getGroupTrack().addKeyframe(PropertyType.SCALE_X, new Keyframe(0, 1.5));
            window.updatePreview();
            double visible = window.scene.find("a").getX();
            window.timelinePanel.setSelectedEntity("a");
            window.timelinePanel.setSelectedProperty(PropertyType.X);
            window.timelinePanel.addKeyframeAtPlayhead();
            assertEquals(10, track.getValueAt(PropertyType.X, 0));
            assertEquals(visible, window.scene.find("a").getX());
            button(window, "set-pose").fire();
            assertEquals(0, track.getValueAt(PropertyType.PIVOT_X, 0));
            assertEquals(1, track.getValueAt(PropertyType.SCALE_X, 0));
            assertEquals(visible, window.scene.find("a").getX());
            window.executeUndo();
            assertFalse(track.hasKeyframes(PropertyType.Y));
            window.timelinePanel.addKeyframeForAllEntities(0, PropertyType.Y);
            assertEquals(20, track.getValueAt(PropertyType.Y, 0));
        });
    }

    @Test void manualPoseSurvivesScrubbingAndCanBeCommittedOrReverted() throws Exception {
        withWindow(window -> {
            window.setAutoKeyEnabled(false);
            window.project.setPlayheadMs(750);
            var track = window.project.getTrack("a");
            drag(window, "a", 10, 20, 75, 20);
            assertEquals(75, window.scene.find("a").getX());
            assertFalse(track.hasKeyframes(PropertyType.X));
            assertFalse(window.commandStack.canUndo());
            window.project.setPlayheadMs(0);
            window.updatePreview();
            assertEquals(10, window.scene.find("a").getX());
            button(window, "set-pose").fire();
            assertEquals(750, window.project.getPlayheadMs());
            assertEquals(10, track.getValueAt(PropertyType.X, 0));
            assertEquals(75, track.getValueAt(PropertyType.X, 750));
            assertFalse(track.hasKeyframes(PropertyType.Y));
            drag(window, "a", 75, 20, 105, 20);
            button(window, "revert-pose").fire();
            assertEquals(75, window.scene.find("a").getX());
            window.executeUndo();
            assertFalse(track.hasKeyframes(PropertyType.X));
            assertEquals(10, window.scene.find("a").getX());
        });
    }

    @Test void lateAutoKeyPreservesStartAndOnlyRecordsChangedAxes() throws Exception {
        withWindow(window -> {
            window.project.setPlayheadMs(750);
            var track = window.project.getTrack("a");
            drag(window, "a", 10, 20, 75, 20);
            assertEquals(2, track.getKeyframes(PropertyType.X).size());
            assertEquals(10, track.getValueAt(PropertyType.X, 0));
            assertEquals(75, track.getValueAt(PropertyType.X, 750));
            assertFalse(track.hasKeyframes(PropertyType.Y));
            window.executeUndo();
            assertFalse(track.hasKeyframes(PropertyType.X));
            window.executeRedo();
            assertEquals(75, window.scene.find("a").getX());
        });
    }

    @Test void typedValuesSliderAndClipboardEachUndoInOneStep() throws Exception {
        withWindow(window -> {
            var timeline = window.timelinePanel;
            var track = window.project.getTrack("a");
            timeline.setSelectedEntity("a");
            timeline.setSelectedProperty(PropertyType.X);
            timeline.addKeyframeAtPlayhead();
            javafx.scene.control.TextField value = Callbacks.get(window.keyframeEditor, "tfValue");
            value.setText("455");
            value.fireEvent(new javafx.event.ActionEvent());
            assertEquals(455, window.scene.find("a").getX());
            javafx.scene.control.Slider slider = Callbacks.get(window.keyframeEditor, "sliderValue");
            slider.setValueChanging(true);
            slider.setValue(110);
            slider.setValue(120);
            slider.setValueChanging(false);
            assertEquals(120, window.scene.find("a").getX());
            window.executeUndo();
            assertEquals(455, window.scene.find("a").getX());
            window.executeUndo();
            assertEquals(10, window.scene.find("a").getX());
            window.executeRedo();
            assertTrue(timeline.duplicateSelectedKeyframes(50));
            window.executeUndo();
            assertEquals(1, track.getKeyframes(PropertyType.X).size());
            assertTrue(timeline.copySelectedKeyframes());
            window.project.setPlayheadMs(1000);
            track.addKeyframe(PropertyType.X, new Keyframe(1000, 72));
            assertTrue(timeline.pasteCopiedKeyframesAtPlayhead());
            assertEquals(455, track.getValueAt(PropertyType.X, 1000));
            window.executeUndo();
            assertEquals(72, track.getValueAt(PropertyType.X, 1000));
            window.executeRedo();
            assertEquals(455, window.scene.find("a").getX());
            assertEquals(1000, timeline.getSelectedKeyframes().iterator().next().getTimeMs());
        });
    }

    private static javafx.scene.control.Button button(PuppeteerWindow window, String id) {
        return (javafx.scene.control.Button) window.getScene().getRoot().lookup("#puppeteer-" + id);
    }

    @Test void aDragIsOneUndoStepAndTakesAnchoredEntitiesAlong() throws Exception {
        withWindow(window -> {
            window.project.setOrbitAnchorSource("b", "a");
            keyPosition(window, "a", 10, 20);
            keyPosition(window, "b", 100, 0);
            drag(window, "a", 10, 20, 40, 60);
            assertArrayEquals(new double[]{40, 60}, position(window, "a"));
            assertArrayEquals(new double[]{130, 40}, position(window, "b"));
            window.commandStack.undo();
            assertArrayEquals(new double[]{10, 20}, position(window, "a"));
            assertArrayEquals(new double[]{100, 0}, position(window, "b"));
            assertFalse(window.commandStack.canUndo());
        });
    }

    @Test void aDragThatEndsWhereItStartedChangesNothing() throws Exception {
        withWindow(window -> {
            keyPosition(window, "a", 10, 20);
            drag(window, "a", 10, 20, 10.005, 20);
            assertArrayEquals(new double[]{10, 20}, position(window, "a"));
            assertFalse(window.commandStack.canUndo());
        });
    }

    @Test void undoingADragBringsBackTheOldKeyframe() throws Exception {
        withWindow(window -> {
            window.project.getOrCreateTrack("a").upsertKeyframe(PropertyType.X, new Keyframe(0, 15));
            drag(window, "a", 15, 20, 90, 20);
            assertEquals(90, position(window, "a")[0]);
            window.commandStack.undo();
            assertEquals(15, position(window, "a")[0]);
            assertFalse(window.project.getTrack("a").hasKeyframes(PropertyType.Y));
        });
    }

    @Test void aCameraDragCanBeUndone() throws Exception {
        withWindow(window -> {
            Callbacks.<Runnable>get(window.animationPreview, "onCameraInteractionStarted").run();
            Callbacks.<Consumer<double[]>>get(window.animationPreview, "onCameraMoved").accept(new double[]{5, 6, 1});
            Callbacks.<Consumer<double[]>>get(window.animationPreview, "onCameraInteractionFinished")
                .accept(new double[]{5, 6, 1});
            var camera = window.project.getTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
            assertEquals(5, camera.getValueAt(PropertyType.CAMERA_X, 0));
            window.commandStack.undo();
            assertFalse(camera.hasKeyframes(PropertyType.CAMERA_X));
        });
    }

    @Test void changingAGroupsPivotKeepsItsMembersInPlace() throws Exception {
        for (boolean anchor : new boolean[]{false, true}) {
            withWindow(window -> {
                var group = window.project.getOrCreateGroup("pair");
                group.addChildEntity("a");
                group.addChildEntity("b");
                var track = group.getGroupTrack();
                track.upsertKeyframe(PropertyType.X, new Keyframe(0, 7));
                track.upsertKeyframe(PropertyType.ROTATION, new Keyframe(0, 90));
                track.upsertKeyframe(PropertyType.SCALE_X, new Keyframe(0, 2));
                double[] before = window.project.computeGroupLocalPivot("pair", 0.5, 0.5);
                double[] after = window.project.computeGroupLocalPivot("pair", 0, 1);
                double dx = after[0] - before[0];
                double dy = after[1] - before[1];
                assertTrue(dx < 0 && dy > 0);
                if (anchor) {
                    Callbacks.<BiConsumer<String, Anchor>>get(Callbacks.get(window, "anchorEditor"), "onAnchorUsedAsPivot")
                        .accept("pair", Anchor.relative("corner", 0, 1));
                } else {
                    entityCallback(window, "onEntityPivotChanged").accept("pair", new double[]{0, 1});
                }
                assertEquals(0, track.getValueAt(PropertyType.PIVOT_X, 0));
                assertEquals(1, track.getValueAt(PropertyType.PIVOT_Y, 0));
                // Scaled by 2 along x, then turned by 90 degrees: (dx, dy) becomes (-dy, 2 dx).
                assertEquals(7 - dy - dx, track.getValueAt(PropertyType.X, 0), 1e-6);
                assertEquals(2 * dx - dy, track.getValueAt(PropertyType.Y, 0), 1e-6);
                assertEquals(anchor, window.commandStack.canUndo());
            });
        }
    }

    @Test void usingAnAnchorAsPivotKeepsARotatedSpriteInPlace() throws Exception {
        withWindow(window -> {
            window.scene.find("a").setRotationDeg(90);
            Callbacks.<BiConsumer<String, Anchor>>get(Callbacks.get(window, "anchorEditor"), "onAnchorUsedAsPivot")
                .accept("a", Anchor.relative("corner", 1, 1));
            // The pivot moves from the top left corner to the bottom right one of a sprite of 50 x 80.
            assertArrayEquals(new double[]{10 - 80, 20 + 50}, position(window, "a"), 1e-6);
        });
    }

    /** Sends the events of a drag from one position to another. */
    private static void drag(PuppeteerWindow window, String name, double x, double y, double toX, double toY) {
        entityCallback(window, "onEntityMoveInteractionStarted").accept(name, new double[]{x, y});
        entityCallback(window, "onEntityMoved").accept(name, new double[]{toX, toY});
        entityCallback(window, "onEntityMoveInteractionFinished").accept(name, new double[]{toX, toY});
    }

    private static void keyPosition(PuppeteerWindow window, String name, double x, double y) {
        var track = window.project.getOrCreateTrack(name);
        track.upsertKeyframe(PropertyType.X, new Keyframe(0, x));
        track.upsertKeyframe(PropertyType.Y, new Keyframe(0, y));
    }

    private static BiConsumer<String, double[]> entityCallback(PuppeteerWindow window, String name) {
        return Callbacks.get(window.animationPreview, name);
    }

    private static double[] position(PuppeteerWindow window, String name) {
        var track = window.project.getTrack(name);
        return new double[]{track.getValueAt(PropertyType.X, 0), track.getValueAt(PropertyType.Y, 0)};
    }

    /** Opens a window with sprite {@code a} at (10, 20) and {@code b} at (100, 0), both 50 x 80 with their pivot at the top left. */
    private static void withWindow(Consumer<PuppeteerWindow> test) throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                var scene = new JesScene2D();
                add(scene, "a", 10, 20);
                add(scene, "b", 100, 0);
                window.setScene(scene);
                test.accept(window);
            } finally { PuppeteerWindows.closeWithoutSaving(window); }
            return null;
        });
    }

    private static void add(JesScene2D scene, String name, double x, double y) {
        var sprite = new Sprite2D("missing.png", 50, 80);
        sprite.setOrigin(0, 0);
        sprite.setPosition(x, y);
        scene.add(sprite);
        scene.registerEntity(name, sprite);
    }

    /** Reads the callbacks that the window registers, which have no getters. */
    private static final class Callbacks {
        @SuppressWarnings("unchecked")
        static <T> T get(Object owner, String name) {
            try {
                var field = owner.getClass().getDeclaredField(name);
                field.setAccessible(true);
                return (T) field.get(owner);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }
    }
}
