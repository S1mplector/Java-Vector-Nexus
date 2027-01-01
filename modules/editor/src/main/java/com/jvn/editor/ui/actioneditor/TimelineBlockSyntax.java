package com.jvn.editor.ui.actioneditor;

import java.util.regex.Pattern;

/**
 * Finds where a {@code timeline { ... }} block of a story script starts and ends.
 *
 * <p>The script link, which replaces a block, and the scene snapshot, which reads it, both use this class. If they
 * disagreed about the last line, applying an animation would cut a block in half or take the lines below it along.
 * The rules are those of {@code VnScriptParser}, which is the authority on what the game plays:
 * <ul>
 *   <li>The header is {@code timeline}, optionally followed by playback modifiers, and an opening brace at the end of the
 *       line. Only a bare {@code timeline} may have its brace on a line of its own below.
 *   <li>Braces in quotes and comments don't count. A quote ends with its line at the latest, so that the apostrophe in
 *       {@code text: don't} can't hide the closing brace below it.
 * </ul>
 * There is one intended difference. A {@code //} comment inside a block hides braces here, as it does for the timeline
 * itself, while the parser still counts them.
 *
 * <p>Lines are passed without their line feed. A carriage return at the end is harmless. The class has no state.
 */
public final class TimelineBlockSyntax {
    private static final String KEYWORD = "timeline";
    private static final Pattern HEX = Pattern.compile(
        "#(?:\\p{XDigit}{3,4}|\\p{XDigit}{6}|\\p{XDigit}{8})(?=[\\s},;]|$)");

    private TimelineBlockSyntax() {}

    /**
     * The lines of a block, counted from 0.
     *
     * @param header line with the word {@code timeline}
     * @param opening line with the opening brace; the same as {@code header} unless the brace is below it
     * @param end line with the closing brace, or the number of lines in the script if the block isn't closed
     * @param closing position of the closing brace in the line {@code end}, or -1 if the block isn't closed
     */
    public record Block(int header, int opening, int end, int closing) {
        public boolean closed() { return closing >= 0; }
    }

    /**
     * Returns the block whose header is in a line.
     *
     * @return the block, which may lack its closing brace, or {@code null} if no block starts in the line
     */
    public static Block find(String[] lines, int header) {
        if (!startsBlock(lines[header])) return null;
        int opening = header;
        int depth = 1;
        if (code(lines[header]).equals(KEYWORD)) {
            do {
                if (++opening >= lines.length) return null;
            } while (code(lines[opening]).isEmpty());
            if (!code(lines[opening]).equals("{")) return null;
        } else {
            depth = scan(lines[header], 0).depth;
            if (depth == 0) return null;
        }
        for (int i = opening + 1; i < lines.length; i++) {
            Scan scan = scan(lines[i], depth);
            if (scan.closing >= 0) return new Block(header, opening, i, scan.closing);
            depth = scan.depth;
        }
        return new Block(header, opening, lines.length, -1);
    }

    /**
     * Returns whether a line can be the header of a block. For a bare {@code timeline}, only {@link #find} can tell whether
     * the brace follows.
     */
    public static boolean startsBlock(String line) {
        int start = 0;
        while (start < line.length() && line.charAt(start) <= ' ') start++;
        // Nearly all lines of a script end here, without a copy.
        if (!line.startsWith(KEYWORD, start)) return false;
        String code = code(line);
        if (code.length() == KEYWORD.length()) return true;
        char next = code.charAt(KEYWORD.length());
        return (next == '{' || Character.isWhitespace(next)) && code.endsWith("{");
    }

    /**
     * Returns the modifiers in a header, such as {@code wait=false then exit}, or an empty text.
     *
     * @param header a line for which {@link #startsBlock} is true
     */
    static String modifiers(String header) {
        String code = code(header);
        int brace = code.indexOf('{');
        return code.substring(KEYWORD.length(), brace < 0 ? code.length() : brace).strip();
    }

    /** Returns a line without its {@code #} comment and the spaces around it. Outside of a block, // isn't a comment. */
    static String code(String line) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '#' && startsComment(line, i)) {
                return line.substring(0, i).strip();
            }
        }
        return line.strip();
    }

    /**
     * Returns whether a comment starts at a position outside of quotes. A {@code #} needs a space or a brace before it, and
     * must not start a color such as {@code #ffee88}. A {@code //} must not belong to a web address.
     */
    public static boolean startsComment(String text, int index) {
        char before = index == 0 ? '\n' : text.charAt(index - 1);
        if (text.startsWith("//", index)) return before != ':';
        return text.charAt(index) == '#'
            && (Character.isWhitespace(before) || before == '{' || before == '}')
            && !HEX.matcher(text).region(index, text.length()).lookingAt();
    }

    /** Number of open braces after a line, and the position of the brace that closed the block, or -1. */
    private record Scan(int depth, int closing) {}

    private static Scan scan(String line, int depth) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (startsComment(line, i)) {
                break;
            } else if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return new Scan(0, i);
            }
        }
        return new Scan(depth, -1);
    }
}
