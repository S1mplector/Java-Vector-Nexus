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
