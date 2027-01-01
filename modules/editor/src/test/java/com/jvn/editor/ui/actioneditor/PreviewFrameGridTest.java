package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PreviewFrameGridTest {
    @Test
    void stepsFromBothGridAndSubframePositionsWithoutAccumulatingRoundingError() {
        for (int rate : new int[]{12, 15, 24, 25, 30, 48, 50, 60, 120}) {
            PreviewFrameGrid grid = new PreviewFrameGrid(rate);
            double time = 0;
            for (int i = 0; i < rate * 300; i++) time = grid.step(time, true, 300_500);
            assertEquals(300_000.0, time, 1e-8);
            assertEquals(time - grid.intervalMs(), grid.step(time, false, 300_500), 1e-8);
            assertEquals(time, grid.neighbor(time + 0.5, -1), 1e-8);
            assertEquals(time + grid.intervalMs(), grid.neighbor(time + 0.5, 1), 1e-8);
            assertEquals(time + grid.intervalMs(), grid.neighbor(time - 0.5, 2), 1e-8);
        }
    }

    @Test
    void clipsPlayheadButAllowsOutOfBoundsGhostsToBeSkipped() {
        var grid = new PreviewFrameGrid(24);
        assertEquals(0.0, grid.step(0, false, 1050), 1e-8);
        assertEquals(-grid.intervalMs(), grid.neighbor(0, -1), 1e-8);
        assertEquals(1050.0, grid.step(25 * grid.intervalMs(), true, 1050), 1e-8);
        assertEquals(25 * grid.intervalMs(), grid.step(1050, false, 1050), 1e-8);
    }
}
