package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import org.junit.jupiter.api.Test;

class SplinePathTest {
    @Test
    void usesTheActualEasingOnEachAxisAndIncludesEveryKeyTimeOnce() {
        var track = new EntityTrack("actor");
        track.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        track.addKeyframe(PropertyType.X, new Keyframe(200, 200, Easing.Type.EASE_IN_QUAD));
        track.addKeyframe(PropertyType.Y, new Keyframe(0, 0));
        track.addKeyframe(PropertyType.Y, new Keyframe(100, 50, Easing.Type.LINEAR));
        var motion = SplinePath.sampleMotion(track, 42, 42, 2);
        assertEquals(3, motion.keys().size());
        assertEquals(5, motion.samples().size());
        assertEquals(12.5, motion.samples().get(1).x, 0.001);
        assertEquals(25.0, motion.samples().get(1).y, 0.001);
        assertEquals(50.0, motion.keys().get(1).x, 0.001);
    }

    @Test
    void verticalMotionStaysAtItsSceneXAndRetimeInvalidatesTheCache() {
        var track = new EntityTrack("actor");
        track.addKeyframe(PropertyType.Y, new Keyframe(0, 0));
        track.addKeyframe(PropertyType.Y, new Keyframe(100, 50));
        var motion = SplinePath.sampleMotion(track, 180, 42, 16);
        for (var point : motion.samples()) assertEquals(180.0, point.x, 0.001);
        int revision = track.getModCount();
        track.getKeyframes(PropertyType.Y).get(1).setTimeMs(200);
        track.sortKeyframes(PropertyType.Y);
        assertTrue(track.getModCount() != revision);
    }
}
