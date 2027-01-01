package com.jvn.editor.ui.actioneditor;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Connects a Puppeteer window with the place in a story script where its animation belongs.
 *
 * <p>A link starts at a line for a new animation ({@link #insertAfter}) or at an animation in the script
 * ({@link #existing}). The script can change before the animation is applied, and between one apply and the next. The
 * first apply therefore writes a comment with an identifier above the animation, and from then on the link follows that
 * comment. Before, {@link ScriptPositionTracker} finds the place. If it is gone or not certain, all methods that take
 * the script throw an {@link IllegalStateException} with a message for the user, instead of changing another place.
 *
 * <p>The link never changes the script itself. To apply, call {@link #prepare}, make the returned {@link Change} in
 * the same text, then call {@link #applied}. {@link PuppeteerSourceSession} does this with the code editor.
 *
 * <p>An animation is either a {@code timeline { ... }} block or a command that plays a named timeline. It can switch
 * between the two on an apply. Lines are counted from 0.
 */
public final class PuppeteerScriptLink {
    private static final String PREFIX = "# @jvn-puppeteer-id ";
    private static final Pattern ID = Pattern.compile(Pattern.quote(PREFIX) + "[0-9a-fA-F-]{36}");
    private static final Pattern COMMAND = Pattern.compile(
        "(?i)^(@external|\\[call)\\s+jes_timeline\\s+([^\\s\\]]+)([^\\]]*)(\\]?)$");
    private static final Pattern COMMENT = Pattern.compile("\\s+(?:#|//).*");
    private static final Pattern WAIT = Pattern.compile("(?i)wait(?:=true)?|sync|block|await");
    private static final Pattern ASYNC = Pattern.compile("(?i)async|nowait|no_wait|fire|fire_and_forget|wait=false");
    private final String marker;
    /** The animation as it was last opened or applied, or {@code null} while there is none. */
    private String expected;
    /** The same without the comment behind it. Its header or command says how it is played. */
    private String playback;
    private boolean marked;
    private boolean reference;
    /** Knows the script as it was last opened or applied. */
    private ScriptPositionTracker tracker;

    /**
     * Links a new animation to the line after which it will be written. An empty line is filled instead. If the script
     * can't have an animation directly below the line, {@link ScriptInsertionPlace} chooses a later one.
     *
     * @throws IllegalStateException if the script has fewer lines
     */
    public static PuppeteerScriptLink insertAfter(String source, int line) {
        return new PuppeteerScriptLink(source, line, true, false);
    }

    /**
     * Links to an animation in the script.
     *
     * @param line first line of the animation, below the comment with its identifier if it has one
     * @param reference whether it is a command that plays a named timeline, and not a {@code timeline} block
     * @throws IllegalStateException if no complete animation of that kind starts in the line
     */
    public static PuppeteerScriptLink existing(String source, int line, boolean reference) {
        return new PuppeteerScriptLink(source, line, false, reference);
    }

    private PuppeteerScriptLink(String source, int line, boolean insert, boolean reference) {
        this.reference = reference;
        int offset = lineStart(source, line);
        String previous = line > 0 ? previousLine(source, line) : "";
        marked = !insert && ID.matcher(previous).matches();
        marker = marked ? previous : PREFIX + UUID.randomUUID();
        if (!insert) opened(read(source, offset, reference));
        track(source, line);
    }

    private void opened(Found found) {
        expected = found.text();
        playback = found.code;
    }

    private void track(String source, int line) {
        if (isNew()) {
            var place = ScriptInsertionPlace.after(source, line);
            tracker = new ScriptPositionTracker(source, place.first(), place.count(),
                place.timeline() ? ScriptPositionTracker.Kind.INLINE : ScriptPositionTracker.Kind.LINES);
            return;
        }
        tracker = new ScriptPositionTracker(source, line, lineNumber(expected, expected.length()) + 1,
            reference ? ScriptPositionTracker.Kind.REFERENCE : ScriptPositionTracker.Kind.INLINE);
    }

    /**
     * Takes note of text that was inserted in front of the script, such as declarations of images.
     *
     * @param source the script before the insertion
     * @param prefix the inserted text, which ends with a line ending
     */
    void prepended(String source, String prefix) { tracker.prepended(prefix); }

    /** Returns whether there is no animation in the script yet. */
    public boolean isNew() { return expected == null; }

    /** Returns whether the animation is a command that plays a named timeline. */
    public boolean isReference() { return reference; }

    /** Both VNS command spellings are used in projects. Keep the original spelling on update. */
    public static String referenceName(String line) {
        String trimmed = line.strip();
        if (!trimmed.startsWith("@") && !trimmed.startsWith("[")) return null;
        var match = COMMAND.matcher(COMMENT.matcher(trimmed).replaceFirst("").stripTrailing());
        if (!match.matches() || match.group(1).startsWith("[") != match.group(4).equals("]")) return null;
        return match.group(2);
    }

    private static String[] modifiers(String code, boolean reference) {
        if (!reference) return TimelineBlockSyntax.modifiers(code.split("\n", 2)[0]).split("\\s+");
        var match = COMMAND.matcher(code.strip());
        if (!match.matches()) throw ambiguous();
        return match.group(3).strip().split("\\s+");
    }

    /**
     * Returns whether the story waits until the animation ends. As in the game, a {@code timeline} block waits unless its
     * header says otherwise, and a command doesn't. A word such as {@code sync} wins over {@code async}, in any order.
     */
    boolean waitsForPlayback() {
        if (isNew()) return false;
        boolean wait = false;
        boolean async = false;
        for (String token : modifiers(playback, reference)) {
            if (WAIT.matcher(token).matches()) {
                wait = true;
            } else if (ASYNC.matcher(token).matches()) {
                async = true;
                if (token.equalsIgnoreCase("wait=false")) wait = false;
            }
        }
        return wait || !reference && !async;
    }

    /** An animation in the script, and the comment behind it on its last line with the spaces before it, or an empty text. */
    private record Found(String code, String note) {
        String text() { return code + note; }
    }

    /**
     * Returns the new code as it goes into the script. It keeps how the animation in the script is played, and its
     * comments in the header and behind its end.
     *
     * @param code new code, without spaces around it
     * @param newline line ending and indentation of each line after the first
     */
    private String write(String code, Found found, boolean reusable, String newline) {
        String lines = code.replace("\r\n", "\n");
        if (isNew()) return lines.replace("\n", newline);
        if (reusable) {
            // A comment needs a space before it here, or it would become a part of the name.
            String space = found.note.isEmpty() || Character.isWhitespace(found.note.charAt(0)) ? "" : " ";
            return command(lines, found.code) + space + found.note;
        }
        int opening = lines.indexOf('{');
        if (reference || opening < 0) return lines.replace("\n", newline) + found.note;
        String body = lines.substring(opening + 1);
        // The header can end with a comment.
        if (!body.startsWith("\n")) body = "\n" + body;
        return header(found.code) + body.replace("\n", newline) + found.note;
    }

    /** Returns everything through the line with the opening brace, including comments. */
    private static String header(String block) {
        String[] lines = block.split("\n", -1);
        int opening = TimelineBlockSyntax.find(lines, 0).opening();
        return String.join("\n", java.util.Arrays.copyOf(lines, opening + 1)).strip();
    }

    /** Adds the chained timelines of the animation in the script to a new command, and keeps the spelling of a command. */
    private String command(String code, String current) {
        StringBuilder command = new StringBuilder(code);
        for (String token : modifiers(current, reference)) {
            if (!token.isEmpty() && !WAIT.matcher(token).matches() && !ASYNC.matcher(token).matches()) {
                command.append(' ').append(token);
            }
        }
        if (reference && current.stripLeading().startsWith("[")) {
            return "[call" + command.substring("@external".length()) + "]";
        }
        return command.toString();
    }

    private static Found read(String source, int offset, boolean reference) {
        int end = lineEnd(source, offset);
        String line = source.substring(offset, end);
        if (reference) {
            if (referenceName(line) == null) throw ambiguous();
            var comment = COMMENT.matcher(line);
            return comment.find() ? new Found(line.substring(0, comment.start()), comment.group())
                : new Found(line.stripTrailing(), "");
        }
        if (!TimelineBlockSyntax.startsBlock(line)) throw ambiguous();
        String block;
        try {
            block = new TimelineSourceLink(source, lineNumber(source, offset)).originalBlock();
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
        int close = offset + block.length();
        String rest = source.substring(close, lineEnd(source, close));
        int note = rest.length() - rest.stripLeading().length();
        return new Found(block, !rest.isBlank() && TimelineBlockSyntax.startsComment(source, close + note) ? rest : "");
    }

    /**
     * Returns the line at which the scene should be reconstructed: the first line of the animation, or the line after
     * which it will be written.
     *
     * @throws IllegalStateException if the place is gone or not certain
     */
    public int line(String source) { return lineNumber(source, locate(source)); }

    private int locate(String source) {
        if (!marked) {
            int line = tracker.find(source);
            if (line == ScriptPositionTracker.UNKNOWN) throw ambiguous();
            // With another identifier, it is the animation of another link, and a second one would break that link.
            if (!isNew() && line > 0 && ID.matcher(previousLine(source, line)).matches()) throw ambiguous();
            // An edit can have brought lines together that an animation must not split.
            return lineStart(source, isNew() ? ScriptInsertionPlace.after(source, line).last() : line);
        }
        int start = source.indexOf(marker);
        if (start < 0 || source.indexOf(marker, start + 1) >= 0) throw ambiguous();
        int offset = source.indexOf('\n', start);
        if (offset < 0 || !source.substring(lineStart(source, lineNumber(source, start)), offset).strip().equals(marker)) {
            throw ambiguous();
        }
        return offset + 1;
    }

    private static IllegalStateException ambiguous() {
        return new IllegalStateException("The linked location was removed, changed or duplicated. Locate the intended line and reopen it in Puppeteer.");
    }

    /**
     * A replacement that applies an animation.
     *
     * @param start position of the first character to replace
     * @param end position after the last character to replace; equal to {@code start} for an insertion
     * @param text the new text, including the comment with the identifier if it has to be added
     * @param block the animation in the new text
     * @param current the animation that is replaced, or an empty text
     * @param conflict whether the script's animation was edited since it was last opened or applied
     * @param reference whether the new animation is a command that plays a named timeline
     * @param source the script that the positions belong to
     */
    public record Change(int start, int end, String text, String block, String current, boolean conflict,
                         boolean reference, String source) {}

    /**
     * Works out how to apply an animation. Everything outside of the returned range stays as it is.
     *
     * <p>The caller must let the user review a conflict, and make sure that the script is still the same afterwards.
     *
     * @param source the current script
     * @param code a complete {@code timeline} block, or an {@code @external jes_timeline} command
     * @param reusable whether {@code code} is such a command
     * @throws IllegalStateException if the place is gone or not certain
     */
    public Change prepare(String source, String code, boolean reusable) {
        int offset = locate(source);
        Found found = isNew() ? new Found("", "") : read(source, offset, reference);
        String current = found.text();
        boolean edited = !isNew() && !withoutReturns(expected).equals(withoutReturns(current));
        // The animation was deleted and the next one has moved up.
        if (edited && tracker.isOther(source, lineNumber(source, offset), lineNumber(current, current.length()) + 1)) {
            throw ambiguous();
        }
        int end = isNew() ? lineEnd(source, offset) : offset + current.length();
        String line = source.substring(offset, lineEnd(source, offset));
        String indent = line.substring(0, line.length() - line.stripLeading().length());
        String nl = newline(source, offset);
        String block = indent + write(code.strip(), found, reusable, nl + indent);
        String replacement = marked ? block : indent + marker + nl + block;
        if (isNew() && ID.matcher(line.strip()).matches()) {
            // A marker belongs to the following command. Insert above the pair.
            end = offset;
            replacement += nl;
        } else if (isNew() && !line.isBlank()) {
            offset = end;
            replacement = nl + replacement;
        }
        return new Change(offset, end, replacement, block, current, edited, reusable, source);
    }

    /** Follows the new animation from now on. Call it once a change from {@link #prepare} is in the script. */
    public void applied(Change change) {
        marked = true;
        reference = change.reference();
        String source = change.source().substring(0, change.start()) + change.text() + change.source().substring(change.end());
        int offset = change.start() + change.text().lastIndexOf(change.block());
        opened(read(source, offset, reference));
        track(source, lineNumber(source, offset));
    }

    /** Returns the line ending at a position, or the one above it on the last line. */
    private static String newline(String source, int offset) {
        int at = source.indexOf('\n', offset);
        if (at < 0) at = source.lastIndexOf('\n');
        return at > 0 && source.charAt(at - 1) == '\r' ? "\r\n" : "\n";
    }

    private static String withoutReturns(String text) { return text.replace("\r\n", "\n"); }

    private static int lineNumber(String source, int offset) {
        return (int) source.substring(0, offset).chars().filter(c -> c == '\n').count();
    }

    private static String previousLine(String source, int line) {
        return source.substring(lineStart(source, line - 1), lineStart(source, line)).strip();
    }

    private static int lineStart(String source, int line) {
        if (line < 0) throw ambiguous();
        int at = 0;
        for (int i = 0; i < line; i++) {
            at = source.indexOf('\n', at) + 1;
            if (at == 0) throw ambiguous();
        }
        return at;
    }

    private static int lineEnd(String source, int start) {
        int end = source.indexOf('\n', start);
        if (end < 0) return source.length();
        return end > start && source.charAt(end - 1) == '\r' ? end - 1 : end;
    }
}
