package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.editor.ui.actioneditor.FloatingDockerSnapping.Adjustment;
import com.jvn.editor.ui.actioneditor.FloatingDockerSnapping.Bounds;
import java.util.List;
import org.junit.jupiter.api.Test;

class FloatingDockerSnappingTest {
    /** 200 wide and 60 high, with its corner at 300, 300. */
    private static final Bounds OTHER = at(300, 300);

    @Test
    void anEdgeWithinReachIsClosed() {
        assertMove(24, 0, snap(at(300 - 200 - 24, 310)));
        assertMove(-20, 0, snap(at(500 + 20, 310)));
        assertMove(0, 15, snap(at(310, 300 - 60 - 15)));
        assertMove(0, -9, snap(at(310, 360 + 9)));
        assertEquals(Adjustment.NONE, snap(at(300 - 200 - 33, 310)));
    }

    @Test
    void aToolbarJustOutOfReachStillLinesUpWithTheTopEdge() {
        assertMove(25, -10, snap(at(300 - 200 - 25, 310)));
    }

    @Test
    void toolbarsAtACornerAreLinedUp() {
        assertMove(-5, -10, snap(at(500 + 5, 360 + 10)));
    }

    @Test
    void touchingEdgesArePreferredToEqualEdges() {
        // 12 pixels below it, and 4 pixels from having the same left edge.
        assertMove(0, -12, snap(at(304, 372)));
    }

    @Test
    void aGroupSnapsAsOneRectangle() {
        List<Bounds> group = List.of(at(720, 300), at(510, 300));
        assertMove(-10, 0, FloatingDockerSnapping.adjustment(group, List.of(OTHER)));
    }

    @Test
    void theNearestNeighborWins() {
        Bounds nearer = at(300, 420);
        assertMove(0, -8, FloatingDockerSnapping.adjustment(List.of(at(300, 488)), List.of(OTHER, nearer)));
    }

    @Test
    void nothingToDragOrToSnapToMeansNoMove() {
        assertEquals(Adjustment.NONE, FloatingDockerSnapping.adjustment(List.of(), List.of(OTHER)));
        assertEquals(Adjustment.NONE, FloatingDockerSnapping.adjustment(List.of(OTHER), List.of()));
        assertFalse(Adjustment.NONE.active());
        assertFalse(new Adjustment(0.01, -0.01).active());
        assertTrue(new Adjustment(0, -0.02).active());
        assertThrows(IllegalArgumentException.class, () -> Bounds.around(List.of()));
    }

    @Test
    void toolbarsTouchWhenTheirEdgesAlmostMeet() {
        assertTrue(FloatingDockerSnapping.touching(at(506, 300), OTHER));
        assertTrue(FloatingDockerSnapping.touching(OTHER, at(506, 300)));
        assertFalse(FloatingDockerSnapping.touching(at(507, 300), OTHER));
        assertTrue(FloatingDockerSnapping.touching(at(300, 366), OTHER));
        assertFalse(FloatingDockerSnapping.touching(at(300, 367), OTHER));
        assertFalse(FloatingDockerSnapping.touching(at(500, 367), OTHER), "too far apart along the edge");
        assertFalse(FloatingDockerSnapping.touching(OTHER, OTHER), "on top of each other");
    }

    private static void assertMove(double dx, double dy, Adjustment actual) {
        assertEquals(dx, actual.dx(), 1e-9, "dx");
        assertEquals(dy, actual.dy(), 1e-9, "dy");
    }

    private static Adjustment snap(Bounds dragged) {
        return FloatingDockerSnapping.adjustment(List.of(dragged), List.of(OTHER));
    }

    private static Bounds at(double x, double y) {
        return new Bounds(x, y, x + 200, y + 60);
    }
}
