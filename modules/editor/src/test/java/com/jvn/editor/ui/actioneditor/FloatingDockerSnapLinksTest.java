package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FloatingDockerSnapLinksTest {
    private final Set<String> floating = new HashSet<>(List.of("a", "b", "c", "d"));
    private final FloatingDockerSnapLinks links = new FloatingDockerSnapLinks(floating::contains);

    @Test
    void linkedToolbarsFormAGroupInBothDirections() {
        links.connect("a", "b");
        links.connect("c", "b");
        assertEquals(Set.of("a", "b", "c"), links.group("a"));
        assertEquals(Set.of("a", "b", "c"), links.group("c"));
        assertEquals("a", links.group("a").iterator().next());
        assertEquals(Set.of("d"), links.group("d"));
        assertTrue(links.isLinked("a"));
        assertFalse(links.isLinked("d"));
    }

    @Test
    void removingAToolbarSplitsItsGroup() {
        links.connect("a", "b");
        links.connect("b", "c");
        links.disconnect("b");
        for (String id : List.of("a", "b", "c")) {
            assertFalse(links.isLinked(id), id);
            assertEquals(Set.of(id), links.group(id));
        }
    }

    @Test
    void aWholeGroupCanBeSeparatedWithoutAffectingOthers() {
        links.connect("a", "b");
        links.connect("c", "d");
        links.disconnectGroup("a");
        assertEquals("c~d", links.format());
    }

    @Test
    void toolbarsThatDoNotFloatAreIgnored() {
        links.connect("a", "a");
        links.connect("a", "docked");
        assertFalse(links.isLinked("a"));
        assertTrue(links.group("docked").isEmpty());

        links.connect("a", "b");
        links.connect("b", "c");
        floating.remove("b");
        assertEquals(Set.of("a"), links.group("a"));
        assertEquals("", links.format());
    }

    @Test
    void linksAreSavedOncePerPairAndRestored() {
        links.connect("b", "a");
        links.connect("b", "c");
        assertEquals("a~b,b~c", links.format());

        var restored = new FloatingDockerSnapLinks(floating::contains);
        restored.connect("a", "d");
        restored.restore(" b ~ a ,broken,a~docked,,b~c");
        assertEquals("a~b,b~c", restored.format());
        restored.restore(null);
        assertEquals("", restored.format());
    }
}
