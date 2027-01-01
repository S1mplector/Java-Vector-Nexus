package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Changes the times of keyframes without a timeline. {@link KeyframeRetimingFxTest} covers undo and the mouse. */
class KeyframeRetimingTest {
    private static KeyframeRetiming retime(AnimationProject project, KeyframeSelectionModel model) {
        return new KeyframeRetiming(project, model.getSelected());
    }

    /** Creates a track with X keyframes at these times and adds them to the keys. */
    private static void keys(AnimationProject project, List<KeyframeSelectionModel.KeyframeRef> keys, String name, double... times) {
        EntityTrack track = project.getOrCreateTrack(name);
        for (double time : times) {
            Keyframe key = new Keyframe(time, time);
            track.addKeyframe(PropertyType.X, key);
            keys.add(KeyframeSelectionModel.ref(name, PropertyType.X, key));
        }
    }

    private static double[] times(AnimationProject project, String name) {
        return project.getTrack(name).getKeyframes(PropertyType.X).stream().mapToDouble(Keyframe::getTimeMs).toArray();
    }

    @Test void staggeredTargetsStartOneAfterAnother() {
        AnimationProject project = new AnimationProject();
        List<KeyframeSelectionModel.KeyframeRef> keys = new ArrayList<>();
        keys(project, keys, "a", 200, 500);
        keys(project, keys, "b", 200, 300);
        keys(project, keys, "c", 200, 900);

        assertTrue(new KeyframeRetiming(project, keys).stagger(150));
        assertArrayEquals(new double[] {200, 500}, times(project, "a"), 1e-6);
        assertArrayEquals(new double[] {350, 450}, times(project, "b"), 1e-6);
        assertArrayEquals(new double[] {500, 1200}, times(project, "c"), 1e-6);

        // Another delay replaces the first one instead of adding to it.
        assertTrue(new KeyframeRetiming(project, keys).stagger(50));
        assertArrayEquals(new double[] {250, 350}, times(project, "b"), 1e-6);
        assertTrue(new KeyframeRetiming(project, keys).stagger(0));
        assertArrayEquals(new double[] {200, 900}, times(project, "c"), 1e-6);
    }

    @Test void negativeDelayBeginsWithTheLastTarget() {
        AnimationProject project = new AnimationProject();
        List<KeyframeSelectionModel.KeyframeRef> keys = new ArrayList<>();
        keys(project, keys, "a", 0);
        keys(project, keys, "b", 0);
        assertTrue(new KeyframeRetiming(project, keys).stagger(-100));
        assertArrayEquals(new double[] {100}, times(project, "a"), 1e-6);
        assertArrayEquals(new double[] {0}, times(project, "b"), 1e-6);
    }

    @Test void exactLengthIgnoresTheGridAndMakesRoom() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(1000);
        List<KeyframeSelectionModel.KeyframeRef> keys = new ArrayList<>();
        keys(project, keys, "a", 100, 200, 400);
        assertTrue(new KeyframeRetiming(project, keys).setLength(1234));
        assertArrayEquals(new double[] {100, 100 + 1234 / 3.0, 1334}, times(project, "a"), 1e-6);
        assertEquals(1834, project.getTotalDurationMs(), 1e-6);
    }

    @Test void impossibleRequestsChangeNothing() {
        AnimationProject project = new AnimationProject();
        List<KeyframeSelectionModel.KeyframeRef> keys = new ArrayList<>();
        keys(project, keys, "a", 300);
        for (var selection : List.of(keys, List.<KeyframeSelectionModel.KeyframeRef>of())) {
            KeyframeRetiming retiming = new KeyframeRetiming(project, selection);
            assertFalse(retiming.reverse());
            assertFalse(retiming.distribute(50));
            assertFalse(retiming.stretch(2, 50));
            assertFalse(retiming.setLength(100));
            assertFalse(retiming.stagger(100));
            assertFalse(retiming.moveBy(Double.NaN, 0, false));
        }
        keys(project, keys, "a", 600);
        keys(project, keys, "b", 300);
        KeyframeRetiming retiming = new KeyframeRetiming(project, keys);
        assertFalse(retiming.stretch(Double.NaN, 0));
        assertFalse(retiming.setLength(0));
        assertFalse(retiming.setLength(-5));
        assertFalse(retiming.stagger(Double.POSITIVE_INFINITY));
        assertArrayEquals(new double[] {300, 600}, times(project, "a"), 1e-6);
    }

    @Test void lockedTracksDontRipple() {
        AnimationProject project = new AnimationProject();
        List<KeyframeSelectionModel.KeyframeRef> keys = new ArrayList<>();
        keys(project, keys, "a", 100);
        keys(project, new ArrayList<>(), "b", 500);
        keys(project, new ArrayList<>(), "locked", 500);
        project.getTrack("locked").setLocked(true);
        assertTrue(new KeyframeRetiming(project, keys).moveBy(50, 0, true));
        assertArrayEquals(new double[] {550}, times(project, "b"), 1e-6);
        assertArrayEquals(new double[] {500}, times(project, "locked"), 1e-6);
    }

    @Test
    void moveSelectedShiftsKeyframeTimes() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.X, new Keyframe(100, 0));
        Keyframe selected = new Keyframe(200, 50);
        track.addKeyframe(PropertyType.X, selected);
        track.addKeyframe(PropertyType.X, new Keyframe(400, 100));

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, selected));

        retime(project, model).moveBy(50, 0, model.isRippleRetimeEnabled());

        assertEquals(250.0, selected.getTimeMs(), 0.01);
        assertTrue(model.isSelected(KeyframeSelectionModel.ref("sprite", PropertyType.X, selected)));
    }

    @Test
    void rippleRetimeShiftsSubsequentKeyframes() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        track.addKeyframe(PropertyType.X, new Keyframe(100, 0));
        Keyframe selected = new Keyframe(200, 50);
        track.addKeyframe(PropertyType.X, selected);
        Keyframe trailing = new Keyframe(400, 100);
        track.addKeyframe(PropertyType.X, trailing);

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.setRippleRetimeEnabled(true);
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, selected));

        retime(project, model).moveBy(50, 0, model.isRippleRetimeEnabled());

        assertEquals(250.0, selected.getTimeMs(), 0.01);
        assertEquals(450.0, trailing.getTimeMs(), 0.01);
    }

    @Test
    void reverseSelectedMirrorsTimesAcrossRange() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        Keyframe a = new Keyframe(100, 0);
        Keyframe b = new Keyframe(200, 50);
        Keyframe c = new Keyframe(400, 100);
        track.addKeyframe(PropertyType.X, a);
        track.addKeyframe(PropertyType.X, b);
        track.addKeyframe(PropertyType.X, c);

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, a));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, b));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, c));

        retime(project, model).reverse();

        assertEquals(400.0, a.getTimeMs(), 0.01);
        assertEquals(300.0, b.getTimeMs(), 0.01);
        assertEquals(100.0, c.getTimeMs(), 0.01);
    }

    @Test
    void distributeSelectedSpreadsKeysAcrossExistingRange() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        Keyframe a = new Keyframe(100, 0);
        Keyframe b = new Keyframe(160, 50);
        Keyframe c = new Keyframe(400, 100);
        track.addKeyframe(PropertyType.X, a);
        track.addKeyframe(PropertyType.X, b);
        track.addKeyframe(PropertyType.X, c);

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, a));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, b));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, c));

        retime(project, model).distribute(0);

        assertEquals(100.0, a.getTimeMs(), 0.01);
        assertEquals(250.0, b.getTimeMs(), 0.01);
        assertEquals(400.0, c.getTimeMs(), 0.01);
    }

    @Test
    void stretchSelectedScalesOffsetsFromFirstKey() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        Keyframe a = new Keyframe(100, 0);
        Keyframe b = new Keyframe(200, 50);
        Keyframe c = new Keyframe(300, 100);
        track.addKeyframe(PropertyType.X, a);
        track.addKeyframe(PropertyType.X, b);
        track.addKeyframe(PropertyType.X, c);

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, a));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, b));
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, c));

        retime(project, model).stretch(1.5, 0);

        assertEquals(100.0, a.getTimeMs(), 0.01);
        assertEquals(250.0, b.getTimeMs(), 0.01);
        assertEquals(400.0, c.getTimeMs(), 0.01);
    }

    @Test
    void moveWithSnappingAlignsToGrid() {
        AnimationProject project = new AnimationProject();
        EntityTrack track = project.getOrCreateTrack("sprite");
        Keyframe keyframe = new Keyframe(100, 0);
        track.addKeyframe(PropertyType.X, keyframe);

        KeyframeSelectionModel model = new KeyframeSelectionModel();
        model.select(KeyframeSelectionModel.ref("sprite", PropertyType.X, keyframe));

        retime(project, model).moveBy(37, 25, model.isRippleRetimeEnabled());

        assertEquals(0.0, keyframe.getTimeMs() % 25, 0.01);
    }
}
