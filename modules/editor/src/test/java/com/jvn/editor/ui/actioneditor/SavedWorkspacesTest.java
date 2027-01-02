package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The user's saved layouts in the workspace preferences. */
class SavedWorkspacesTest {
    private final PuppeteerWorkspacePrefs prefs = PuppeteerWorkspacePrefs.transientPrefs();
    private final SavedWorkspaces workspaces = new SavedWorkspaces(prefs);

    @Test void idsHaveOnlyLettersDigitsAndHyphens() {
        assertEquals("my-layout-2", SavedWorkspaces.idFor("  My  Layout (2)! "));
        assertEquals("i-ndeks", SavedWorkspaces.idFor("\u0130ndeks"));
        assertEquals("workspace", SavedWorkspaces.idFor("!?"));
    }

    @Test void aLayoutReplacesTheCurrentOneButNotTheView() {
        workspaces.save("First", layout("dock.slot.a", "x", "viewport.zoom", "3", "timeline.playhead", "9"));
        prefs.setString("dock.slot.b", "y");
        prefs.setString("floatingDocker.t", "1,2");
        prefs.setString("edgeBar.items", "t");
        prefs.setString("viewport.zoom", "2");

        assertTrue(workspaces.makeCurrent("first"));
        assertEquals("x", prefs.getString("dock.slot.a").orElseThrow());
        assertTrue(prefs.getString("dock.slot.b").isEmpty());
        assertTrue(prefs.getString("floatingDocker.t").isEmpty());
        assertTrue(prefs.getString("edgeBar.items").isEmpty());
        assertEquals("2", prefs.getString("viewport.zoom").orElseThrow());
        assertTrue(prefs.getString("timeline.playhead").isEmpty());
        assertEquals(List.of(new SavedWorkspaces.Entry("first", "First")), workspaces.list());
    }

    @Test void theSameNameReplacesALayoutInItsPlace() {
        workspaces.save("One", layout("ui.scale", "1"));
        workspaces.save("Two", layout("ui.scale", "2"));
        workspaces.save("ONE", layout("ui.scale", "3"));
        workspaces.save(" ", layout("ui.scale", "4"));
        assertEquals(List.of(new SavedWorkspaces.Entry("one", "ONE"), new SavedWorkspaces.Entry("two", "Two")),
            workspaces.list());
        assertTrue(workspaces.makeCurrent("one"));
        assertEquals("3", prefs.getString("ui.scale").orElseThrow());
        workspaces.delete("one");
        assertEquals(List.of(new SavedWorkspaces.Entry("two", "Two")), workspaces.list());
    }

    @Test void aMissingOrDamagedLayoutChangesNothing() {
        prefs.setString("ui.scale", "1");
        prefs.setString("workspacePreset.bad.payload", "%");
        prefs.setString("workspacePreset.empty.payload", "");
        for (String id : List.of("bad", "empty", "gone")) assertFalse(workspaces.makeCurrent(id), id);
        assertEquals("1", prefs.getString("ui.scale").orElseThrow());
    }

    private static PuppeteerWorkspacePrefs layout(String... keysAndValues) {
        var layout = PuppeteerWorkspacePrefs.transientPrefs();
        for (int i = 0; i < keysAndValues.length; i += 2) layout.setString(keysAndValues[i], keysAndValues[i + 1]);
        return layout;
    }
}
