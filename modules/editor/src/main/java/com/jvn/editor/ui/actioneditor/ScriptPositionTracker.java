package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds lines of a story script again after the script was edited.
 *
 * <p>The tracker keeps the script as it was when the lines were known, and compares it with the current text. It isn't
 * told about single edits. {@link PuppeteerScriptLink} uses it for the place where a new animation goes, and for an
 * animation without an identifying comment.
 *
 * <p>A wrong answer would replace another animation, so the tracker only answers if the text leaves no doubt, and
 * returns {@link #UNKNOWN} otherwise. A script often has the same animation or an empty line several times. Such lines
 * are told apart by what is around them. It tries, in this order:
 * <ol>
 *   <li>The lines are outside of the part that changed, and more than braces and empty lines show this.
 *   <li>Their text is in both scripts exactly once.
 *   <li>Their text together with a few lines around it is in both scripts exactly once.
 *   <li>Between the nearest lines above and below that are unique in both scripts, their text is there as often as
 *       before. They are then the same one of these, counted from above.
 *   <li>For an animation that was edited, the same rule with any animation instead of its text.
 * </ol>
 * If the script has the tracked text more or less often than before, everything up to the nearest unique lines has to be
 * unchanged as well.
 *
 * <p>Spaces at both ends of a line and the kind of line ending don't matter. Lines are counted from 0. Each search reads
 * both scripts completely, so it is meant for actions of the user and not for every key press.
 */
final class ScriptPositionTracker {
    /** Result of {@link #find} if the lines are gone or there is more than one candidate. */
    static final int UNKNOWN = -1;

    private static final int MAX_CONTEXT = 4;

    /** What the tracked lines are. */
    enum Kind {
        /** Lines that aren't an animation. If one of them is edited, they can't be found any more. */
        LINES,
        /** A complete {@code timeline { ... }} block. */
        INLINE,
        /** One line that plays a named animation. */
        REFERENCE
    }

    private final Kind kind;
    private String original;
    private int first;
    private final int count;

    /**
     * Remembers lines of a script.
     *
     * @param original the script
     * @param first the first of the lines
     * @param count number of lines, at least 1
     * @param kind what the lines are, which decides whether they can be found after they were edited themselves
     */
    ScriptPositionTracker(String original, int first, int count, Kind kind) {
        this.original = original;
        this.first = first;
        this.count = count;
        this.kind = kind;
    }

    /** Takes note of text that was put in front of the script. It has to end with a line ending. */
    void prepended(String prefix) {
        original = prefix + original;
        first += (int) prefix.chars().filter(c -> c == '\n').count();
    }

    /**
     * Returns the line where the tracked lines start now, or {@link #UNKNOWN}.
     *
     * <p>An animation at that line may have been edited, so compare its text before replacing it.
     */
    int find(String current) {
        if (current.equals(original)) return first;
        List<String> before = lines(original);
        List<String> now = lines(current);
        List<String> tracked = before.subList(first, first + count);
        boolean telling = telling(tracked);
        int line = find(before, now, tracked, telling);
        List<Integer> same = occurrences(now, tracked);
        if (!telling || !same.contains(line) || same.size() == occurrences(before, tracked).size()) return line;
        // Only the lines around it can show that it is neither a new copy nor another one that was left.
        return sameNeighbors(before, now, line) ? line : UNKNOWN;
    }

    private int find(List<String> before, List<String> now, List<String> tracked, boolean telling) {
        int outside = outsideOfChange(before, now);
        if (outside != UNKNOWN) return outside;
        if (telling && occurrences(before, tracked).size() == 1) {
            List<Integer> found = occurrences(now, tracked);
            if (found.size() == 1) {
                // The same text elsewhere can also be a copy, if the original was edited afterwards.
                int edited = edited(before, now);
                return edited == UNKNOWN || edited == found.getFirst() ? found.getFirst() : UNKNOWN;
            }
        }
        int line = withContext(before, now);
        if (line == UNKNOWN) line = betweenLandmarks(before, now, tracked, telling);
        return line == UNKNOWN ? edited(before, now) : line;
    }

    /** Returns whether both sides are the same as before, up to the nearest landmark or the end of the script. */
    private boolean sameNeighbors(List<String> before, List<String> now, int line) {
        Region region = region(before, now);
        return region != null && line - region.nowAbove == first - region.above && region.nowBelow - line == region.below - first
            && before.subList(region.above + 1, region.below).equals(now.subList(region.nowAbove + 1, region.nowBelow));
    }

    /**
     * Returns whether an animation in the current script is one that the script already had besides the tracked one.
     * That happens if the tracked animation is deleted and the next one moves up to its place. An animation whose text
     * was copied isn't taken for the one it was copied from, because there is one more of them then.
     *
     * @param first first line of the animation in the current script
     * @param count its number of lines
     */
    boolean isOther(String current, int first, int count) {
        return isOther(lines(original), lines(current), first, count);
    }

    private boolean isOther(List<String> before, List<String> now, int first, int count) {
        List<String> block = now.subList(first, first + count);
        List<Integer> known = occurrences(before, block);
        return !known.isEmpty() && !known.contains(this.first) && occurrences(now, block).size() <= known.size();
    }

    /**
     * Returns the line if the tracked lines are above or below everything that changed. Lines that are equal to their
     * neighbors make it unclear which of them is new. They count as changed, so that they aren't mixed up.
     */
    private int outsideOfChange(List<String> before, List<String> now) {
        int shorter = Math.min(before.size(), now.size());
        int top = 0;
        while (top < shorter && before.get(top).equals(now.get(top))) top++;
        if (top == before.size() && top == now.size()) return first;
        int bottom = 0;
        while (bottom < shorter
            && before.get(before.size() - 1 - bottom).equals(now.get(now.size() - 1 - bottom))) bottom++;
        if (first + count <= Math.min(top, shorter - bottom) && telling(before.subList(0, first + count))) return first;
        int fromEnd = before.size() - first;
        // Any script can end with the same brace.
        return fromEnd <= Math.min(bottom, shorter - top) && telling(before.subList(first, before.size()))
            ? now.size() - fromEnd : UNKNOWN;
    }

    /** Looks for the tracked lines with one to {@link #MAX_CONTEXT} lines on each side, as far as the script has them. */
    private int withContext(List<String> before, List<String> now) {
        for (int around = 1; around <= MAX_CONTEXT; around++) {
            int from = Math.max(0, first - around);
            List<String> context = before.subList(from, Math.min(before.size(), first + count + around));
            if (!telling(context) || occurrences(before, context).size() > 1) continue;
            List<Integer> found = occurrences(now, context);
            if (found.size() == 1) return found.getFirst() + first - from;
            if (found.isEmpty()) return UNKNOWN;
        }
        return UNKNOWN;
    }

    private int betweenLandmarks(List<String> before, List<String> now, List<String> tracked, boolean telling) {
        Region region = region(before, now);
        if (region == null) return UNKNOWN;
        List<Integer> then = within(occurrences(before, tracked), region.above, region.below, count);
        List<Integer> found = within(occurrences(now, tracked), region.nowAbove, region.nowBelow, count);
        int index = then.indexOf(first);
        if (then.size() == found.size()) return found.get(index);
        // One empty line more or less next to each other makes no difference to what is inserted there.
        if (!telling && !found.isEmpty() && consecutive(then) && consecutive(found)) {
            return found.get(Math.min(index, found.size() - 1));
        }
        return UNKNOWN;
    }

    private int edited(List<String> before, List<String> now) {
        if (kind == Kind.LINES) return UNKNOWN;
        Region region = region(before, now);
        if (region == null) return UNKNOWN;
        Map<Integer, Integer> then = animations(before, region.above, region.below);
        Map<Integer, Integer> found = animations(now, region.nowAbove, region.nowBelow);
        if (then.size() != found.size()) return UNKNOWN;
        int index = new ArrayList<>(then.keySet()).indexOf(first);
        if (index < 0) return UNKNOWN;
        int line = new ArrayList<>(found.keySet()).get(index);
        return isOther(before, now, line, found.get(line)) ? UNKNOWN : line;
    }

    /** Returns the animations of the tracked kind between two lines: the first line and the number of lines of each. */
    private Map<Integer, Integer> animations(List<String> script, int above, int below) {
        String[] lines = script.toArray(String[]::new);
        Map<Integer, Integer> found = new java.util.LinkedHashMap<>();
        for (int i = above + 1; i < below; i++) {
            if (kind == Kind.REFERENCE) {
                if (PuppeteerScriptLink.referenceName(lines[i]) != null) found.put(i, 1);
                continue;
            }
            TimelineBlockSyntax.Block block = TimelineBlockSyntax.find(lines, i);
            if (block == null || !block.closed()) continue;
            found.put(i, block.end() - i + 1);
            i = block.end();
        }
        return found;
    }

    /** The nearest lines around the tracked ones that are unique in both scripts, or the ends of the scripts. */
    private record Region(int above, int below, int nowAbove, int nowBelow) {}

    /** Returns {@code null} if the lines around the tracked ones have changed places. */
    private Region region(List<String> before, List<String> now) {
        Map<String, Integer> then = uniqueLines(before);
        Map<String, Integer> found = uniqueLines(now);
        int above = first - 1;
        while (above >= 0 && !landmark(before.get(above), then, found)) above--;
        int below = first + count;
        while (below < before.size() && !landmark(before.get(below), then, found)) below++;
        int nowAbove = above < 0 ? -1 : found.get(before.get(above));
        int nowBelow = below == before.size() ? now.size() : found.get(before.get(below));
        return nowAbove < nowBelow ? new Region(above, below, nowAbove, nowBelow) : null;
    }

    private static boolean landmark(String line, Map<String, Integer> then, Map<String, Integer> now) {
        return telling(line) && then.getOrDefault(line, UNKNOWN) != UNKNOWN && now.getOrDefault(line, UNKNOWN) != UNKNOWN;
    }

    /** Maps each line to its number, or to {@link #UNKNOWN} if the script has it more than once. */
    private static Map<String, Integer> uniqueLines(List<String> script) {
        Map<String, Integer> lines = new HashMap<>();
        for (int i = 0; i < script.size(); i++) lines.merge(script.get(i), i, (one, other) -> UNKNOWN);
        return lines;
    }

    /** Returns whether a line has more than spaces, braces and other signs, so that it can identify a place. */
    private static boolean telling(String line) {
        return line.codePoints().anyMatch(Character::isLetterOrDigit);
    }

    private static boolean telling(List<String> lines) { return lines.stream().anyMatch(ScriptPositionTracker::telling); }

    private static List<Integer> occurrences(List<String> script, List<String> part) {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i + part.size() <= script.size(); i++) {
            if (script.get(i).equals(part.getFirst()) && script.subList(i, i + part.size()).equals(part)) found.add(i);
        }
        return found;
    }

    private static List<Integer> within(List<Integer> lines, int above, int below, int count) {
        return lines.stream().filter(line -> line > above && line + count <= below).toList();
    }

    private static boolean consecutive(List<Integer> lines) {
        return lines.getLast() - lines.getFirst() == lines.size() - 1;
    }

    private static List<String> lines(String script) {
        return Arrays.stream(script.split("\n", -1)).map(String::strip).toList();
    }
}
