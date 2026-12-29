package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnTimelineDiagnostics;

/**
 * Checks the timelines in a story script and turns the findings of {@link VnTimelineDiagnostics} into messages
 * of the editor. {@link VnsScriptAnalyzer} calls it.
 */
final class VnsTimelineDiagnostics {
  private VnsTimelineDiagnostics() {
  }

  /** Checks a script with the default limit for large timelines. */
  static List<VnsScriptAnalyzer.Diagnostic> analyze(String source, VnScenario scenario) {
    return analyze(source, scenario, EditorPreferences.DEFAULT_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD);
  }

  /**
   * Checks a script. Each timeline is checked with the characters that are visible before it. Timelines that
   * can't be read are skipped, because the parser already reports them.
   *
   * @param source the script
   * @param scenario the parsed script. Without it, there are no messages.
   * @param largeBlockActionThreshold number of actions above which a timeline gets a hint; 0 or less turns this
   *     off
   */
  static List<VnsScriptAnalyzer.Diagnostic> analyze(
      String source, VnScenario scenario, int largeBlockActionThreshold) {
    if (source == null || source.isBlank() || scenario == null) return List.of();
    int[] lineStarts = lineStarts(source);
    PuppeteerLauncherPanel.SceneSnapshot document = PuppeteerLauncherPanel.resolveSnapshot(
        source, Math.max(0, lineStarts.length - 1));
    if (document.inlineTimelineHistory == null || document.inlineTimelineHistory.isEmpty()) return List.of();

    List<VnsScriptAnalyzer.Diagnostic> diagnostics = new ArrayList<>();
    PuppeteerLauncherPanel.VisibleCharacterScan characters =
        new PuppeteerLauncherPanel.VisibleCharacterScan(source);
    for (PuppeteerLauncherPanel.InlineTimelineContext context : document.inlineTimelineHistory) {
      if (context == null || context.body() == null || context.body().isBlank()) continue;
      try {
        TimelineData data = TimelineDataParser.parse(
            "_vns_diagnostic_" + Math.max(0, context.startLine()),
            context.body());
        VnScene scene = sceneWithCharacters(
            scenario, characters.charactersAt(Math.max(0, context.startLine() - 1)));
        VnTimelineDiagnostics.Report report = VnTimelineDiagnostics.diagnose(
            data, scenario, scene.getState());
        for (VnTimelineDiagnostics.Finding finding : report.findings()) {
          diagnostics.add(toEditorDiagnostic(source, lineStarts, context, finding));
        }
        VnsScriptAnalyzer.Diagnostic sizeHint =
            largeBlockHint(source, lineStarts, context, data, largeBlockActionThreshold);
        if (sizeHint != null) diagnostics.add(sizeHint);
      } catch (RuntimeException ignored) {
        // The strict VNS/JES parser already reports syntax failures with a more
        // precise token location. Avoid adding a second generic diagnostic.
      }
    }
    return List.copyOf(diagnostics);
  }

  /** Returns the number of all keyframes and cues of a timeline. */
  private static int countActions(TimelineData data) {
    int count = 0;
    for (TimelineData.Track track : data.getTracks()) {
      for (List<?> keyframes : track.getAllKeyframes().values()) {
        count += keyframes.size();
      }
      for (List<?> keyframes : track.getAllCustomKeyframes().values()) {
        count += keyframes.size();
      }
    }
    count += data.getAudioCues().size();
    count += data.getEventCues().size();
    return count;
  }

  /** Returns a hint for a timeline with many actions, or {@code null}. */
  private static VnsScriptAnalyzer.Diagnostic largeBlockHint(
      String source,
      int[] lineStarts,
      PuppeteerLauncherPanel.InlineTimelineContext context,
      TimelineData data,
      int threshold) {
    if (threshold <= 0) return null;
    int actionCount = countActions(data);
    if (actionCount <= threshold) return null;

    int startLine = Math.max(0, context.startLine());
    int[] lineBounds = lineBounds(source, lineStarts, startLine);
    String duration = VnsCodeEditor.formatTimelineOutlineDuration(context.body());
    String message = String.format(Locale.ROOT,
        "Large timeline block (%d actions, %s, %d track%s, lines %d-%d). "
            + "Fold this block or open it in Puppeteer for easier editing.",
        actionCount,
        duration == null ? "unknown duration" : duration,
        data.getTracks().size(),
        data.getTracks().size() == 1 ? "" : "s",
        startLine + 1,
        Math.max(startLine + 1, context.endLine() + 1));
    return VnsScriptAnalyzer.Diagnostic.info(
        "timeline_large_block",
        message,
        lineBounds[0],
        lineBounds[1],
        startLine,
        null,
        null,
        -1);
  }

  /** Creates a story scene in which the given characters are visible. */
  private static VnScene sceneWithCharacters(
      VnScenario scenario,
      List<PuppeteerLauncherPanel.CharacterEntry> characters
  ) {
    VnScene scene = new VnScene(scenario);
    for (PuppeteerLauncherPanel.CharacterEntry character : characters) {
      if (character == null || character.characterId == null || character.characterId.isBlank()) continue;
      CharacterPosition base = character.customPosition && Double.isFinite(character.positionX)
          ? CharacterPosition.at(character.positionX, character.positionY)
          : CharacterPosition.predefined(character.position);
      String displaySlot = character.displaySlot == null || character.displaySlot.isBlank()
          ? "timeline-diagnostic-" + character.characterId
          : character.displaySlot;
      scene.getState().showCharacter(
          base == null ? CharacterPosition.CENTER : base,
          character.characterId,
          character.expression == null || character.expression.isBlank() ? "neutral" : character.expression,
          character.layerOrder,
          displaySlot);
    }
    return scene;
  }

  /**
   * Turns a finding into a message. It marks the name of its target if that is found within the timeline, and
   * otherwise the timeline's first line.
   */
  private static VnsScriptAnalyzer.Diagnostic toEditorDiagnostic(
      String source,
      int[] lineStarts,
      PuppeteerLauncherPanel.InlineTimelineContext context,
      VnTimelineDiagnostics.Finding finding
  ) {
    int line = Math.max(0, context.startLine());
    int[] lineBounds = lineBounds(source, lineStarts, line);
    int start = lineBounds[0];
    int end = lineBounds[1];
    if (finding.target() != null && !finding.target().startsWith("(")) {
      int searchEnd = offsetForLine(source, lineStarts, Math.max(line + 1, context.endLine() + 1));
      String quoted = "\"" + finding.target() + "\"";
      // The match has to start before searchEnd but may continue past it.
      int found = source.indexOf(
          quoted, start, Math.max(start, Math.min(source.length(), searchEnd + quoted.length() - 1)));
      if (found >= start) {
        start = found + 1;
        end = start + finding.target().length();
        line = lineForOffset(lineStarts, start);
      }
    }
    String message = finding.description();
    if (finding.quickFix() != null) message += " Fix: " + finding.quickFix();
    String kind = "timeline_" + finding.code().name().toLowerCase(Locale.ROOT);
    if (finding.blocksPlayback() || finding.severity() == VnTimelineDiagnostics.Severity.ERROR) {
      return VnsScriptAnalyzer.Diagnostic.error(kind, message, start, end, line, null, null, -1);
    }
    return VnsScriptAnalyzer.Diagnostic.warning(kind, message, start, end, line, null, null, -1);
  }

  /** Returns the start and end of a line. The end is at least one character after the start. */
  private static int[] lineBounds(String source, int[] lineStarts, int line) {
    int start = offsetForLine(source, lineStarts, line);
    int end = source.indexOf('\n', start);
    if (end < 0) end = source.length();
    return new int[] {start, Math.max(start + 1, end)};
  }

  /** Returns the offset where each line starts. */
  private static int[] lineStarts(String source) {
    return IntStream.concat(
        IntStream.of(0),
        IntStream.range(0, source.length()).filter(i -> source.charAt(i) == '\n').map(i -> i + 1)
    ).toArray();
  }

  /** Returns the position at which a line starts, or the end of the text for lines after the last one. */
  private static int offsetForLine(String source, int[] lineStarts, int line) {
    if (line <= 0) return 0;
    return line < lineStarts.length ? lineStarts[line] : source.length();
  }

  /** Returns the line of a position, both counted from 0. */
  private static int lineForOffset(int[] lineStarts, int offset) {
    int index = Arrays.binarySearch(lineStarts, offset);
    return index >= 0 ? index : -index - 2;
  }
}
