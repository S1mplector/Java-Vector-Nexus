package com.jvn.editor.ui.actioneditor;

import java.util.regex.Pattern;

/**
 * Chooses the line of a story script after which a new animation can be written.
 *
 * <p>Normally that is the line from which Puppeteer was opened. Some lines belong together, though, and an animation
 * between them would break the script or change the story without an error. The animation then goes below them:
 * <ul>
 *   <li>a {@code timeline} block
 *   <li>a {@code [java]}, {@code [java class ...]} or {@code [init java]} block
 *   <li>a {@code @charpreset} or {@code @chargroup} that continues on the next line with a backslash
 *   <li>the entries below a {@code @displaypreset}
 *   <li>choices below each other outside of a {@code [menu]} block, which the game would show as two questions. Within
 *       {@code [menu]}, the lines below a choice are what it does, so there the animation stays at its choice.
 * </ul>
 * Nothing that is played may come before {@code @scenario}, so a place above it is moved below it, too.
 *
 * <p>The rules follow {@code VnScriptParser}. Lines are counted from 0. The class has no state.
 */
final class ScriptInsertionPlace {
    private static final Pattern SCENARIO = Pattern.compile("(?i)^@scenario\\s+.+");
    private static final Pattern CONTINUED = Pattern.compile("(?i)^@char(?:preset|group)\\b.*\\\\$");
    private static final Pattern DISPLAY_PRESET = Pattern.compile("(?i)^@displaypreset\\s+\\S+$");
    private static final Pattern DISPLAY_PRESET_ENTRY = Pattern.compile("^[A-Za-z_][A-Za-z0-9_.:-]*\\s*[=:]\\s*.+$");

    private ScriptInsertionPlace() {}

    /**
     * Lines after which an animation goes: one line, or all the lines that belong together.
     *
     * @param timeline whether the lines are a {@code timeline} block
     */
    record Place(int first, int last, boolean timeline) {
        int count() { return last - first + 1; }
    }

    /**
     * Returns the lines after which the animation goes. They include the given line or are below it.
     *
     * @param source the script
     * @param line line from which Puppeteer was opened. One that the script doesn't have is returned as it is.
     */
    static Place after(String source, int line) {
        String[] lines = source.split("\n", -1);
        Place place = null;
        int menus = 0;
        for (int i = 0; i < lines.length; i++) {
            String text = lines[i].strip();
            if (text.equals("[menu]")) menus++;
            if (text.equals("[/menu]")) menus--;
            int end = lastLine(lines, i, text, menus > 0);
            if (place == null && end >= line) {
                place = end == i ? new Place(line, line, false) : new Place(i, end, text.startsWith("timeline"));
            }
            if (place != null && SCENARIO.matcher(text).matches()) return new Place(i, i, false);
            i = end;
        }
        return place == null ? new Place(line, line, false) : place;
    }

    /** Returns the last of the lines that belong together with a line, or the line itself. */
    private static int lastLine(String[] lines, int first, String text, boolean inMenu) {
        if (text.startsWith("timeline")) {
            TimelineBlockSyntax.Block block = TimelineBlockSyntax.find(lines, first);
            return block != null && block.closed() ? block.end() : first;
        }
        if (text.equals("[java]") || text.startsWith("[java class ") && text.endsWith("]")) {
            return lineWith("[/java]", lines, first);
        }
        if (text.equals("[init java]")) return lineWith("[/init]", lines, first);
        if (CONTINUED.matcher(text).matches()) {
            int last = first;
            while (last + 1 < lines.length && lines[last].stripTrailing().endsWith("\\")) last++;
            return last;
        }
        if (DISPLAY_PRESET.matcher(text).matches()) {
            return lastOf(lines, first, entry -> DISPLAY_PRESET_ENTRY.matcher(entry).matches());
        }
        if (text.startsWith(">") && !inMenu) return lastOf(lines, first, choice -> choice.startsWith(">"));
        return first;
    }

    private static int lineWith(String end, String[] lines, int first) {
        for (int i = first + 1; i < lines.length; i++) {
            if (lines[i].strip().equals(end)) return i;
        }
        return first;
    }

    /** Returns the last line of a kind. Empty lines and comments can be between them, but nothing else. */
    private static int lastOf(String[] lines, int first, java.util.function.Predicate<String> kind) {
        int last = first;
        for (int i = first + 1; i < lines.length; i++) {
            String text = lines[i].strip();
            if (kind.test(text)) last = i;
            else if (!text.isEmpty() && !text.startsWith("#")) break;
        }
        return last;
    }
}
