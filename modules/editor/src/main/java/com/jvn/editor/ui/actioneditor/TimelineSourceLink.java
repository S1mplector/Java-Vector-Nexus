package com.jvn.editor.ui.actioneditor;

/**
 * Remembers the text of a timeline block in a story script, so that Puppeteer can write the edited timeline
 * back to the same place. The script can change in the meantime: the block is found by its text and not by its
 * line. If it was edited, deleted or copied, the link refuses to work instead of replacing the wrong text.
 *
 * <p>To update a script, call {@link #prepare}, make the replacement and then call {@link #applied}, or the
 * next update won't find the block.
 */
public final class TimelineSourceLink {
    /** Exact text of the block in the script, from the start of its first line through the closing brace. */
    private String expected;

    /**
     * Links to the block that starts in a line. {@link TimelineBlockSyntax} says where it ends.
     *
     * @param source text of the script
     * @param startLine line in which the block starts, counted from 0
     * @throws IllegalArgumentException if the script has fewer lines, or no complete block starts in the line
     */
    public TimelineSourceLink(String source, int startLine) {
        String[] lines = source.split("\n", -1);
        if (startLine < 0 || startLine >= lines.length) throw new IllegalArgumentException("Timeline line no longer exists.");
        TimelineBlockSyntax.Block block = TimelineBlockSyntax.find(lines, startLine);
        if (block == null || !block.closed()) throw new IllegalArgumentException("Timeline block is incomplete.");
        int start = 0;
        for (int line = 0; line < startLine; line++) start += lines[line].length() + 1;
        int end = start;
        for (int line = startLine; line < block.end(); line++) end += lines[line].length() + 1;
        expected = source.substring(start, end + block.closing() + 1);
    }

    String originalBlock() { return expected; }

    /**
     * A replacement in the text of a script.
     *
     * @param start position of the first character to replace
     * @param end position after the last character to replace
     * @param text the new text
     */
    public record Edit(int start, int end, String text) {}

    /**
     * Returns the position of the block in the current text of the script.
     *
     * @throws IllegalStateException if the block isn't there exactly once; its message is meant for the user
     */
    public int locate(String source) {
        int start = source.indexOf(expected);
        if (start < 0 || source.indexOf(expected, start + 1) >= 0)
            throw new IllegalStateException("The original timeline was changed, removed, or duplicated. Reopen it from the script before updating.");
        return start;
    }

    /**
     * Returns the replacement that puts new code in the place of the block. Each line gets the indentation of
     * the old block's first line, and the line endings stay those of the old block. Neither the script nor this
     * link is changed.
     *
     * @param source current text of the script
     * @param replacement the new block; blank lines around it are removed
     * @throws IllegalStateException if the block isn't there exactly once
     */
    public Edit prepare(String source, String replacement) {
        int start = locate(source);
        String newline = expected.contains("\r\n") ? "\r\n" : "\n";
        String indent = expected.substring(0, expected.length() - expected.stripLeading().length());
        String text = indent + replacement.strip().replace("\r\n", "\n").replace("\n", newline + indent);
        return new Edit(start, start + expected.length(), text);
    }

    /** Makes the link point to the new block. Call it once an edit from {@link #prepare} is in the script. */
    public void applied(Edit edit) { expected = edit.text(); }
}
