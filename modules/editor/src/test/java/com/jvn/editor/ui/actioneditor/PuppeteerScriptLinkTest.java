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

    private static final String BLOCK = "timeline {\n  wait 100\n}\n";
    private static final String CODE = "timeline {\n  wait 900\n}";

    private static int appliedLine(PuppeteerScriptLink link, String text) {
        var change = link.prepare(text, CODE, false);
        return (int) text.substring(0, change.start()).chars().filter(c -> c == '\n').count();
    }

    @Test void aNameThatStartsLikeAnotherIsNotACopy() {
        String source = "@external jes_timeline wave\n@external jes_timeline wave_out";
        var link = PuppeteerScriptLink.existing(source, 0, true);
        assertEquals(0, link.line(source));
        String edited = "Narrator: New\n" + source;
        assertTrue(apply(link, edited, "@external jes_timeline bow", true).endsWith("timeline bow\n@external jes_timeline wave_out"));
        // Deleted, so that only the longer name is left.
        var deleted = PuppeteerScriptLink.existing(source, 0, true);
        assertThrows(IllegalStateException.class, () -> deleted.prepare("@external jes_timeline wave_out", CODE, false));
    }

    @Test void equalAnimationsAreToldApartByTheirPlace() {
        String source = "A: One\n" + BLOCK + "A: Two\n" + BLOCK + "A: Three";
        var first = PuppeteerScriptLink.existing(source, 1, false);
        var second = PuppeteerScriptLink.existing(source, 5, false);
        assertEquals(1, appliedLine(first, source));
        assertEquals(5, appliedLine(second, source));
        String edited = "A: Zero\n" + source.replace("A: Two", "A: Two\nA: And a half") + "\nA: Four";
        assertEquals(2, appliedLine(first, edited));
        assertEquals(7, appliedLine(second, edited));
        // One of them is gone. The other one must not be taken for it.
        String one = "A: One\nA: Two\n" + BLOCK + "A: Three";
        assertThrows(IllegalStateException.class, () -> first.prepare(one, CODE, false));
        assertEquals(2, appliedLine(second, one));
    }

    @Test void aNewAnimationDoesNotGoToAnotherLineThatLooksTheSame() {
        String source = "A: One\n\nA: Two\n\nA: Three";
        var link = PuppeteerScriptLink.insertAfter(source, 1);
        assertEquals(1, appliedLine(link, "A: One\n\nA: Two\nA: Three"));
        assertEquals(2, appliedLine(link, "A: Zero\nA: One\n\nA: Two\n\nA: Three\nA: Four"));
        assertEquals(1, appliedLine(link, "A: One\n\n\nA: Two\n\nA: Three"));
        assertThrows(IllegalStateException.class, () -> link.prepare("A: One\nA: Two\n\nA: Three", CODE, false));
        // The launch line is the start of another line now.
        var dialogue = PuppeteerScriptLink.insertAfter("A: Hi\nA: Hi there", 0);
        assertThrows(IllegalStateException.class, () -> dialogue.prepare("A: Hi there", CODE, false));
    }

    @Test void theNextAnimationIsNotTakenForADeletedOne() {
        String next = "timeline {\n  wait 200\n}\nA: End";
        String source = "A: One\n" + BLOCK + next;
        var unmarked = PuppeteerScriptLink.existing(source, 1, false);
        assertThrows(IllegalStateException.class, () -> unmarked.prepare("A: One\n" + next, CODE, false));

        var marked = PuppeteerScriptLink.existing(source, 1, false);
        String applied = apply(marked, source, BLOCK, false);
        String deleted = applied.replace(BLOCK, "");
        assertTrue(deleted.contains("@jvn-puppeteer-id"));
        assertThrows(IllegalStateException.class, () -> marked.prepare(deleted, CODE, false));
        // Giving it the content of the next one by hand is an edit to review.
        assertTrue(marked.prepare(applied.replace("100", "200"), CODE, false).conflict());
    }

    @Test void otherLineEndingsAreNotAConflict() {
        var link = PuppeteerScriptLink.existing(BLOCK, 0, false);
        assertFalse(link.prepare(BLOCK.replace("\n", "\r\n"), CODE, false).conflict());
    }

    @Test void declarationsInsertedAboveAreNotAnEdit() {
        String source = "A: One\n" + BLOCK + "A: Two\n" + BLOCK;
        var link = PuppeteerScriptLink.existing(source, 5, false);
        String prefix = "@background a a.png\n\n";
        link.prepended(source, prefix);
        assertEquals(7, appliedLine(link, prefix + source));
    }

    /** Inserts an animation at each line and checks that it only adds one step to the story, where expected. */
    private static void assertInsertedBelow(String source, int first, int last, int expected) throws Exception {
        int steps = new VnScriptParser().parseFromString(source).getNodes().size();
        for (int line = first; line <= last; line++) {
            var link = PuppeteerScriptLink.insertAfter(source, line);
            assertEquals(expected, link.line(source), "opened at line " + line);
            String applied = apply(link, source, CODE, false);
            assertEquals(steps + 1, new VnScriptParser().parseFromString(applied).getNodes().size());
            assertEquals(expected + 2, link.line(applied));
        }
    }

    @Test void aNewAnimationDoesNotSplitLinesThatBelongTogether() throws Exception {
        assertInsertedBelow("@scenario a\n@charlayer a body a.png\n@charpreset a smile \\\n  $body\nA: Hi", 2, 3, 3);
        assertInsertedBelow("A: Hi\n[java]\nint a = 1;\n\n[/java]\nA: Bye", 1, 4, 4);
        assertInsertedBelow("A: Hi\n[init java]\n\nint a = 1;\n[/init]", 1, 4, 4);
        assertInsertedBelow("@displaypreset duo\none = a left\n\n# second\ntwo = b right\n[wait 1]", 0, 4, 4);
        assertInsertedBelow("A: Hi\n" + BLOCK + "A: Bye", 1, 3, 3);
        assertInsertedBelow("A: Hi\n> One\n\n> Two\nA: Bye", 1, 3, 3);
    }

    @Test void linesThatBelongTogetherAfterAnEditAreNotSplitEither() {
        var link = PuppeteerScriptLink.insertAfter("> One\nA: Hi\n> Two", 0);
        assertEquals(1, link.line("> One\n> Two"));
    }

    @Test void aNewAnimationStaysWithItsChoiceInAMenu() throws Exception {
        assertInsertedBelow("[menu]\n> One\n  A: First\n> Two\n  A: Second\n[/menu]\n> Three\n> Four", 2, 2, 2);
        String menu = "[menu]\n> One\n  A: First\n> Two\n  A: Second\n[/menu]";
        assertEquals(1, PuppeteerScriptLink.insertAfter(menu, 1).line(menu));
    }

    @Test void aNewAnimationGoesBelowTheScenarioName() throws Exception {
        assertInsertedBelow("# My story\n\n@scenario story\nA: Hi", 0, 2, 2);
        assertInsertedBelow("# My story\n\n@scenario story\nA: Hi", 3, 3, 3);
    }

    @Test void commentsInTheHeaderAndBehindTheEndStay() throws Exception {
        for (String header : new String[] {"timeline wait=false {#loud", "timeline  # a {\n\n{ # b", "timeline async{ # it's"}) {
            String source = header + "\n  event \"a\" { text: \"x } # y\" }\n}# end\nA: Hi";
            var link = PuppeteerScriptLink.existing(source, 0, false);
            String applied = apply(link, source, CODE, false);
            assertTrue(applied.endsWith("\n" + header + "\n  wait 900\n}# end\nA: Hi"), applied);
            assertEquals(applied, apply(link, applied, CODE, false));
            assertEquals(3, new VnScriptParser().parseFromString(source + "\nA: Bye").getNodes().size());

            String saved = apply(link, applied, "@external jes_timeline wave", true);
            assertTrue(saved.endsWith("\n@external jes_timeline wave # end\nA: Hi"), saved);
            assertEquals("wave", PuppeteerLauncherPanel.resolveSnapshot(saved, 1).preferredTimelineName());
        }
    }

    @Test void waitingIsDecidedLikeInTheGame() {
        for (String waits : new String[] {"", "then exit", "sync async", "async await", "wait=false block", "WAIT=true nowait"}) {
            assertTrue(PuppeteerScriptLink.existing("timeline " + waits + " {\n}", 0, false).waitsForPlayback(), waits);
        }
        for (String runs : new String[] {"wait=false", "fire", "NO_WAIT then exit", "sync wait=false"}) {
            assertFalse(PuppeteerScriptLink.existing("timeline " + runs + " {\n}", 0, false).waitsForPlayback(), runs);
        }
        assertFalse(PuppeteerScriptLink.existing("@external jes_timeline a async", 0, true).waitsForPlayback());
        assertFalse(PuppeteerScriptLink.existing("[call jes_timeline a wait wait=false]", 0, true).waitsForPlayback());
        assertTrue(PuppeteerScriptLink.existing("[call jes_timeline a wait=false sync]", 0, true).waitsForPlayback());
    }

    @Test void spacesBehindAnAnimationAreNotAnEdit() {
        String source = BLOCK.strip() + "  \nA: Hi";
        var link = PuppeteerScriptLink.existing(source, 0, false);
        String saved = apply(link, source, "@external jes_timeline wave", true);
        assertEquals(saved, apply(link, saved, "@external jes_timeline wave", true));
    }

    @Test void newLinesEndLikeTheLinesAroundThem() {
        String source = "A: One\r\nA: Two\nA: Three";
        assertTrue(apply(PuppeteerScriptLink.insertAfter(source, 0), source, CODE, false).contains("}\r\nA: Two\nA: Three"));
        assertFalse(apply(PuppeteerScriptLink.insertAfter(source, 1), source, CODE, false).contains("}\r"));
    }

    @Test void aPlaceBelowAnAnimationBelongsToThatAnimation() {
        String other = "timeline {\n  wait 200\n}\n";
        String source = other + "A: One\n" + BLOCK;
        var link = PuppeteerScriptLink.insertAfter(source, 4);
        assertEquals(6, link.line(source));
        assertEquals(7, link.line(source.replace("  wait 100", "  wait 100\n  wait 300")));
        // Only the closing brace at the end looks the same.
        assertThrows(IllegalStateException.class, () -> link.line("A: One\n" + other));
    }

    @Test void anAnimationIsNotMixedUpWithItsNewCopy() {
        String source = "A: One\n" + BLOCK + "A: Two\nA: Three";
        var link = PuppeteerScriptLink.existing(source, 1, false);
        assertEquals(1, link.line("A: One\n" + BLOCK + "A: Two\n" + BLOCK + "A: Three"));
        // Either of them could be the copy.
        String unclear = "A: One\nA: New\n" + BLOCK + "A: Newer\n" + BLOCK + "A: Two\nA: Three";
        assertThrows(IllegalStateException.class, () -> link.line(unclear));
        String adjacent = "A: One\n" + BLOCK + BLOCK + "A: Two\nA: Three";
        assertThrows(IllegalStateException.class, () -> link.line(adjacent));
    }

    @Test void anAnimationAppliedFromAnotherWindowKeepsItsIdentifier() {
        String source = "A: One\n" + BLOCK + "A: Two";
        var first = PuppeteerScriptLink.existing(source, 1, false);
        var second = PuppeteerScriptLink.existing(source, 1, false);
        String applied = apply(first, source, BLOCK, false);
        assertThrows(IllegalStateException.class, () -> second.prepare(applied, CODE, false));
        String changed = apply(first, applied, CODE, false);
        assertThrows(IllegalStateException.class, () -> second.prepare(changed, CODE, false));
    }
}
