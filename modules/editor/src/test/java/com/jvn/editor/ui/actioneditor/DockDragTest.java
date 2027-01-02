package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The text that stands for a dragged panel or toolbar, and the sides of the window. */
class DockDragTest {
    @Test void dragsAreToldApartFromOtherText() {
        var slot = new DockDrag(DockDrag.Source.SLOT, "timeline-panel");
        var toolbar = new DockDrag(DockDrag.Source.TOOLBAR, "toolbar-snap");
        assertEquals("jvn-puppeteer-dock-slot:timeline-panel", slot.text());
        assertEquals("jvn-puppeteer-toolbar:toolbar-snap", toolbar.text());
        assertEquals(slot, DockDrag.parse(slot.text()));
        assertEquals(toolbar, DockDrag.parse(toolbar.text()));
        assertNull(DockDrag.parse("timeline-panel"));
        assertNull(DockDrag.parse(null));
        assertNull(DockDrag.from(null));
    }

    @Test void theNearestEdgeWins() {
        assertEquals(DockEdge.BOTTOM, DockEdge.nearest(5, 6, 7, 4));
        assertEquals(DockEdge.TOP, DockEdge.nearest(5, 6, 4, 4));
        assertEquals(DockEdge.LEFT, DockEdge.nearest(1, 1, 1, 1));
    }

    @Test void edgesAreReadInAnyCase() {
        assertEquals(DockEdge.LEFT, DockEdge.parse(" left ", DockEdge.TOP));
        assertEquals(DockEdge.TOP, DockEdge.parse("middle", DockEdge.TOP));
        assertEquals(DockEdge.TOP, DockEdge.parse(null, DockEdge.TOP));
    }
}
