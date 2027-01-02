package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.DockingTestWindow.mouse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Menu;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class MotionToolsFxTest {
    private final AnimationProject project = new AnimationProject();
    private final PuppeteerCommand.Stack history = new PuppeteerCommand.Stack();
    private final EntityTrack actor = project.getOrCreateTrack("actor");

    private void edit(Consumer<TimelinePanel> action) throws Exception {
        FxToolkit.runFx(() -> {
            var panel = new TimelinePanel(project, history);
            panel.setSelectedEntity("actor");
            panel.setSnapEnabled(false);
            action.accept(panel);
        });
    }

    private Keyframe key(TimelinePanel panel, EntityTrack track, PropertyType property, double time, double value) {
        var key = track.upsertKeyframe(property, new Keyframe(time, value));
        panel.getSelectionModel().select(KeyframeSelectionModel.ref(track.getEntityName(), property, key));
        return key;
    }

    @Test void breakdownSkipsOccupiedDiscreteAndUnboundedLanes() throws Exception {
        edit(panel -> {
            for (var prop : List.of(PropertyType.X, PropertyType.Y, PropertyType.VISIBILITY)) {
                key(panel, actor, prop, 0, 0);
                key(panel, actor, prop, 800, 80);
            }
            key(panel, actor, PropertyType.Y, 400, 123);
            key(panel, actor, PropertyType.ROTATION, 800, 45);
            project.setPlayheadMs(400);
            var menu = new MotionMenu(panel, (title, message, initial) -> OptionalDouble.of(40));
            ((Menu) menu.items().get(1)).getItems().getFirst().fire();
            assertEquals(20, actor.getValueAt(PropertyType.X, 400));
            assertEquals(123, actor.getValueAt(PropertyType.Y, 400));
            assertNull(actor.findKeyframeAt(PropertyType.VISIBILITY, 400));
            assertNull(actor.findKeyframeAt(PropertyType.ROTATION, 400));
            assertEquals(1, panel.getSelectionCount());
            history.undo();
            assertEquals(8, panel.getSelectionCount());
            assertFalse(history.canUndo());
            ((Menu) menu.items().get(1)).getItems().getLast().fire();
            assertEquals(32, actor.getValueAt(PropertyType.X, 400));
        });
    }

    @Test void poseSamplesTheCurrentCurveAtTheExactPlayhead() throws Exception {
        edit(panel -> {
            key(panel, actor, PropertyType.X, 0, 0);
            key(panel, actor, PropertyType.X, 800, 80).setEasing(Easing.Type.EASE_IN_QUAD);
            key(panel, actor, PropertyType.Y, 0, 15);
            panel.setSnapEnabled(true);
            panel.setSnapStepMs(300);
            project.setPlayheadMs(400);
            assertTrue(panel.keyAnimatedPose());
            assertEquals(20, actor.findKeyframeAt(PropertyType.X, 400).getValue(), 1e-6);
            assertEquals(15, actor.findKeyframeAt(PropertyType.Y, 400).getValue());
            assertFalse(panel.keyAnimatedPose());
            history.undo();
            assertFalse(history.canUndo());
            assertNull(actor.findKeyframeAt(PropertyType.Y, 400));
            history.redo();
            assertEquals(2, panel.getSelectionCount());
        });
    }

    @Test void pingPongSharesTheTurnAndReversesEachIncomingCurve() throws Exception {
        edit(panel -> {
            project.setTotalDurationMs(900);
            key(panel, actor, PropertyType.X, 0, 0);
            key(panel, actor, PropertyType.X, 400, 1).setInterpolation(Easing.Interpolation.HOLD);
            key(panel, actor, PropertyType.X, 800, 4).setEasing(Easing.Type.EASE_OUT_QUAD);
            key(panel, actor, PropertyType.Y, 50, 0);
            key(panel, actor, PropertyType.Y, 600, 3);
            assertNull(panel.appendMotion(1, true));
            assertEquals(5, actor.getKeyframes(PropertyType.X).size());
            assertEquals(Easing.Type.EASE_IN_QUAD, actor.findKeyframeAt(PropertyType.X, 1200).getEasing());
            assertEquals(Easing.Interpolation.STEP, actor.findKeyframeAt(PropertyType.X, 1600).getInterpolation());
            for (double time : new double[]{100, 450, 570, 720}) {
                for (var prop : List.of(PropertyType.X, PropertyType.Y)) {
                    assertEquals(actor.getValueAt(prop, time), actor.getValueAt(prop, 1600 - time), 1e-6);
                }
            }
            assertTrue(project.getTotalDurationMs() >= 1600);
            history.undo();
            assertEquals(900, project.getTotalDurationMs());
            assertEquals(5, panel.getSelectionCount());
            assertFalse(history.canUndo());
            history.redo();
            assertEquals(4, panel.getSelectionCount());
        });
    }

    @Test void repeatUsesPreviewRateAndChecksEveryDestinationBeforeWriting() throws Exception {
        edit(panel -> {
            var other = project.getOrCreateTrack("other");
            key(panel, actor, PropertyType.X, 0, 10);
            key(panel, actor, PropertyType.X, 100, 50);
            key(panel, other, PropertyType.Y, 100, 5);
            panel.setFrameGrid(new PreviewFrameGrid(25));
            var blocker = other.upsertKeyframe(PropertyType.Y, new Keyframe(370, 18));
            assertNotNull(panel.appendMotion(2, false));
            assertFalse(history.canUndo());
            assertEquals(2, actor.getKeyframes(PropertyType.X).size());
            other.removeKeyframe(PropertyType.Y, blocker);
            assertNull(panel.appendMotion(2, false));
            assertEquals(10, actor.findKeyframeAt(PropertyType.X, 140).getValue());
            assertEquals(5, other.findKeyframeAt(PropertyType.Y, 380).getValue());
            history.undo();
            panel.setSnapEnabled(true);
            panel.setSnapStepMs(20);
            assertNull(panel.appendMotion(1, false));
            assertEquals(10, actor.findKeyframeAt(PropertyType.X, 120).getValue());
        });
    }

    @Test void holdsSampleTheOriginalCurveAndLeaveUnselectedNeighborsAlone() throws Exception {
        edit(panel -> {
            panel.setFrameGrid(new PreviewFrameGrid(25));
            key(panel, actor, PropertyType.X, 10, 0);
            var end = key(panel, actor, PropertyType.X, 210, 100);
            end.setEasing(Easing.Type.EASE_IN_QUAD);
            var untouched = actor.upsertKeyframe(PropertyType.X, new Keyframe(220, 140));
            assertNull(panel.bakeHolds(2));
            assertEquals(5, actor.getKeyframes(PropertyType.X).size());
            assertEquals(16, actor.getValueAt(PropertyType.X, 155), 1e-6);
            assertEquals(64, actor.getValueAt(PropertyType.X, 209), 1e-6);
            assertEquals(Easing.Interpolation.TWEEN, untouched.getInterpolation());
            history.undo();
            assertEquals(3, actor.getKeyframes(PropertyType.X).size());
            assertEquals(Easing.Interpolation.TWEEN, end.getInterpolation());
            assertEquals(25, actor.getValueAt(PropertyType.X, 110), 1e-6);
            history.redo();
            assertEquals(4, panel.getSelectionCount());
        });
    }

    @Test void graphLegendFitsTheChosenLaneAndDragUndoRestoresKeyOrder() throws Exception {
        edit(panel -> {
            var first = key(panel, actor, PropertyType.X, 100, 300);
            var second = key(panel, actor, PropertyType.X, 200, 300);
            key(panel, actor, PropertyType.Y, 200, 20);
            var graph = new GraphEditorPanel(project, history, panel.getSelectionModel());
            graph.resize(800, 430);
            graph.setSnap(time -> Math.round(time / 50) * 50);
            graph.sync(0, 1, "actor", false, PropertyType.Y, null);
            var canvas = (Canvas) graph.getChildren().getFirst();
            canvas.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 60, 62));
            assertEquals(PropertyType.X, graph.activeProperty());
            canvas.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 240, 230));
            canvas.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 342, 230));
            assertEquals(100, first.getTimeMs());
            canvas.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 427, 230));
            canvas.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, 427, 230));
            assertEquals(300, first.getTimeMs());
            assertEquals(List.of(second, first), actor.getKeyframes(PropertyType.X));
            history.undo();
            assertEquals(List.of(first, second), actor.getKeyframes(PropertyType.X));
            actor.setLocked(true);
            canvas.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 240, 230));
            canvas.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 440, 320));
            canvas.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, 440, 320));
            assertEquals(100, first.getTimeMs());
            assertEquals(300, first.getValue());
            assertFalse(history.canUndo());
        });
    }

    @Test void locksAreCheckedEvenAfterSelectionAndThroughNestedGroups() throws Exception {
        edit(panel -> {
            var parent = new EntityGroup("parent");
            project.addGroup(parent);
            project.addGroup(new EntityGroup("layer"));
            project.addGroupToGroup("layer", "parent");
            project.addEntityToGroup("actor", "layer");
            var first = key(panel, actor, PropertyType.X, 0, 0);
            key(panel, actor, PropertyType.X, 400, 200);
            var other = key(panel, project.getOrCreateTrack("other"), PropertyType.Y, 0, 20);
            assertTrue(panel.copySelectedKeyframes());
            parent.setLocked(true);
            assertTrue(panel.selectionLocked());
            project.setPlayheadMs(125);
            panel.addKeyframeAtPlayhead();
            panel.nudgeSelectedKeyframes(50);
            panel.deleteSelectedKeyframe();
            panel.applyInterpolationToSelectionOrPrimary(Easing.Interpolation.STEP);
            assertFalse(panel.reverseSelectedKeyframes());
            assertFalse(panel.insertBreakdown(0.5));
            assertFalse(panel.duplicateSelectedKeyframes(500));
            assertFalse(panel.pasteCopiedKeyframesAtPlayhead());
            assertNotNull(panel.appendMotion(1, true));
            assertEquals(0, first.getTimeMs());
            assertEquals(0, other.getTimeMs());
            assertEquals(Easing.Interpolation.TWEEN, first.getInterpolation());
            assertEquals(2, actor.getKeyframes(PropertyType.X).size());
            assertFalse(history.canUndo());
            parent.setLocked(false);
            assertTrue(panel.reverseSelectedKeyframes());
        });
    }
}
