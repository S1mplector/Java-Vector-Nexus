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
        return new PuppeteerScriptLink(source, ScriptInsertionPlace.after(source, line), true, false);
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
        String previous = line > 0 ? source.substring(lineStart(source, line - 1), offset).strip() : "";
        marked = !insert && ID.matcher(previous).matches();
        marker = marked ? previous : PREFIX + UUID.randomUUID();
        if (!insert) expected = read(source, offset);
        track(source, line);
    }

    private void track(String source, int line) {
        tracker = isNew() ? new ScriptPositionTracker(source, line, 1, ScriptPositionTracker.Kind.LINE)
            : new ScriptPositionTracker(source, line, lineNumber(expected, expected.length()) + 1,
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

    private static String[] modifiers(String text, boolean reference) {
        String header = COMMENT.matcher(text.lines().findFirst().orElse("")).replaceFirst("").strip();
        if (reference) {
            var match = COMMAND.matcher(header);
            if (!match.matches()) throw ambiguous();
            return match.group(3).strip().split("\\s+");
        }
        return header.substring("timeline".length()).split("\\{", 2)[0].strip().split("\\s+");
    }

    boolean waitsForPlayback() {
        if (isNew()) return false;
        boolean wait = !reference;
        for (String token : modifiers(expected, reference)) {
            if (WAIT.matcher(token).matches()) wait = true;
            else if (token.equalsIgnoreCase("wait=false") || (!reference && ASYNC.matcher(token).matches())) wait = false;
        }
        return wait;
    }

    private String preservePlayback(String code, String current, boolean reusable) {
        if (isNew()) return code;
        if (!reusable) {
            if (reference) return code;
            // Keep the authored header, including wait=false, chained timelines and inline notes.
            String header = current.stripLeading().lines().findFirst().orElse("");
            int opening = code.indexOf('{');
            if (opening >= 0 && COMMENT.matcher(header).replaceFirst("").stripTrailing().endsWith("{")) {
                return header + code.substring(opening + 1);
            }
            return code;
        }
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

    private String read(String source, int offset) {
        if (offset < 0 || offset >= source.length()) throw ambiguous();
        String line = source.substring(offset, lineEnd(source, offset)).stripLeading();
        if (reference) {
            if (referenceName(line) == null) throw ambiguous();
            return source.substring(offset, lineEnd(source, offset));
        }
        if (!line.matches("timeline(?:\\s.*|\\{.*)?")) throw ambiguous();
        String block;
        try {
            block = new TimelineSourceLink(source, lineNumber(source, offset)).originalBlock();
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
        int end = offset + block.length();
        String suffix = source.substring(end, lineEnd(source, end));
        return COMMENT.matcher(suffix).matches() ? block + suffix : block;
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
            // An edit can have brought lines together that an animation must not split.
            return lineStart(source, isNew() ? ScriptInsertionPlace.after(source, line) : line);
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
        String current = isNew() ? "" : read(source, offset);
        boolean edited = !isNew() && !withoutReturns(expected).equals(withoutReturns(current));
        // The animation was deleted and the next one has moved up.
        if (edited && tracker.isOther(source, lineNumber(source, offset), lineNumber(current, current.length()) + 1)) {
            throw ambiguous();
        }
        int end = isNew() ? lineEnd(source, offset) : offset + current.length();
        String line = source.substring(offset, lineEnd(source, offset));
        String indent = line.substring(0, line.length() - line.stripLeading().length());
        String nl = source.contains("\r\n") ? "\r\n" : "\n";
        String block = indent + preservePlayback(code.strip(), current, reusable).replace("\r\n", "\n").replace("\n", nl + indent);
        if (!isNew()) {
            String lastLine = current.substring(current.lastIndexOf('\n') + 1);
            var comment = COMMENT.matcher(lastLine);
            if (comment.find() && (reference || lastLine.substring(0, comment.start()).stripTrailing().endsWith("}"))) {
                block += comment.group();
            }
        }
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
        expected = change.block();
        marked = true;
        reference = change.reference();
        String source = change.source().substring(0, change.start()) + change.text() + change.source().substring(change.end());
        track(source, lineNumber(source, change.start() + change.text().lastIndexOf(expected)));
    }

    private static String withoutReturns(String text) { return text.replace("\r\n", "\n"); }

    private static int lineNumber(String source, int offset) {
        return (int) source.substring(0, offset).chars().filter(c -> c == '\n').count();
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
