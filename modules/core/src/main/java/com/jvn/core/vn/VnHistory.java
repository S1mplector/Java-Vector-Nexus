package com.jvn.core.vn;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;

/**
 * The lines that the player has read, for the history screen and for the pages of the NVL mode. Only the newest
 * ones are kept. The entries hold the text as it was shown, with variables filled in.
 *
 * <p>Not safe for use by several threads.
 */
public class VnHistory {
  private final ArrayDeque<HistoryEntry> entries = new ArrayDeque<>();
  private final int maxEntries;

  /** Creates an empty history for 200 lines. */
  public VnHistory() {
    this(200); // Default to 200 entries
  }

  /**
   * Creates an empty history.
   *
   * @param maxEntries how many lines are kept at most, 0 or more
   */
  public VnHistory(int maxEntries) {
    this.maxEntries = maxEntries;
  }

  /** Adds a line whose name has the default color. See {@link #addEntry(String, String, String)}. */
  public void addEntry(String speaker, String text) {
    addEntry(speaker, text, null);
  }

  /**
   * Adds a line with the current time. The oldest line is removed if there are too many.
   *
   * @param speaker name shown, or blank for narration
   * @param text the line as shown to the player
   * @param speakerColor color of the name, or {@code null} for the default
   */
  public void addEntry(String speaker, String text, String speakerColor) {
    entries.addLast(new HistoryEntry(speaker, text, speakerColor, System.currentTimeMillis()));
    
    // Trim old entries if we exceed max (O(1) with ArrayDeque)
    while (entries.size() > maxEntries) {
      entries.removeFirst();
    }
  }

  /** Returns the lines, oldest first, as an unmodifiable copy. */
  public List<HistoryEntry> getEntries() {
    return List.copyOf(entries);
  }

  /** Removes all entries. */
  public void clear() {
    entries.clear();
  }

  /** Returns how many lines are kept now. */
  public int size() {
    return entries.size();
  }

  /** One line of the history. Instances don't change. */
  public static class HistoryEntry {
    private final String speaker;
    private final String text;
    private final String speakerColor;
    private final long timestamp;

    /**
     * Creates a line whose name has the default color.
     *
     * @param timestamp time in milliseconds since 1970
     */
    public HistoryEntry(String speaker, String text, long timestamp) {
      this(speaker, text, null, timestamp);
    }

    /**
     * Creates a line.
     *
     * @param speaker name shown, or blank for narration
     * @param text the line as shown to the player
     * @param speakerColor color of the name, or {@code null} for the default
     * @param timestamp time in milliseconds since 1970
     */
    public HistoryEntry(String speaker, String text, String speakerColor, long timestamp) {
      this.speaker = speaker;
      this.text = text;
      this.speakerColor = speakerColor;
      this.timestamp = timestamp;
    }

    public String getSpeaker() { return speaker; }
    public String getText() { return text; }
    /** Returns the color of the name, or {@code null} for the default. */
    public String getSpeakerColor() { return speakerColor; }
    /** Returns when the line was shown, in milliseconds since 1970. */
    public long getTimestamp() { return timestamp; }
  }
}
