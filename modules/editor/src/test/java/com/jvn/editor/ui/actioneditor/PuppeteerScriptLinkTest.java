package com.jvn.editor.ui.actioneditor;

import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PuppeteerScriptLinkTest {
    private static String apply(PuppeteerScriptLink link, String text, String code, boolean reference) {
        var change = link.prepare(text, code, reference);
        assertFalse(change.conflict());
        link.applied(change);
        return text.substring(0, change.start()) + change.text() + text.substring(change.end());
    }

    @Test void insertReopenMoveAndConvertWithoutDuplicates() throws Exception {
        String source = "@label start\r\n  [show hero center]\r\n  \r\nNarrator: Hello\r\n[end]";
        var link = PuppeteerScriptLink.insertAfter(source, 2);
        String code = "timeline {\n  wait 200\n}";
        String first = apply(link, source, code, false);
        assertTrue(first.contains("\r\n  timeline {\r\n    wait 200\r\n  }\r\nNarrator: Hello"));
        String moved = "# new lines\r\n\r\n" + first;
        assertEquals(moved, apply(link, moved, code, false));
        var reopened = PuppeteerScriptLink.existing(moved, link.line(moved), false);
        String converted = apply(reopened, moved, "@external jes_timeline intro wait", true);
        assertEquals(1, converted.lines().filter(line -> line.contains("@jvn-puppeteer-id")).count());
        assertFalse(converted.contains("timeline {"));
        assertTrue(converted.contains("  @external jes_timeline intro wait\r\nNarrator: Hello"));
        assertDoesNotThrow(() -> new VnScriptParser().parseFromString(converted));
        String updated = apply(reopened, converted, "@external jes_timeline exit", true);
        assertFalse(updated.contains("intro wait"));
    }

    @Test void detectConflictAndRejectAmbiguousLinks() {
        var link = PuppeteerScriptLink.insertAfter("@label start", 0);
        String first = apply(link, "@label start", "timeline {\n  wait 100\n}", false);
        var edit = link.prepare(first.replace("100", "300"), "timeline {}", false);
        assertTrue(edit.conflict());
        assertTrue(edit.current().contains("300"));
        assertThrows(IllegalStateException.class, () -> link.prepare(first + "\n" + first, "timeline {}", false));
        assertThrows(IllegalStateException.class, () -> link.prepare("@label start", "timeline {}", false));
    }

    @Test void editedLegacyBlockCanBeComparedAndReferenceCommentsSurvive() {
        String source = "@label start\ntimeline {\n  wait 100\n}\n[end]";
        var link = PuppeteerScriptLink.existing(source, 1, false);
        assertTrue(link.prepare(source.replace("100", "200"), "timeline {}", false).conflict());
        String reference = "@external jes_timeline wave wait  # wave together";
        var command = PuppeteerScriptLink.existing(reference, 0, true);
        String next = apply(command, reference, "@external jes_timeline other", true);
        assertTrue(next.endsWith("other  # wave together"));
        assertEquals(next, apply(command, next, "@external jes_timeline other", true));
    }

    @Test void keepPlaybackModeAndChainAcrossInlineAndReusableEdits() {
        String source = "timeline wait=false then exit {  # play in parallel\n  wait 100\n}  # entrance";
        var link = PuppeteerScriptLink.existing(source, 0, false);
        assertFalse(link.waitsForPlayback());
        String edited = apply(link, source, "timeline {\n  wait 150\n}", false);
        assertTrue(edited.endsWith(source.replace("100", "150")));
        assertTrue(PuppeteerLauncherPanel.resolveSnapshot(edited, 1).hasInlineTimeline());
        assertDoesNotThrow(() -> new VnScriptParser().parseFromString(edited));
        String saved = apply(link, edited, "@external jes_timeline wave", true);
        assertTrue(saved.endsWith("@external jes_timeline wave then exit  # entrance"));
        assertEquals(saved, apply(link, saved, "@external jes_timeline wave", true));
    }

    @Test void updateCallWithoutChangingSyntaxOrSplittingExistingMarker() {
        String source = "@label start\n[call jes_timeline wave sync then exit] # wait for both";
        var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 1);
        assertEquals("wave", snapshot.preferredTimelineName());
        var link = PuppeteerScriptLink.existing(source, 1, true);
        assertTrue(link.waitsForPlayback());
        String first = apply(link, source, "@external jes_timeline wave", true);
        assertTrue(first.endsWith("[call jes_timeline wave then exit] # wait for both"));
        assertFalse(link.waitsForPlayback());
        var another = PuppeteerScriptLink.insertAfter(first, 1);
        String second = apply(another, first, "timeline {\n  wait 100\n}", false);
        assertEquals(second, apply(link, second, "@external jes_timeline wave", true));
        assertEquals(2, second.lines().filter(s -> s.startsWith("# @jvn-puppeteer-id")).count());
    }

    @Test void nestedUnsavedIncludesAndAssetLinksComeFromOpenDocument(@TempDir Path root) throws Exception {
        Path nested = Files.createDirectories(root.resolve("scripts/defs")).resolve("hero.vns");
        Files.writeString(nested, "@charimg hero smile disk.png");
        Files.writeString(nested.resolveSibling("cast.vns"), "@include hero.vns");
        String source = "@include defs/cast.vns\n[show hero center smile]\n[if flag]\n";
        var snapshot = PuppeteerLauncherPanel.resolveProjectSnapshot(source, 2, root.resolve("scripts/main.vns").toFile(),
            root.toFile(), file -> file.equals(nested) ? "# edited\n@charimg hero smile unsaved.png" : null);
        assertEquals("unsaved.png", snapshot.resolveCharacterPath("hero", "smile"));
        var issues = PuppeteerLauncherPanel.sceneIssues(snapshot, root.toFile());
        assertTrue(issues.stream().anyMatch(issue -> issue.target().file().equals(nested.toFile())
            && issue.target().oneBasedLine() == 2 && issue.message().contains("unsaved.png")));
        assertTrue(issues.stream().anyMatch(issue -> issue.message().contains("choices")));
    }

    @Test void newerReferenceWinsAndInlineBoundsIgnoreBracesInStringsAndComments() {
        String source = "timeline {\n  // }\n  event \"}\"\n}\n@external jes_timeline next wait";
        var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 4);
        assertEquals(3, snapshot.inlineTimelineHistory.getFirst().endLine());
        assertFalse(snapshot.hasInlineTimeline());
        assertEquals("next", snapshot.preferredTimelineName());
    }

    @Test void colorsAndQuotedBracesCannotMoveTheEndOfAnEdit() {
        String source = "timeline {\n  event '}'\n  tint { color: #ffee88 }\n}\nNarrator: Keep this";
        var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 4);
        assertEquals(3, snapshot.inlineTimelineHistory.getFirst().endLine());
        var link = PuppeteerScriptLink.existing(source, 0, false);
        assertTrue(apply(link, source, "timeline {\n  wait 100\n}", false).endsWith("}\nNarrator: Keep this"));
    }

    @Test void runningStoryUsesOnlyTheChosenRoute() throws Exception {
        var state = new VnState();
        state.setScenario(new VnScriptParser().parseFromString("@label start\nNarrator: Hello\n[end]"));
        state.showCharacter(CharacterPosition.LEFT, "hero", "smile");
        state.setCurrentBackgroundId("day");
        var snapshot = PuppeteerLauncherPanel.resolveSnapshot("[bg night]\n[show other right]\n@external jes_timeline exit", 2);
        var live = snapshot.fromPreview(state);
        assertEquals("day", live.backgroundId);
        assertEquals(1, live.characters.size());
        assertEquals("hero", live.characters.getFirst().characterId);
        assertFalse(live.hasTimelineContext());
    }
}
