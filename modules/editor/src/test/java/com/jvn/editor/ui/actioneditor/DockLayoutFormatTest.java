package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Lists of docked panels in the workspace preferences. */
class DockLayoutFormatTest {
    @Test void listsLoseBlanksAndRepeats() {
        assertEquals(List.of("a", "b"), DockLayoutFormat.parseDockIdList(" a,b,,a "));
        assertEquals("a,b", DockLayoutFormat.formatDockIdList(Arrays.asList("a", null, " b", "a", " ")));
        assertEquals(List.of("a", "b"), DockLayoutFormat.parseDockSlotItemList("a|b|-|a"));
        assertEquals("a|b", DockLayoutFormat.formatDockSlotItemList(List.of("a", "b", "a")));
    }

    @Test void anEmptySlotIsSavedAsSuch() {
        String empty = DockLayoutFormat.formatDockSlotItemList(List.of());
        assertEquals(DockLayoutFormat.EMPTY_DOCK_VALUE, empty);
        assertEquals(List.of(), DockLayoutFormat.parseDockSlotItemList(empty));
    }
}
