package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TimelinePanelQoLTest {

    @Test
    void normalizeNavigationTimesSortsAndDeduplicatesNearMatches() {
        List<Double> normalized = TimelinePanel.normalizeNavigationTimes(
            List.of(300.0, 100.0, 100.0004, 200.0, Double.NaN)
        );

        assertEquals(List.of(100.0, 200.0, 300.0), normalized);
    }

    @Test
    void computeFocusWindowPadsSinglePointIntoUsableRange() {
        double[] window = TimelinePanel.computeFocusWindow(250.0, 250.0, 1000.0);

        assertArrayEquals(new double[]{170.0, 330.0}, window, 0.0001);
    }

    @Test
    void computeFocusWindowPadsSpanAndClampsToDuration() {
        double[] window = TimelinePanel.computeFocusWindow(900.0, 980.0, 1000.0);

        assertArrayEquals(new double[]{820.0, 1000.0}, window, 0.0001);
    }

    @Test
    void expressionTargetMatchesLayeredCharacterEntities() {
        assertTrue(TimelineRows.expressionTargetMatchesEntity(
            "lavender", "lavender_idle_mouth_neutral"));
        assertTrue(TimelineRows.expressionTargetMatchesEntity(
            "lavender", "lavender.mouth"));
        assertTrue(TimelineRows.expressionTargetMatchesEntity(
            "lavender", "lavender:mouth"));
        assertTrue(TimelineRows.expressionTargetMatchesEntity(
            "lavender", "lavender"));
        assertFalse(TimelineRows.expressionTargetMatchesEntity(
            "lavender", "lavenderish_mouth"));
    }

    @Test
    void expressionCuesCanBeRetimedAndResorted() {
        AnimationProject project = new AnimationProject();
        EditorEventCue first = new EditorEventCue(
            100, "expression", Map.of("target", "lavender", "value", "neutral"));
        EditorEventCue second = new EditorEventCue(
            200, "expression", Map.of("target", "lavender", "value", "happy"));
        project.addEditorEventCue(first);
        project.addEditorEventCue(second);

        first.setTimeMs(300);
        project.sortEditorEventCues();

        assertEquals(List.of(second, first), project.getEditorEventCues());
    }
}
