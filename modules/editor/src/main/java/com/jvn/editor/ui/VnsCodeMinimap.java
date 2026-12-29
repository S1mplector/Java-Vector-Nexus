package com.jvn.editor.ui;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.fxmisc.richtext.CodeArea;

import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;

import javafx.collections.ListChangeListener;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

/**
 * Small picture of a whole story script beside the editor. It shows the kinds of lines, timelines, bookmarks,
 * messages and the visible part. A click or drag moves the editor, and a tooltip describes the line under the
 * mouse.
 *
 * <p>{@link VnsCodeEditor} calls {@link #setSnapshot} when something has changed and then {@link #redraw()}.
 * All lines are counted from 0. Use it on the JavaFX thread.
 */
public final class VnsCodeMinimap extends StackPane {
  /** How serious a message is, which decides its color. */
  public enum DiagnosticSeverity { ERROR, WARNING, INFO }

  /**
   * A line with a message.
   *
   * @param line the line
   * @param severity how serious it is
   * @param message the text, which the picture doesn't show
   */
  public record DiagnosticMarker(int line, DiagnosticSeverity severity, String message) {}
  /**
   * A timeline in the script.
   *
   * @param startLine first line
   * @param endLine last line
   * @param folded whether it is folded in the editor
   */
  public record TimelineBlock(int startLine, int endLine, boolean folded) {}

  /**
   * What the tooltip says about a timeline.
   *
   * @param durationLabel length as text
   * @param trackCount number of entities that it moves
   * @param actionCount number of lines with an action
   */
  private record TimelineSummary(String durationLabel, int trackCount, int actionCount) {}

  /** Kinds of lines, which decide color and indent. */
  private enum LineKind {
    EMPTY,
    COMMENT,
    LABEL,
    DIRECTIVE,
    COMMAND,
    SPEAKER,
    CHOICE,
    TIMELINE,
    TEXT
  }

  /**
   * A line of the script.
   *
   * @param kind kind of the line
   * @param label name of the label, or an empty text
   * @param speaker name of the speaker, or an empty text
   * @param length number of characters without spaces around them
   */
  private record LineSummary(LineKind kind, String label, String speaker, int length) {}

  private static final Pattern LABEL_PATTERN =
      Pattern.compile("^\\s*@label\\s+(\\S+)", Pattern.CASE_INSENSITIVE);
  private static final Pattern SPEAKER_PATTERN =
      Pattern.compile("^\\s*([^\\s#:][^:]{0,30}):");
  private static final Pattern TIMELINE_PATTERN =
      Pattern.compile("^\\s*timeline\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern TIMELINE_ACTION_PATTERN = Pattern.compile(
      "^\\s*(move|depth|pivot|rotate|scale|mirror|fade|visible|brightness|exposure|expression|show|hide|replace|scene|cameraMove|cameraZoom|property|event|playAudio)\\b",
      Pattern.CASE_INSENSITIVE);

  private static final double MAP_WIDTH = 108;
  private static final double MAP_INSET = 5;
  /** Width of the strip at the right with bookmarks and messages. */
  private static final double MARKER_RAIL = 15;
  /** How many lines before the mouse are searched for the speaker of a text. */
  private static final int SPEAKER_LOOKBACK_LINES = 15;

  private final CodeArea codeArea;
  private final Canvas canvas = new Canvas();
  private final Region viewport = new Region();
  private final ListChangeListener<String> themeChange = change -> invalidateArtwork();
  private final Tooltip tooltip = new Tooltip("JVN script map");
  private String cachedText = "";
  private LineSummary[] cachedLines = new LineSummary[0];
  private List<DiagnosticMarker> diagnostics = List.of();
  private Set<Integer> bookmarks = Set.of();
  private List<TimelineBlock> timelines = List.of();
  private Map<TimelineBlock, TimelineSummary> timelineSummaries = Map.of();
  /** Height of a line in the picture, in pixels. It is below 1 for long scripts. */
  private double lineHeight = 1;
  /** Whether the picture must be drawn again. If only the visible part has changed, moving its frame is enough. */
  private boolean artworkDirty = true;

  /** First and last line that the editor shows. */
  private record VisibleRange(int startLine, int endLine) {}

  /**
   * Creates the picture for an editor.
   *
   * @param codeArea the editor that it moves
   */
  public VnsCodeMinimap(CodeArea codeArea) {
    this.codeArea = codeArea;
    getStyleClass().add("code-editor-minimap");
    setAccessibleText("VNS script minimap");
    setMinWidth(MAP_WIDTH);
    setPrefWidth(MAP_WIDTH);
    setMaxWidth(MAP_WIDTH);
    setMinHeight(0);

    Pane track = new Pane(viewport, canvas);
    track.getStyleClass().add("code-minimap-track");
    track.setMinSize(0, 0);
    viewport.getStyleClass().add("code-minimap-viewport");
    viewport.setManaged(false);
    viewport.setMouseTransparent(true);
    canvas.setManaged(false);
    canvas.setCursor(Cursor.HAND);
    getChildren().add(track);

    canvas.widthProperty().bind(track.widthProperty());
    canvas.heightProperty().bind(track.heightProperty());
    canvas.widthProperty().addListener((obs, oldValue, newValue) -> invalidateArtwork());
    canvas.heightProperty().addListener((obs, oldValue, newValue) -> invalidateArtwork());
    sceneProperty().addListener((obs, previous, current) -> {
      if (previous != null) previous.getStylesheets().removeListener(themeChange);
      if (current != null) current.getStylesheets().addListener(themeChange);
      invalidateArtwork();
    });
    canvas.setOnMousePressed(this::navigate);
    canvas.setOnMouseDragged(this::navigate);
    canvas.setOnMouseMoved(this::updateTooltip);
    canvas.setOnScroll(event -> {
      codeArea.scrollYBy(-event.getDeltaY());
      event.consume();
    });
    Tooltip.install(canvas, tooltip);
  }

  /**
   * Sets what to show. Nothing is drawn before {@link #redraw()}. Lines and timelines are only read again if
   * they have changed.
   *
   * @param text the script; {@code null} counts as empty
   * @param diagnostics lines with messages; may be {@code null}
   * @param bookmarks lines with bookmarks; may be {@code null}
   * @param timelines timelines of the script; may be {@code null}
   */
  public void setSnapshot(String text,
                          Collection<DiagnosticMarker> diagnostics,
                          Collection<Integer> bookmarks,
                          Collection<TimelineBlock> timelines) {
    String safeText = text == null ? "" : text;
    boolean textChanged = !safeText.equals(cachedText);
    if (textChanged) {
      cachedText = safeText;
      cachedLines = analyzeLines(safeText);
    }
    List<DiagnosticMarker> newDiagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
    Set<Integer> newBookmarks = bookmarks == null ? Set.of() : new HashSet<>(bookmarks);
    List<TimelineBlock> newTimelines = timelines == null ? List.of() : List.copyOf(timelines);
    boolean timelinesChanged = !newTimelines.equals(this.timelines);
    artworkDirty |= textChanged || timelinesChanged || !newDiagnostics.equals(this.diagnostics)
        || !newBookmarks.equals(this.bookmarks);
    this.diagnostics = newDiagnostics;
    this.bookmarks = newBookmarks;
    if (textChanged || timelinesChanged) {
      this.timelines = newTimelines;
      this.timelineSummaries = computeTimelineSummaries(newTimelines, cachedText);
    }
  }

  /** Reads length and size of each timeline. */
  private static Map<TimelineBlock, TimelineSummary> computeTimelineSummaries(
      List<TimelineBlock> blocks, String text) {
    if (blocks.isEmpty()) return Map.of();
    Map<TimelineBlock, TimelineSummary> out = new HashMap<>();
    String[] lines = text.split("\\n", -1);
    for (TimelineBlock block : blocks) {
      out.put(block, summarizeTimelineBlock(block, lines));
    }
    return out;
  }

  /** Reads length and size of a timeline. If it has a mistake, only its actions are counted. */
  private static TimelineSummary summarizeTimelineBlock(TimelineBlock block, String[] lines) {
    int start = Math.max(0, Math.min(block.startLine(), lines.length - 1));
    int end = Math.max(start, Math.min(block.endLine(), lines.length - 1));
    StringBuilder blockText = new StringBuilder();
    int actionCount = 0;
    for (int i = start; i <= end; i++) {
      String line = lines[i];
      blockText.append(line).append('\n');
      if (TIMELINE_ACTION_PATTERN.matcher(line.strip()).find()) {
        actionCount++;
      }
    }
    try {
      TimelineData data = TimelineDataParser.parse("_minimap_hover", blockText.toString());
      return new TimelineSummary(formatDuration(data.getDurationMs()), data.getTracks().size(), actionCount);
    } catch (Exception ex) {
      return new TimelineSummary("duration n/a", 0, actionCount);
    }
  }

  /** Returns a duration in milliseconds below one second, and otherwise in seconds. */
  static String formatDuration(double durationMs) {
    if (durationMs < 1000.0) {
      return String.format(Locale.ROOT, "%.0f ms", durationMs);
    }
    return String.format(Locale.ROOT, "%.2f s", durationMs / 1000.0);
  }

  /** Draws everything again, for example after a change of size or theme. */
  private void invalidateArtwork() {
    artworkDirty = true;
    redraw();
  }

  /** Draws the picture if something has changed, and moves the frame of the visible part. */
  public void redraw() {
    double width = canvas.getWidth();
    double height = canvas.getHeight();
    double usableHeight = height - MAP_INSET * 2;
    int totalLines = cachedLines.length;
    boolean visible = totalLines > 0 && usableHeight > 0 && width > MARKER_RAIL + MAP_INSET * 2;
    viewport.setVisible(visible);
    GraphicsContext gc = canvas.getGraphicsContext2D();
    if (!visible) {
      gc.clearRect(0, 0, width, height);
      return;
    }

    lineHeight = Math.min(4, usableHeight / totalLines);
    if (artworkDirty) {
      artworkDirty = false;
      gc.clearRect(0, 0, width, height);
      boolean light = EditorTheme.theme() == EditorTheme.Theme.LIGHT;
      double railX = width - MARKER_RAIL;
      gc.setFill(Color.web(light ? "#b4c5d2" : "#626970", 0.42));
      gc.fillRect(railX, MAP_INSET, 1, usableHeight);
      drawTimelineBands(gc, railX, totalLines, light);
      drawScriptTexture(gc, railX, totalLines, light);
      drawMarkers(gc, railX, totalLines, light);
    }

    VisibleRange range = visibleRange(totalLines);
    double viewportHeight = Math.max(8, (range.endLine() - range.startLine() + 1) * lineHeight);
    viewportHeight = Math.min(viewportHeight, usableHeight);
    double y = Math.min(yForLine(range.startLine()), height - MAP_INSET - viewportHeight);
    viewport.resizeRelocate(3, y, width - 6, viewportHeight);
  }

  /** Returns the number of lines in the script. */
  public int totalLines() {
    return cachedLines.length;
  }

  /** Draws a band behind each timeline. Folded ones are paler. */
  private void drawTimelineBands(GraphicsContext gc, double railX, int totalLines, boolean light) {
    for (TimelineBlock block : timelines) {
      int start = clampLine(block.startLine(), totalLines);
      int end = clampLine(block.endLine(), totalLines);
      double y = yForLine(start);
      double height = Math.max(1, (end - start + 1) * lineHeight);
      gc.setFill(Color.web(light ? "#5489aa" : "#7794ad", block.folded() ? 0.12 : 0.19));
      gc.fillRoundRect(5, y, railX - 8, height, 3, 3);
      gc.setFill(Color.web(light ? "#417395" : "#889fb3", block.folded() ? 0.45 : 0.68));
      gc.fillRect(6, y, 1, height);
    }
  }

  /**
   * Draws a stroke for each line, as long as its text. In a long script, some lines are skipped, but never
   * labels.
   */
  private void drawScriptTexture(GraphicsContext gc, double railX, int totalLines, boolean light) {
    double height = Math.clamp(lineHeight * 0.52, 0.85, 1.6);
    double contentWidth = railX - 22;
    int stride = Math.max(1, (int) Math.ceil(0.7 / lineHeight));
    for (int i = 0; i < totalLines; i += stride) {
      LineSummary line = cachedLines[i];
      if (line.kind() == LineKind.EMPTY) continue;
      double y = yForLine(i) + (lineHeight - height) / 2;
      double width = contentWidth * Math.clamp(line.length() / 88.0, 0.12, 1);
      double x = switch (line.kind()) {
        case SPEAKER, CHOICE -> 16;
        case COMMENT, TEXT -> 13;
        default -> 10;
      };
      gc.setFill(lineColor(line.kind(), light));
      gc.fillRoundRect(x, y, width, height, 1, 1);
    }
    gc.setFill(lineColor(LineKind.LABEL, light));
    for (int i = 0; i < totalLines; i++) {
      if (cachedLines[i].kind() == LineKind.LABEL) {
        gc.fillRect(5, yForLine(i) + Math.max(0, (lineHeight - 1.5) / 2), 3, 1.5);
      }
    }
  }

  /** Draws the bookmarks and messages in the strip at the right. */
  private void drawMarkers(GraphicsContext gc, double railX, int totalLines, boolean light) {
    gc.setFill(Color.web(light ? "#54759e" : "#9bb8d3"));
    for (int line : bookmarks) {
      double y = yForLine(clampLine(line, totalLines)) + lineHeight / 2;
      gc.fillPolygon(new double[]{railX + 3, railX + 6, railX + 3},
          new double[]{y - 2, y, y + 2}, 3);
    }
    // Errors take precedence when several marks share the same pixels.
    for (DiagnosticSeverity severity : List.of(DiagnosticSeverity.INFO, DiagnosticSeverity.WARNING, DiagnosticSeverity.ERROR)) {
      gc.setFill(switch (severity) {
        case INFO -> Color.web(light ? "#497894" : "#8faac5");
        case WARNING -> Color.web(light ? "#ad6927" : "#dbaa6c");
        case ERROR -> Color.web(light ? "#a83841" : "#dd7b85");
      });
      for (DiagnosticMarker marker : diagnostics) {
        if (marker.severity() != severity) continue;
        double y = yForLine(clampLine(marker.line(), totalLines)) + lineHeight / 2;
        gc.fillRoundRect(railX + 7, y - 1, 5, 2, 1, 1);
      }
    }
  }

  /** Returns the color for a kind of line. */
  private static Color lineColor(LineKind kind, boolean light) {
    return switch (kind) {
      case LABEL -> Color.web(light ? "#8a6334" : "#c2a47d");
      case DIRECTIVE, COMMAND, TIMELINE -> Color.web(light ? "#4c6e8a" : "#8da7bb");
      case SPEAKER, CHOICE -> Color.web(light ? "#466b5d" : "#92aa9b");
      case TEXT -> Color.web(light ? "#6b7d8b" : "#879097");
      case COMMENT -> Color.web(light ? "#a4b0b8" : "#62686e");
      case EMPTY -> Color.TRANSPARENT;
    };
  }

  /** Moves the editor and its cursor to the line under the mouse. */
  private void navigate(MouseEvent event) {
    int totalLines = cachedLines.length;
    if (!event.isPrimaryButtonDown() || totalLines == 0 || !viewport.isVisible()) return;
    int targetLine = lineAtY(event.getY(), totalLines);
    codeArea.showParagraphAtTop(targetLine);
    codeArea.moveTo(targetLine, 0);
    codeArea.requestFocus();
    event.consume();
  }

  /** Changes the tooltip to the line under the mouse. */
  private void updateTooltip(MouseEvent event) {
    int totalLines = cachedLines.length;
    if (totalLines == 0 || lineHeight <= 0) {
      tooltip.setText("JVN script map");
      return;
    }
    int line = lineAtY(event.getY(), totalLines);
    tooltip.setText(tooltipTextForLine(line));
  }

  /** Returns the tooltip for a line: its timeline, label or speaker, or otherwise its kind. */
  String tooltipTextForLine(int line) {
    LineSummary summary = cachedLines[line];
    TimelineBlock timeline = timelineBlockAt(line);
    StringBuilder text = new StringBuilder("Line ").append(line + 1);
    if (timeline != null) {
      TimelineSummary timelineSummary = timelineSummaries.get(timeline);
      text.append(" | timeline lines ").append(timeline.startLine() + 1)
          .append('-').append(timeline.endLine() + 1);
      if (timelineSummary != null) {
        text.append(" | ").append(timelineSummary.durationLabel())
            .append(" | ").append(timelineSummary.trackCount())
            .append(timelineSummary.trackCount() == 1 ? " track" : " tracks")
            .append(" | ").append(timelineSummary.actionCount())
            .append(timelineSummary.actionCount() == 1 ? " action" : " actions");
      }
      if (timeline.folded()) {
        text.append(" | folded");
      }
    } else if (summary.kind() == LineKind.LABEL) {
      text.append(" | @label ").append(summary.label());
    } else if (summary.kind() == LineKind.SPEAKER) {
      text.append(" | dialogue: ").append(summary.speaker());
    } else if (summary.kind() == LineKind.TEXT || summary.kind() == LineKind.CHOICE) {
      String nearbySpeaker = nearbySpeaker(line);
      if (nearbySpeaker != null) {
        text.append(" | dialogue near: ").append(nearbySpeaker);
      } else {
        text.append(" | ").append(summary.kind().name().toLowerCase(Locale.ROOT));
      }
    } else {
      text.append(" | ").append(summary.kind().name().toLowerCase(Locale.ROOT));
    }
    return text.toString();
  }

  /** Returns the first timeline that contains a line, or {@code null}. */
  private TimelineBlock timelineBlockAt(int line) {
    for (TimelineBlock block : timelines) {
      if (line >= block.startLine() && line <= block.endLine()) {
        return block;
      }
    }
    return null;
  }

  /** Returns the speaker of the nearest line above, up to a limit, or {@code null}. */
  private String nearbySpeaker(int line) {
    int floor = Math.max(0, line - SPEAKER_LOOKBACK_LINES);
    for (int i = line; i >= floor; i--) {
      if (cachedLines[i].kind() == LineKind.SPEAKER) {
        return cachedLines[i].speaker();
      }
    }
    return null;
  }

  /** Limits a line to those in the script. */
  private int clampLine(int line, int totalLines) {
    if (totalLines <= 0) return 0;
    return Math.max(0, Math.min(line, totalLines - 1));
  }

  /** Returns the lines that the editor shows. If it can't tell yet, some lines around the cursor are returned. */
  private VisibleRange visibleRange(int totalLines) {
    int start;
    int end;
    try {
      start = codeArea.firstVisibleParToAllParIndex();
      end = codeArea.lastVisibleParToAllParIndex();
    } catch (Exception ex) {
      start = Math.max(0, codeArea.getCurrentParagraph() - 10);
      end = Math.min(totalLines - 1, codeArea.getCurrentParagraph() + 30);
    }
    start = clampLine(start, totalLines);
    end = clampLine(end, totalLines);
    if (end < start) end = start;
    return new VisibleRange(start, end);
  }

  /** Returns the top of a line in the picture. */
  private double yForLine(int line) {
    return MAP_INSET + line * lineHeight;
  }

  /** Returns the line at a height in the picture, limited to those in the script. */
  private int lineAtY(double y, int totalLines) {
    return clampLine((int) ((y - MAP_INSET) / lineHeight), totalLines);
  }

  /** Reads the kinds of all lines. */
  private static LineSummary[] analyzeLines(String text) {
    String[] lines = text == null || text.isEmpty() ? new String[0] : text.split("\\n", -1);
    LineSummary[] summaries = new LineSummary[lines.length];
    for (int i = 0; i < lines.length; i++) {
      summaries[i] = analyzeLine(lines[i]);
    }
    return summaries;
  }

  /** Reads the kind of a line by its beginning. The contents of a timeline are treated like other lines. */
  private static LineSummary analyzeLine(String raw) {
    String line = raw == null ? "" : raw.strip();
    if (line.isEmpty()) return new LineSummary(LineKind.EMPTY, "", "", 0);

    Matcher label = LABEL_PATTERN.matcher(line);
    if (label.find()) {
      return new LineSummary(LineKind.LABEL, label.group(1), "", line.length());
    }
    if (TIMELINE_PATTERN.matcher(line).find()) {
      return new LineSummary(LineKind.TIMELINE, "", "", line.length());
    }
    if (line.startsWith("#")) {
      return new LineSummary(LineKind.COMMENT, "", "", line.length());
    }
    if (line.startsWith("@")) {
      return new LineSummary(LineKind.DIRECTIVE, "", "", line.length());
    }
    if (line.startsWith("[")) {
      return new LineSummary(LineKind.COMMAND, "", "", line.length());
    }
    if (line.startsWith(">")) {
      return new LineSummary(LineKind.CHOICE, "", "", line.length());
    }
    Matcher speaker = SPEAKER_PATTERN.matcher(line);
    if (speaker.find()) {
      return new LineSummary(LineKind.SPEAKER, "", speaker.group(1).trim(), line.length());
    }
    return new LineSummary(LineKind.TEXT, "", "", line.length());
  }
}
