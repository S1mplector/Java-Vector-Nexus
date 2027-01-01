package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Changes the times of selected keyframes through the timeline panel, including undo and redo. */
@ExtendWith(FxToolkitExtension.class)
class KeyframeRetimingFxTest {
    private final AnimationProject project = new AnimationProject();
    private final PuppeteerCommand.Stack history = new PuppeteerCommand.Stack();
    private TimelinePanel panel;

    /** What a test does with the panel on the JavaFX thread. */
    private interface Steps { void run() throws Exception; }

    private void onPanel(Steps steps) throws Exception {
        FxToolkit.runFx(() -> {
            panel = new TimelinePanel(project, history);
            panel.setSnapEnabled(false);
            steps.run();
            return null;
        });
    }

    private Keyframe key(String entity, PropertyType property, double time, double value) {
        Keyframe key = new Keyframe(time, value);
        project.getOrCreateTrack(entity).addKeyframe(property, key);
        return key;
    }

    private void selectAll() {
        for (EntityTrack track : project.getTracks()) {
            for (PropertyType property : track.getAnimatedProperties()) {
                for (Keyframe key : track.getKeyframes(property)) {
                    panel.getSelectionModel().select(KeyframeSelectionModel.ref(track.getEntityName(), property, key));
                }
            }
        }
    }

    private double[] times(String entity, PropertyType property) {
        return project.getTrack(entity).getKeyframes(property).stream().mapToDouble(Keyframe::getTimeMs).toArray();
    }

    private double at(String entity, PropertyType property, double time) {
        return project.getTrack(entity).getValueAt(property, time);
    }

    @Test void movingToThePlayheadKeepsTheDistances() throws Exception {
        key("hero", PropertyType.X, 100, 1);
        key("hero", PropertyType.X, 300, 2);
        key("hero", PropertyType.Y, 200, 3);
        onPanel(() -> {
            selectAll();
            project.setPlayheadMs(1000);
            panel.moveSelectionToTime(project.getPlayheadMs());
            assertArrayEquals(new double[] {1000, 1200}, times("hero", PropertyType.X), 1e-6);
            assertArrayEquals(new double[] {1100}, times("hero", PropertyType.Y), 1e-6);
            history.undo();
            assertArrayEquals(new double[] {100, 300}, times("hero", PropertyType.X), 1e-6);
            history.redo();
            assertArrayEquals(new double[] {1000, 1200}, times("hero", PropertyType.X), 1e-6);
        });
    }

    @Test void undoingAMovePastAnotherKeyRestoresTheOrder() throws Exception {
        Keyframe first = key("hero", PropertyType.X, 100, 0);
        key("hero", PropertyType.X, 500, 100);
        onPanel(() -> {
            panel.getSelectionModel().select(KeyframeSelectionModel.ref("hero", PropertyType.X, first));
            panel.moveSelectionToTime(900);
            assertArrayEquals(new double[] {500, 900}, times("hero", PropertyType.X), 1e-6);
            history.undo();
            assertArrayEquals(new double[] {100, 500}, times("hero", PropertyType.X), 1e-6);
            assertEquals(50, at("hero", PropertyType.X, 300), 1e-6);
        });
    }

    @Test void distributingKeepsPosesTogether() throws Exception {
        for (double time : new double[] {0, 100, 800, 900}) {
            key("hero", PropertyType.X, time, time);
            key("hero", PropertyType.Y, time, -time);
        }
        onPanel(() -> {
            selectAll();
            assertTrue(panel.distributeSelectedKeyframes());
            assertArrayEquals(new double[] {0, 300, 600, 900}, times("hero", PropertyType.X), 1e-6);
            assertArrayEquals(times("hero", PropertyType.X), times("hero", PropertyType.Y), 1e-6);
        });
    }

    @Test void twoPosesHaveNothingToDistribute() throws Exception {
        for (double time : new double[] {0, 400}) {
            key("hero", PropertyType.X, time, time);
            key("hero", PropertyType.Y, time, time);
        }
        onPanel(() -> {
            selectAll();
            assertFalse(panel.distributeSelectedKeyframes());
            assertFalse(history.canUndo());
        });
    }

    @Test void reversedMotionRetracesTheOriginal() throws Exception {
        key("hero", PropertyType.X, 100, 0);
        key("hero", PropertyType.X, 400, 80).setEasingSpec(EasingSpec.of(Easing.Type.EASE_IN_CUBIC));
        key("hero", PropertyType.X, 1100, 200).setEasingSpec(EasingSpec.cubicBezier(.1, .7, .3, 1.2));
        key("hero", PropertyType.ALPHA, 100, 0);
        key("hero", PropertyType.ALPHA, 600, 1).setInterpolation(Easing.Interpolation.HOLD);
        key("hero", PropertyType.ALPHA, 1100, .5);
        EntityTrack original = project.getTrack("hero").copy();
        onPanel(() -> {
            selectAll();
            assertTrue(panel.reverseSelectedKeyframes());
            for (double time = 103; time < 1100; time += 7) {
                for (PropertyType property : List.of(PropertyType.X, PropertyType.ALPHA)) {
                    assertEquals(original.getValueAt(property, 1200 - time), at("hero", property, time), 1e-3,
                        property + " at " + time);
                }
            }
            history.undo();
            for (double time = 0; time < 1200; time += 7) {
                assertEquals(original.getValueAt(PropertyType.X, time), at("hero", PropertyType.X, time), 1e-9);
            }
        });
    }

    @Test void snappingNeverMergesPoses() throws Exception {
        for (double time : new double[] {0, 100, 200, 300}) key("hero", PropertyType.X, time, time);
        onPanel(() -> {
            selectAll();
            panel.setSnapStepMs(100);
            panel.setSnapEnabled(true);
            assertTrue(panel.stretchSelectedKeyframes(0.4));
            assertEquals(4, java.util.Arrays.stream(times("hero", PropertyType.X)).distinct().count());
        });
    }

    @Test void changingAnEasingRefreshesMotionPaths() throws Exception {
        Keyframe key = key("hero", PropertyType.X, 500, 100);
        onPanel(() -> {
            selectAll();
            int before = project.getTrack("hero").getModCount();
            panel.applyEasingToSelectionOrPrimary(EasingSpec.of(Easing.Type.EASE_IN_QUAD), null);
            assertEquals(Easing.Type.EASE_IN_QUAD, key.getEasing());
            int after = project.getTrack("hero").getModCount();
            assertNotEquals(before, after);
            history.undo();
            assertEquals(Easing.Type.LINEAR, key.getEasing());
            assertNotEquals(after, project.getTrack("hero").getModCount());
        });
    }

    @Test void everyTimingEntryWorksOnTheSelection() throws Exception {
        key("hero", PropertyType.X, 0, 0);
        key("hero", PropertyType.X, 100, 1);
        key("hero", PropertyType.X, 400, 2);
        key("friend", PropertyType.X, 0, 0);
        onPanel(() -> {
            selectAll();
            KeyframeTimingMenu menu = new KeyframeTimingMenu(panel,
                (title, message, initial) -> java.util.OptionalDouble.of(title.startsWith("Set") ? 1000 : 250));
            run(menu, "Distribute Evenly");
            assertArrayEquals(new double[] {0, 200, 400}, times("hero", PropertyType.X), 1e-6);
            run(menu, "Reverse Motion");
            run(menu, "Set Length…");
            assertEquals(2, at("hero", PropertyType.X, 0), 1e-6);
            project.getTrack("hero").getKeyframes(PropertyType.X).forEach(key -> assertTrue(key.getTimeMs() <= 1000));
            run(menu, "Stagger Targets…");
            assertEquals(250, Math.abs(times("hero", PropertyType.X)[0] - times("friend", PropertyType.X)[0]), 1e-6);
            project.setPlayheadMs(700);
            run(menu, "Move to Playhead");
            assertEquals(700, Math.min(times("hero", PropertyType.X)[0], times("friend", PropertyType.X)[0]), 1e-6);
            for (int i = 0; i < 5; i++) history.undo();
            assertFalse(history.canUndo());
            assertArrayEquals(new double[] {0, 100, 400}, times("hero", PropertyType.X), 1e-6);
        });
    }

    @Test void entriesThatCanDoNothingAreDisabled() throws Exception {
        Keyframe only = key("hero", PropertyType.X, 100, 0);
        onPanel(() -> {
            KeyframeTimingMenu menu = new KeyframeTimingMenu(panel, (title, message, initial) -> java.util.OptionalDouble.empty());
            assertTrue(menu.items().stream().filter(item -> item.getText() != null).allMatch(javafx.scene.control.MenuItem::isDisable));
            panel.getSelectionModel().select(KeyframeSelectionModel.ref("hero", PropertyType.X, only));
            assertEquals(List.of("Move to Playhead"), menu.items().stream()
                .filter(item -> item.getText() != null && !item.isDisable()).map(javafx.scene.control.MenuItem::getText).toList());
        });
    }

    @Test void draggingOneSelectedKeyMovesAllOfThem() throws Exception {
        key("hero", PropertyType.ROTATION, 200, 0);
        key("hero", PropertyType.ROTATION, 500, 10);
        onPanel(() -> {
            javafx.scene.canvas.Canvas canvas = showPanel();
            selectAll();
            double[] point = pointOfKeyAt(canvas, 200);
            selectAll();
            mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_PRESSED, point[0], point[1]);
            mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_DRAGGED, point[0] + 40, point[1]);
            mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_RELEASED, point[0] + 40, point[1]);
            double[] moved = times("hero", PropertyType.ROTATION);
            assertTrue(moved[0] > 200);
            assertEquals(300, moved[1] - moved[0], 1e-6);
            assertEquals(2, panel.getSelectionCount());
            history.undo();
            assertArrayEquals(new double[] {200, 500}, times("hero", PropertyType.ROTATION), 1e-6);
        });
    }

    @Test void clickingOneSelectedKeySelectsOnlyThat() throws Exception {
        key("hero", PropertyType.ROTATION, 200, 0);
        key("hero", PropertyType.ROTATION, 500, 10);
        onPanel(() -> {
            javafx.scene.canvas.Canvas canvas = showPanel();
            double[] point = pointOfKeyAt(canvas, 200);
            selectAll();
            mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_PRESSED, point[0], point[1]);
            mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_RELEASED, point[0], point[1]);
            assertEquals(1, panel.getSelectionCount());
            assertFalse(history.canUndo());
        });
    }

    private void run(KeyframeTimingMenu menu, String text) {
        var item = menu.items().stream().filter(candidate -> text.equals(candidate.getText())).findFirst().orElseThrow();
        assertFalse(item.isDisable(), text);
        item.fire();
    }

    /** Lays the panel out in a scene, which creates the skin with its canvas. */
    private javafx.scene.canvas.Canvas showPanel() {
        new javafx.scene.Scene(panel, 1000, 500);
        selectLane();
        panel.applyCss();
        panel.layout();
        return (javafx.scene.canvas.Canvas) panel.lookupAll("*").stream()
            .filter(javafx.scene.canvas.Canvas.class::isInstance)
            // Icons are small canvases too, and the graph has a large one in a panel that is hidden now.
            .filter(KeyframeRetimingFxTest::isShown)
            .max(java.util.Comparator.comparingDouble(node -> node.getLayoutBounds().getWidth())).orElseThrow();
    }

    private void selectLane() {
        panel.setSelectedEntity("hero");
        panel.setSelectedProperty(PropertyType.ROTATION);
    }

    private static boolean isShown(javafx.scene.Node node) {
        for (javafx.scene.Node parent = node; parent != null; parent = parent.getParent()) {
            if (!parent.isVisible()) return false;
        }
        return true;
    }

    /** Finds a keyframe on the canvas by clicking until one with this time is selected. */
    private double[] pointOfKeyAt(javafx.scene.canvas.Canvas canvas, double time) {
        for (double y = 40; y < canvas.getHeight(); y += 6) {
            for (double x = 100; x < canvas.getWidth(); x += 4) {
                panel.clearKeyframeSelection();
                // Each click can select another lane, which changes the rows that are shown.
                selectLane();
                mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_PRESSED, x, y);
                mouse(canvas, javafx.scene.input.MouseEvent.MOUSE_RELEASED, x, y);
                if (panel.getSelectedKeyframes().stream().anyMatch(key -> key.getTimeMs() == time)) return new double[] {x, y};
            }
        }
        throw new AssertionError("No keyframe found on canvas " + canvas.getWidth() + "x" + canvas.getHeight() + " at " + canvas.localToScene(0, 0));
    }

    private static void mouse(javafx.scene.Node node, javafx.event.EventType<javafx.scene.input.MouseEvent> type, double x, double y) {
        // Events are created with positions in the scene and translated for the node that receives them.
        var inScene = node.localToScene(x, y);
        node.fireEvent(new javafx.scene.input.MouseEvent(type, inScene.getX(), inScene.getY(), x, y, javafx.scene.input.MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, false, false, true, null));
    }
}
