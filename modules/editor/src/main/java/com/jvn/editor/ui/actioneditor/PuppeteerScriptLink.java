package com.jvn.editor.ui.actioneditor;

import java.util.UUID;
import java.util.regex.Pattern;

/** A VNS insertion point becomes a marked block or playback command on the first apply. */
public final class PuppeteerScriptLink {
    private static final String PREFIX = "# @jvn-puppeteer-id ";
    private static final Pattern ID = Pattern.compile(Pattern.quote(PREFIX) + "[0-9a-fA-F-]{36}");
    private static final Pattern COMMAND = Pattern.compile(
        "(?i)^(@external|\\[call)\\s+jes_timeline\\s+([^\\s\\]]+)([^\\]]*)(\\]?)$");
    private static final Pattern COMMENT = Pattern.compile("\\s+(?:#|//).*");
    private static final Pattern WAIT = Pattern.compile("(?i)wait(?:=true)?|sync|block|await");
    private static final Pattern ASYNC = Pattern.compile("(?i)async|nowait|no_wait|fire|fire_and_forget|wait=false");
    private final String marker;
    private String expected;
    private String context;
    private int contextOffset;
    private boolean marked;
    private boolean reference;
    private String original;
    private int originalStart;
    private String beforeBlock;
    private String afterBlock;

    public static PuppeteerScriptLink insertAfter(String source, int line) {
        return new PuppeteerScriptLink(source, line, true, false);
    }

    public static PuppeteerScriptLink existing(String source, int line, boolean reference) {
        return new PuppeteerScriptLink(source, line, false, reference);
    }

    private PuppeteerScriptLink(String source, int line, boolean insert, boolean reference) {
        this.reference = reference;
        int offset = lineStart(source, line);
        String previous = line > 0 ? source.substring(lineStart(source, line - 1), offset).strip() : "";
        marked = !insert && ID.matcher(previous).matches();
        marker = marked ? previous : PREFIX + UUID.randomUUID();
        if (insert) {
            original = source;
            originalStart = offset;
            int first = lineStart(source, Math.max(0, line - 2));
            int end = lineEnd(source, offset);
            for (int i = 0; i < 2 && end < source.length(); i++) end = lineEnd(source, source.indexOf('\n', end) + 1);
            context = source.substring(first, end);
            contextOffset = offset - first;
        } else {
            expected = read(source, offset);
            beforeBlock = source.substring(lineStart(source, Math.max(0, line - 2)), offset);
            int next = offset + expected.length();
            int end = lineEnd(source, next);
            if (end < source.length()) end = lineEnd(source, source.indexOf('\n', end) + 1);
            afterBlock = source.substring(next, end);
        }
    }

    void prepended(String source, String prefix) {
        if (!isNew()) return;
        int offset = locate(source);
        original = prefix + source;
        originalStart = prefix.length() + offset;
    }

    public boolean isNew() { return expected == null; }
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

    /** The line at which the scene should be reconstructed. */
    public int line(String source) { return lineNumber(source, locate(source)); }

    private int locate(String source) {
        if (isNew()) {
            if (source.equals(original)) return originalStart;
            if (context.isBlank()) throw ambiguous();
            return unique(source, context) + contextOffset;
        }
        if (!marked) {
            if (source.contains(expected)) {
                int found = unique(source, expected);
                return source.lastIndexOf('\n', found - 1) + 1;
            }
            // Legacy blocks have no marker. Only compare if both surrounding anchors still agree.
            int start = beforeBlock.isEmpty() ? 0 : unique(source, beforeBlock) + beforeBlock.length();
            int end = start + read(source, start).length();
            if (afterBlock.isEmpty() ? end != source.length() : !source.startsWith(afterBlock, end)) throw ambiguous();
            return start;
        }
        int start = unique(source, marker);
        int offset = source.indexOf('\n', start);
        if (offset < 0 || !source.substring(start, offset).strip().equals(marker)) throw ambiguous();
        return offset + 1;
    }

    private static int unique(String source, String text) {
        int at = source.indexOf(text);
        if (at < 0 || source.indexOf(text, at + 1) >= 0
            || !source.substring(source.lastIndexOf('\n', at - 1) + 1, at).isBlank()) throw ambiguous();
        return at;
    }

    private static IllegalStateException ambiguous() {
        return new IllegalStateException("The linked location was removed, changed or duplicated. Locate the intended line and reopen it in Puppeteer.");
    }

    public record Change(int start, int end, String text, String block, String current, boolean conflict, boolean reference) {}

    /** Caller must review conflicts and recheck the document after any modal interaction. */
    public Change prepare(String source, String code, boolean reusable) {
        int offset = locate(source);
        String current = isNew() ? "" : read(source, offset);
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
        return new Change(offset, end, replacement, block, current, !isNew() && !expected.equals(current), reusable);
    }

    public void applied(Change change) {
        expected = change.block();
        marked = true;
        reference = change.reference();
        original = null;
        context = null;
    }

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
