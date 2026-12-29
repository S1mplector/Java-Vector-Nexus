package com.jvn.hub;

/**
 * Picks JavaFX's render graph out of the output of a program that the Hub started, and keeps the last one. A
 * graph shows which parts of a window were drawn in a frame, as an indented text.
 *
 * <p>JavaFX prints it only when asked to, as a block that starts with {@code PULSE:} and ends with a blank
 * line. {@link JvnHub} passes each line to {@link #accept} and hides those that belong to a graph from the log.
 *
 * <p>All methods can be called from any thread.
 */
final class RenderGraphCapture {
  /** Longest graph that is kept, in characters. The rest is cut off. */
  static final int MAX_GRAPH_CHARS = 120_000;
  private static final String TRUNCATED_SUFFIX = "\n… render graph truncated by Engine Hub …\n";

  /**
   * The state at one moment.
   *
   * @param revision number that rises with every change, so a window can tell whether it has to show something
   *     new
   * @param session name of the program that was started last
   * @param graphSession name of the program that printed {@code graph}
   * @param graph the last graph, or the part of a new one that has arrived so far; empty if there is none
   * @param capturedGraphs number of graphs since the start or the last {@link #clear}
   * @param captureEnabled whether the last program was asked to print graphs
   * @param processRunning whether that program still runs
   */
  record Snapshot(
      long revision,
      String session,
      String graphSession,
      String graph,
      int capturedGraphs,
      boolean captureEnabled,
      boolean processRunning) {
  }

  private final StringBuilder current = new StringBuilder();
  private String latest = "";
  private String session = "No managed render session yet";
  private String latestSession = "No captured render session yet";
  private long revision;
  private int capturedGraphs;
  private boolean captureEnabled;
  private boolean processRunning;
  private boolean collecting;
  private boolean truncated;

  /**
   * Prepares for the output of a new program. The last graph stays available until another one arrives.
   *
   * @param label name of the program; blank or {@code null} gives a general one
   * @param enabled whether the program prints graphs; if not, {@link #accept} ignores all lines
   */
  synchronized void beginSession(String label, boolean enabled) {
    finishCurrent();
    session = label == null || label.isBlank() ? "Managed JavaFX process" : label.trim();
    captureEnabled = enabled;
    processRunning = true;
    collecting = false;
    current.setLength(0);
    truncated = false;
    revision++;
  }

  /**
   * Handles a line of the program's output.
   *
   * @return whether the line belongs to the graph output, so that the caller doesn't show it in the log. This
   *     is also true for the short lines about fast frames, which contain no graph.
   */
  synchronized boolean accept(String line) {
    if (!captureEnabled || !processRunning || line == null) return false;
    String trimmed = line.trim();
    if (trimmed.startsWith("PULSE:")) {
      finishCurrent();
      collecting = true;
      appendLine(trimmed);
      return true;
    }
    if (!collecting) {
      // Fast pulses are printed as compact bracket runs. They do not contain a graph and would
      // otherwise cause needless Hub activity-label repaints while diagnostics are enabled.
      return trimmed.startsWith("[") && trimmed.contains("ms:") && trimmed.endsWith("]");
    }
    if (trimmed.isEmpty()) {
      finishCurrent();
      return true;
    }
    appendLine(line.stripTrailing());
    return true;
  }

  /** Ends the session when the program ends. A graph that was still arriving counts as complete. */
  synchronized void endSession() {
    finishCurrent();
    processRunning = false;
    revision++;
  }

  /** Forgets all graphs. If one is just arriving, the rest of it is not collected. */
  synchronized void clear() {
    current.setLength(0);
    latest = "";
    capturedGraphs = 0;
    collecting = false;
    truncated = false;
    revision++;
  }

  /** Returns the current state. */
  synchronized Snapshot snapshot() {
    String graph = collecting && current.length() > 0 ? current.toString() : latest;
    return new Snapshot(
        revision,
        session,
        latestSession,
        graph,
        capturedGraphs + (collecting && current.length() > 0 ? 1 : 0),
        captureEnabled,
        processRunning);
  }

  /**
   * Adds a line to the graph that is arriving. When it gets too long, it is cut off with a note, and further
   * lines are ignored.
   */
  private void appendLine(String line) {
    if (truncated) return;
    int required = line.length() + 1;
    if (current.length() + required > MAX_GRAPH_CHARS) {
      int available = Math.max(0, MAX_GRAPH_CHARS - current.length() - TRUNCATED_SUFFIX.length());
      if (available > 0) current.append(line, 0, Math.min(available, line.length()));
      current.append(TRUNCATED_SUFFIX);
      truncated = true;
    } else {
      current.append(line).append('\n');
    }
    revision++;
  }

  /** Makes the graph that is arriving the last one, if there is one, and gets ready for the next. */
  private void finishCurrent() {
    if (collecting && current.length() > 0) {
      latest = current.toString().stripTrailing();
      latestSession = session;
      capturedGraphs++;
    }
    current.setLength(0);
    collecting = false;
    truncated = false;
  }
}
