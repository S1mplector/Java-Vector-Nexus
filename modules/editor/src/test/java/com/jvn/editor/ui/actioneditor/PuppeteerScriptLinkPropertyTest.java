package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Opens animations in generated scripts, edits the scripts and applies the animations.
 *
 * <p>A script is a list of {@link Unit}s, such as a line of dialogue or a whole timeline. The edits change that list, so
 * the test knows where the opened animation really is, and compares this with where {@link PuppeteerScriptLink} writes.
 * Each case is built from its number alone. To look into a failure, call {@link Case#run} with the number in its message.
 */
class PuppeteerScriptLinkPropertyTest {
    private static final int CASES = 5000;
    private static final String MARKER = "# @jvn-puppeteer-id ";

    @Test void appliedAnimationsLandWhereTheyWereOpened() {
        int applied = 0;
        int refused = 0;
        int readable = 0;
        int failed = 0;
        // The shortest case of each kind of failure.
        Map<String, String> failures = new TreeMap<>();
        for (int seed = 0; seed < CASES; seed++) {
            Case test = new Case(seed);
            try {
                if (test.run()) applied++;
                else refused++;
                if (test.readable) readable++;
            } catch (AssertionError | RuntimeException | IOException ex) {
                failed++;
                failures.merge(String.valueOf(ex.getMessage()).replaceAll("\\d+", "N").lines().findFirst().orElse(""),
                    "Case " + seed + " " + test.history + ": " + ex + "\n--- opened\n" + test.opened
                        + "\n--- edited\n" + test.edited + "\n--- applied\n" + test.result,
                    (old, now) -> now.length() < old.length() ? now : old);
            }
        }
        if (failed > 0) {
            fail(failed + " of " + CASES + " cases failed in " + failures.size() + " ways. The shortest of each:\n"
                + String.join("\n==========\n", failures.values()));
        }
        // A link that refuses everything would pass the checks above.
        assertTrue(applied > CASES * 3 / 4, applied + " applied, " + refused + " refused");
        assertTrue(readable > applied * 9 / 10, readable + " scripts without errors");
    }

    private enum Kind { TEXT, STRUCTURE, INLINE, REFERENCE }

    /** Neighboring lines that an edit inserts, moves or deletes together. Two units are never equal. */
    private static final class Unit {
        final Kind kind;
        String marker;
        String indent = "";
        List<String> lines;

        Unit(Kind kind, String... lines) {
            this.kind = kind;
            this.lines = new ArrayList<>(List.of(lines));
        }

        boolean timeline() { return kind == Kind.INLINE || kind == Kind.REFERENCE; }

        List<String> text() {
            List<String> all = new ArrayList<>();
            if (marker != null) all.add(indent + marker);
            for (String line : lines) all.add(line.isEmpty() ? line : indent + line);
            return all;
        }

        Unit copy() {
            Unit copy = new Unit(kind, lines.toArray(String[]::new));
            copy.marker = marker;
            copy.indent = indent;
            return copy;
        }
    }

    private static final class Case {
        final Random random;
        final String newline;
        final boolean finalNewline;
        final List<Unit> units = new ArrayList<>();
        final List<String> history = new ArrayList<>();
        int serial;
        /** Whether the game can read the script, so that the steps of the story were compared. */
        boolean readable;
        String opened = "";
        String edited = "";
        String result = "";

        Case(int seed) {
            random = new Random(seed * 7919L + 17);
            newline = random.nextInt(3) == 0 ? "\r\n" : "\n";
            finalNewline = random.nextBoolean();
        }

        /** Returns whether the animation was applied; {@code false} if the link refused for a good reason. */
        boolean run() throws IOException {
            build();
            opened = text(units);
            return chance(2) && units.stream().anyMatch(Unit::timeline) ? updateExisting() : insertNew();
        }

        // --- Opening, editing and applying

        private boolean updateExisting() throws IOException {
            List<Unit> timelines = units.stream().filter(Unit::timeline).toList();
            Unit target = timelines.get(random.nextInt(timelines.size()));
            boolean reference = target.kind == Kind.REFERENCE;
            int start = startLine(units, target);
            int cursor = start + random.nextInt(target.lines.size());
            var snapshot = PuppeteerLauncherPanel.resolveSnapshot(opened, cursor);
            assertEquals(!reference, snapshot.hasInlineTimeline(), "kind of timeline at line " + cursor);
            assertEquals(start, reference ? snapshot.referencedTimelineLine : snapshot.inlineTimelineStartLine);
            var link = PuppeteerScriptLink.existing(opened, start, reference);
            assertEquals(start, link.line(opened));
            boolean waits = link.waitsForPlayback();

            List<String> originalLines = List.copyOf(target.lines);
            String originalMarker = target.marker;
            List<String> originalText = target.text();
            boolean unique = units.stream().filter(unit -> stripped(unit.lines).equals(stripped(originalLines))).count() == 1;

            edit(target, true);
            edited = text(units);
            List<String> lastText = target.text();
            List<Unit> copies = units.stream()
                .filter(unit -> unit.text().equals(originalText) || unit.text().equals(lastText)).toList();
            // To the link, copying and deleting the original is moving it.
            if (!units.contains(target) && unique && copies.size() == 1) target = copies.getFirst();
            boolean present = units.contains(target);
            if (originalMarker != null) {
                // The comment says which animation it is, even if it was copied.
                List<Unit> withMarker = units.stream().filter(unit -> originalMarker.equals(unit.marker)).toList();
                present = !withMarker.isEmpty();
                if (withMarker.size() == 1) target = withMarker.getFirst();
            }
            boolean changed = !target.lines.equals(originalLines);
            Unit found = target;
            boolean copied = units.stream().filter(unit -> unit != found && unit.timeline())
                .anyMatch(unit -> originalMarker != null && originalMarker.equals(unit.marker)
                    || stripped(unit.lines).equals(stripped(originalLines)));
            String code = timelineCode(random.nextInt(900));
            boolean reusable = reference;
            if (!reference && chance(4)) reusable = true;
            if (reusable) code = "@external jes_timeline saved" + random.nextInt(9) + (waits ? " wait" : "");

            PuppeteerScriptLink.Change change;
            try {
                change = link.prepare(edited, code, reusable);
            } catch (IllegalStateException refusal) {
                assertFalse(refusal.getMessage().isBlank());
                boolean certain = present && !copied
                    && (originalMarker != null || !changed && (unique || history.isEmpty()));
                assertFalse(certain, "refused although the animation is still there: " + refusal.getMessage());
                return false;
            }
            assertTrue(present, "an animation that is gone was applied to other text");
            int index = units.indexOf(target);
            // If the original was edited, or lines around it were moved or deleted, nobody can tell which of the two it is.
            if (originalMarker == null
                && (changed || history.stream().anyMatch(edit -> edit.startsWith("move") || edit.equals("delete")))) {
                for (Unit copy : copies) {
                    if (offset(edited, startLine(units, copy)) == change.start()) {
                        index = units.indexOf(copy);
                        target = copy;
                        changed = !copy.lines.equals(originalLines);
                    }
                }
            }
            int line = startLine(units, units.get(index));
            assertEquals(offset(edited, line), change.start(), "start of the replaced text");
            assertEquals(offset(edited, line + target.lines.size() - 1), lineStart(edited, change.end()),
                "last replaced line");
            assertEquals(changed, change.conflict(), "conflict");
            return finish(link, change, code, reusable, waits, false);
        }

        private boolean insertNew() throws IOException {
            int lines = opened.split("\n", -1).length;
            int cursor = switch (random.nextInt(6)) {
                case 0 -> 0;
                case 1 -> lines - 1;
                default -> random.nextInt(lines);
            };
            // Same choice as in PuppeteerSourceSession.
            int after = cursor;
            for (var block : PuppeteerLauncherPanel.resolveSnapshot(opened, cursor).inlineTimelineHistory) {
                if (block.startLine() <= after && block.endLine() >= after) after = block.endLine();
            }
            var link = PuppeteerScriptLink.insertAfter(opened, after);
            assertTrue(link.isNew());
            int line = link.line(opened);
            Unit anchor = unitAt(line);
            if (line != after) {
                // Moved below lines that belong together, or below the name of the scenario.
                assertTrue(line > after);
                assertEquals(Kind.STRUCTURE, anchor.kind);
                assertEquals(firstLine(units, anchor) + anchor.text().size() - 1, line);
            }

            edit(anchor, false);
            edited = text(units);
            String code = timelineCode(random.nextInt(900));
            boolean reusable = chance(4);
            if (reusable) code = "@external jes_timeline saved wait";
            PuppeteerScriptLink.Change change;
            try {
                change = link.prepare(edited, code, reusable);
            } catch (IllegalStateException refusal) {
                assertFalse(refusal.getMessage().isBlank());
                boolean plain = anchor != null && units.contains(anchor)
                    && anchor.lines.stream().anyMatch(text -> text.contains("\u00b7"));
                assertFalse(history.isEmpty() || plain, "refused although the line is still there");
                return false;
            }
            assertFalse(change.conflict());
            if (anchor != null && !(anchor.kind == Kind.TEXT && anchor.lines.getFirst().isBlank())) {
                assertTrue(units.contains(anchor), "a deleted line was used");
                int first = offset(edited, firstLine(units, anchor));
                Unit lowest = lastChoice(anchor);
                int last = firstLine(units, lowest) + lowest.text().size() - 1;
                int end = last + 1 < edited.split("\n", -1).length ? offset(edited, last + 1) : edited.length();
                assertTrue(change.start() >= first && change.start() <= end, "not at the line that was open");
            }
            return finish(link, change, code, reusable, true, true);
        }

        /** Returns the last of several choices that are one question since the lines between them were deleted. */
        private Unit lastChoice(Unit anchor) {
            int from = units.indexOf(anchor);
            while (from > 0 && skipped(units.get(from))) from--;
            if (!units.get(from).lines.getFirst().startsWith("> Left")) return anchor;
            Unit last = anchor;
            for (Unit unit : units.subList(from, units.size())) {
                if (unit.lines.getFirst().startsWith("> Left")) {
                    if (units.indexOf(unit) > units.indexOf(anchor)) last = unit;
                } else if (!skipped(unit)) {
                    break;
                }
            }
            return last;
        }

        /** Returns lines as the link compares them. */
        private static List<String> stripped(List<String> lines) { return lines.stream().map(String::strip).toList(); }

        private static boolean skipped(Unit unit) {
            return unit.kind == Kind.TEXT && (unit.lines.getFirst().isBlank() || unit.lines.getFirst().startsWith("#"));
        }

        private boolean finish(PuppeteerScriptLink link, PuppeteerScriptLink.Change change, String code,
                               boolean reusable, boolean waits, boolean added) throws IOException {
            link.applied(change);
            result = replace(edited, change);
            assertTrue(result.startsWith(edited.substring(0, change.start())));
            assertTrue(result.endsWith(edited.substring(change.end())));
            if (edited.contains("\r\n")) assertEquals(-1, result.replace("\r\n", "").indexOf('\n'), "mixed line endings");

            List<String> story = story(edited);
            if (story != null) {
                readable = true;
                List<String> now = story(result);
                assertNotNull(now, "the script has errors after applying");
                if (added) {
                    int place = 0;
                    while (place < story.size() && story.get(place).equals(now.get(place))) place++;
                    assertEquals("timeline", now.remove(place));
                }
                assertEquals(story, now, "the other steps of the story");
            }

            checkBlock(link, result, code, reusable);
            if (waits != link.waitsForPlayback()) fail("playback changed from waiting=" + waits);
            var again = link.prepare(result, code, reusable);
            assertFalse(again.conflict());
            assertEquals(result, replace(result, again), "applied twice");

            // A reopened animation and a script that goes on changing.
            var reopened = PuppeteerScriptLink.existing(result, link.line(result), reusable);
            assertEquals(result, replace(result, reopened.prepare(result, code, reusable)), "reopened and applied");
            String later = "Ayşe: Later \ud83c\udf19" + newline + newline + result + newline + "Narrator: The end";
            String other = reusable ? "@external jes_timeline other" : timelineCode(901);
            var next = link.prepare(later, other, reusable);
            assertFalse(next.conflict());
            link.applied(next);
            String last = replace(later, next);
            assertEquals(story(later), story(last));
            checkBlock(link, last, other, reusable);
            return true;
        }

        /** Checks the line of the link and that the scene at each line of the block has the applied animation. */
        private void checkBlock(PuppeteerScriptLink link, String script, String code, boolean reusable) {
            int line = link.line(script);
            String[] lines = script.split("\\r?\\n", -1);
            assertTrue(lines[line - 1].strip().startsWith(MARKER), "marker above line " + line);
            if (reusable) {
                String name = PuppeteerScriptLink.referenceName(lines[line]);
                assertEquals(code.split(" ")[2], name);
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot(script, line);
                assertEquals(name, snapshot.preferredTimelineName());
                assertEquals(line, snapshot.referencedTimelineLine);
                return;
            }
            for (int at = line; at < lines.length; at++) {
                var snapshot = PuppeteerLauncherPanel.resolveSnapshot(script, at);
                assertTrue(snapshot.hasInlineTimeline());
                assertEquals(line, snapshot.inlineTimelineStartLine);
                assertEquals(words(code), words("timeline {\n" + snapshot.inlineTimelineBody + "}"));
                if (snapshot.inlineTimelineHistory.getLast().endLine() == at) break;
            }
        }

        // --- Edits

        private void edit(Unit target, boolean existing) {
            for (int edits = random.nextInt(4); edits > 0; edits--) {
                int operation = random.nextInt(existing ? 10 : 6);
                switch (operation) {
                    case 0, 1, 2 -> {
                        history.add("insert");
                        units.add(place(), chance(5) ? blank() : dialogue());
                    }
                    case 3 -> {
                        Unit gone = free(target);
                        if (gone == null) continue;
                        history.add("delete");
                        units.remove(gone);
                    }
                    case 4 -> {
                        Unit away = free(target);
                        if (away == null) continue;
                        history.add("move another");
                        units.remove(away);
                        units.add(place(), away);
                    }
                    case 5 -> {
                        if (target == null || target.kind == Kind.STRUCTURE || !chance(3)) continue;
                        history.add("delete opened");
                        units.remove(target);
                    }
                    case 6 -> {
                        if (!units.contains(target)) continue;
                        history.add("edit opened");
                        if (target.kind == Kind.REFERENCE) target.lines = List.of("@external jes_timeline edited" + serial++);
                        else target.lines.add(openingLine(target) + 1, "  wait " + (2000 + serial++));
                    }
                    case 7 -> {
                        if (!units.contains(target) || !chance(2)) continue;
                        history.add("copy opened");
                        units.add(place(), target.copy());
                    }
                    case 8 -> {
                        if (target.marker == null || !chance(3)) continue;
                        history.add("delete the comment");
                        target.marker = null;
                    }
                    default -> {
                        if (!units.contains(target)) continue;
                        history.add("move");
                        units.remove(target);
                        units.add(place(), target);
                    }
                }
            }
        }

        /** Returns a random place. Below a display preset, the game would take dialogue for one of its entries. */
        private int place() {
            int place = random.nextInt(units.size() + 1);
            return place > 0 && units.get(place - 1).lines.getFirst().startsWith("@displaypreset") ? place + 1 : place;
        }

        private static int openingLine(Unit inline) {
            return TimelineBlockSyntax.find(inline.lines.toArray(String[]::new), 0).opening();
        }

        /** Returns a unit that isn't the target and can be taken out without breaking the script. */
        private Unit free(Unit target) {
            List<Unit> free = units.stream().filter(unit -> unit != target && unit.kind != Kind.STRUCTURE).toList();
            return free.isEmpty() ? null : free.get(random.nextInt(free.size()));
        }

        // --- Generated scripts

        private void build() {
            if (chance(40)) return;
            if (chance(8)) units.add(chance(2) ? blank() : new Unit(Kind.TEXT, "# header \u00b7 " + serial++));
            if (chance(8)) units.add(new Unit(Kind.STRUCTURE, "@scenario story"));
            if (chance(6)) units.add(new Unit(Kind.STRUCTURE, "@charlayer hero body body.png"));
            if (!units.isEmpty() && units.getLast().lines.getFirst().startsWith("@charlayer")) {
                units.add(new Unit(Kind.STRUCTURE, "@charpreset hero smile \\", "  $body"));
            }
            if (chance(8)) units.add(new Unit(Kind.STRUCTURE, "@displaypreset duo", "one = hero left", "", "two = hero right"));
            if (!units.isEmpty()) units.add(new Unit(Kind.STRUCTURE, "@label start"));
            section("", 2 + random.nextInt(6), 0);
        }

        private void section(String indent, int count, int depth) {
            for (int i = 0; i < count; i++) {
                int first = units.size();
                switch (random.nextInt(depth < 2 ? 12 : 9)) {
                    case 0, 1, 2 -> units.add(dialogue());
                    case 3 -> units.add(blank());
                    case 4 -> units.add(new Unit(Kind.TEXT, "# note \u00b7 } { ' " + serial++));
                    case 5, 6 -> units.add(inline());
                    case 7 -> units.add(reference());
                    case 8 -> units.add(chance(3) ? java() : new Unit(Kind.TEXT, "[wait " + (100 + serial++) + "]"));
                    case 9 -> {
                        units.add(new Unit(Kind.STRUCTURE, "[menu]"));
                        for (int choice = 1 + random.nextInt(2); choice > 0; choice--) {
                            units.add(new Unit(Kind.STRUCTURE, "> Choice " + serial++));
                            section(indent + (chance(2) ? "  " : "\t"), random.nextInt(3), depth + 1);
                        }
                        units.add(new Unit(Kind.STRUCTURE, "[/menu]"));
                    }
                    case 10 -> {
                        units.add(new Unit(Kind.STRUCTURE, "[if flag" + serial++ + "]"));
                        section(indent + "    ", random.nextInt(3), depth + 1);
                        if (chance(2)) {
                            units.add(new Unit(Kind.STRUCTURE, "[else]"));
                            section(indent + "    ", random.nextInt(2), depth + 1);
                        }
                        units.add(new Unit(Kind.STRUCTURE, "[endif]"));
                    }
                    default -> {
                        if (depth == 0) units.add(new Unit(Kind.STRUCTURE, "> Left " + serial++, "", "> Right " + serial++));
                    }
                }
                for (Unit unit : units.subList(first, units.size())) {
                    if (unit.indent.isEmpty()) unit.indent = indent;
                }
            }
        }

        private Unit dialogue() {
            String[] words = {"Narrator: Hello", "Ayşe: İyi günler", "春: こんにちは", "Hero: \ud83d\ude00 {brace", "Hero: It's } fine"};
            return new Unit(Kind.TEXT, words[random.nextInt(words.length)] + " \u00b7 " + serial++);
        }

        private Unit blank() { return new Unit(Kind.TEXT, ""); }

        private Unit java() {
            return new Unit(Kind.STRUCTURE, "[java]", "int x" + serial++ + " = 1;", "", "if (x > 0) { x++; }", "[/java]");
        }

        private Unit reference() {
            String name = chance(3) ? "wave" : "wave_" + random.nextInt(3);
            String modifiers = pick("", " wait", " sync", " WAIT=true", " wait=false", " block then exit", " chain=exit,bow await",
                " then=exit");
            Unit unit = new Unit(Kind.REFERENCE, chance(3) ? "[call jes_timeline " + name + modifiers + "]"
                : "@external jes_timeline " + name + modifiers + pick("", "", "  # note"));
            if (chance(3)) unit.marker = marker();
            return unit;
        }

        private Unit inline() {
            String note = pick("", "", "  # note } {", " # it's");
            String header = "timeline" + pick("", "", " wait=false", " async", " nowait then exit", " chain=exit,bow",
                " sync async", " fire_and_forget");
            List<String> lines = new ArrayList<>();
            if (header.equals("timeline") && chance(3)) {
                lines.add(header + note);
                if (chance(3)) lines.add("  # brace below {");
                lines.add("{");
            } else {
                lines.add(header + pick(" {", "{") + pick(note, "#glued"));
            }
            // Few different bodies, so that some scripts have the same animation more than once.
            int variant = random.nextInt(7);
            lines.addAll(switch (variant) {
                case 0 -> List.<String>of();
                case 1 -> List.of("  wait 100");
                case 2 -> List.of("  move \"hero\" {", "    x: 10 dur: 100", "  }", "", "  # } closing", "  wait 5 # {");
                case 3 -> List.of("  event \"say } \\\" {\"", "  event '}'");
                case 4 -> List.of("  tint { color: #ffee88 }", "  event \"open\" { url: https://a.example }");
                case 5 -> List.of("  event \"don't\" {", "    text: don't", "  }", "  event \"hero\" { id: a#b }");
                default -> List.of("  wait " + (100 + serial++), "  // it's a comment");
            });
            lines.add("}" + pick("", "", "  # entrance", "#glued", "   "));
            Unit unit = new Unit(Kind.INLINE, lines.toArray(String[]::new));
            if (chance(3)) unit.marker = marker();
            return unit;
        }

        private String marker() { return MARKER + new java.util.UUID(7, serial++); }

        private static String timelineCode(int number) {
            return "timeline {\n  // @jvn-puppeteer-entity name=hero\n\n  move \"hero\" {\n    x: " + number
                + "\n    dur: 100\n  }\n}\n";
        }

        private boolean chance(int of) { return random.nextInt(of) == 0; }

        private String pick(String... choices) { return choices[random.nextInt(choices.length)]; }

        // --- Positions

        private String text(List<Unit> units) {
            List<String> lines = new ArrayList<>();
            for (Unit unit : units) lines.addAll(unit.text());
            return String.join(newline, lines) + (finalNewline && !lines.isEmpty() ? newline : "");
        }

        private static int firstLine(List<Unit> units, Unit wanted) {
            int line = 0;
            for (Unit unit : units) {
                if (unit == wanted) return line;
                line += unit.text().size();
            }
            throw new AssertionError("unit is gone");
        }

        /** Returns the first line of the animation itself, below its marker. */
        private static int startLine(List<Unit> units, Unit unit) {
            return firstLine(units, unit) + (unit.marker == null ? 0 : 1);
        }

        /** Returns the unit of a line, or {@code null} for the empty line at the end. */
        private Unit unitAt(int line) {
            for (Unit unit : units) {
                line -= unit.text().size();
                if (line < 0) return unit;
            }
            return null;
        }

        private static int offset(String text, int line) {
            int at = 0;
            for (int i = 0; i < line; i++) at = text.indexOf('\n', at) + 1;
            return at;
        }

        private static int lineStart(String text, int offset) { return text.lastIndexOf('\n', offset - 1) + 1; }

        private static String replace(String text, PuppeteerScriptLink.Change change) {
            assertNotNull(change.text());
            return text.substring(0, change.start()) + change.text() + text.substring(change.end());
        }

        private static String words(String code) { return code.strip().replaceAll("\\s+", " "); }

        /**
         * Returns what the story does, or {@code null} if the script has errors. All timelines are the same here. Jumps are
         * left out, because the parser adds them around the lines of a choice.
         */
        private static List<String> story(String script) {
            try {
                List<String> steps = new ArrayList<>();
                for (VnNode node : new VnScriptParser().parseFromString(script).getNodes()) {
                    if (node.getType() == VnNodeType.JUMP) continue;
                    var command = node.getExternalCommand();
                    if (command != null && command.getProvider().startsWith("jes_timeline")) {
                        steps.add("timeline");
                        continue;
                    }
                    steps.add(node.getType() + " " + node.getWaitMs()
                        + (node.getDialogue() == null ? "" : node.getDialogue().getText())
                        + (node.getChoices() == null ? "" : node.getChoices().stream().map(Choice::getText).toList())
                        + (command == null ? "" : command.getPayload().replaceAll("\u00a7LINE\u00a7\\d+|__if_\\w+", "")));
                }
                return steps;
            } catch (IOException ex) {
                return null;
            }
        }
    }
}
