package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import org.junit.jupiter.api.Test;

class TimelineBlockSyntaxTest {
    private static final String AFTER = "\nNarrator: It's fine\ntimeline {\n}";

    /** The link, the snapshot and the game have to agree about the block at the start of the script. */
    private static void assertBlock(String block) throws Exception {
        String source = block + AFTER;
        int end = (int) block.chars().filter(c -> c == '\n').count();
        assertEquals(end, TimelineBlockSyntax.find(source.split("\n", -1), 0).end());
        assertEquals(block, new TimelineSourceLink(source, 0).originalBlock());
        var found = PuppeteerLauncherPanel.resolveSnapshot(source, end).inlineTimelineHistory;
        assertEquals(1, found.size());
        assertEquals(end, found.getFirst().endLine());
        assertEquals(3, new VnScriptParser().parseFromString(source).getNodes().size(), "steps in the game");
    }

    @Test void anApostropheEndsWithItsLine() throws Exception {
        assertBlock("timeline {\n  event \"say\" {\n    text: don't\n  }\n}");
    }

    @Test void onlyCommentsHideBraces() throws Exception {
        assertBlock("timeline {\n  event \"open\" { url: https://a.example }\n}");
        assertBlock("timeline {\n  event \"hero\" { id: a#b }\n}");
        assertBlock("timeline {\n  tint { color: #ffee88 }\n  wait 1 # }\n  # {\n}");
    }

    @Test void headersAreReadLikeInTheGame() throws Exception {
        assertBlock("timeline  # note }\n\n  # {\n{ # brace\n  wait 1\n}");
        assertBlock("timeline then exit#2 {#note {\n  wait 1\n}");
        for (String other : new String[] {"timeline", "timelines {\n}", "timeline wait\n{\n}", "timeline { wait 1 }",
            "timeline { // note\n}", "timeline\nwait {\n}"}) {
            assertNull(TimelineBlockSyntax.find(other.split("\n", -1), 0), other);
        }
        assertFalse(TimelineBlockSyntax.find(new String[] {"timeline {", "  event {", "}"}, 0).closed());
    }

    @Test void modifiersAreTheTextBeforeTheBrace() {
        assertEquals("wait=false then exit", TimelineBlockSyntax.modifiers("\ttimeline wait=false then exit {# a {"));
        assertEquals("", TimelineBlockSyntax.modifiers("timeline # wait=false"));
        assertTrue(TimelineBlockSyntax.startsBlock("timeline{\r"));
    }
}
