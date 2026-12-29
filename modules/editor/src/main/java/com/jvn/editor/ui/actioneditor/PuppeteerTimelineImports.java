package com.jvn.editor.ui.actioneditor;

import java.io.File;
import java.nio.file.Files;
import java.util.function.BiConsumer;

import com.jvn.editor.ui.PuppeteerLauncherPanel;

/**
 * Loads the timeline that Puppeteer opens for a story position, and decides how to read it.
 *
 * <p>A timeline can be written in the script itself or stored as a file in the project's
 * {@code scripts/timelines} folder; both end up as an {@link AnimationProject}. The static methods answer the
 * questions that follow: whether positions are offsets of the story or coordinates of the scene, whether the
 * playhead starts at the end, and whether the timeline is being edited or only replayed.
 *
 * <p>A timeline that is missing or can't be read gives {@code null} and never an exception. A timeline that
 * exists but fails to load is also reported to the callback given to the constructor, if the caller asks for
 * that; a missing one is not.
 */
public final class PuppeteerTimelineImports {

  private final File projectRoot;
  private final BiConsumer<String, Exception> onFailure;

  /** {@code onFailure} is told the timeline's name when an import that should be reported fails. */
  public PuppeteerTimelineImports(File projectRoot, BiConsumer<String, Exception> onFailure) {
    this.projectRoot = projectRoot;
    this.onFailure = onFailure;
  }

  /**
   * Returns true if the position is inside or after a timeline and the user didn't choose another. The playhead then
   * starts at its end.
   */
  public static boolean shouldApplySnapshotTimelineAtCursor(
      String selectedTimelineName,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    if (selectedTimelineName != null && !selectedTimelineName.isBlank()) return false;
    if (snapshot == null) return false;
    if (snapshot.hasInlineTimeline()) return true;
    return snapshot.referencedTimelineName != null && !snapshot.referencedTimelineName.isBlank();
  }

  /** Returns true if a timeline of the story is opened for editing, so that only the timelines before it are replayed. */
  public static boolean shouldPrimeLoadedTimelineScene(
      String selectedTimelineName,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      AnimationProject imported,
      PuppeteerLauncherPanel.LaunchTimelineMode launchMode
  ) {
    if (imported == null || snapshot == null || !snapshot.hasTimelineContext()) return false;
    if (selectedTimelineName != null && !selectedTimelineName.isBlank()) return false;
    return launchMode == PuppeteerLauncherPanel.LaunchTimelineMode.LOAD_TIMELINE;
  }

  /**
   * Returns true if the timeline's positions are offsets from where the story placed the entities. Timelines that store
   * their own scene use scene coordinates.
   */
  public static boolean shouldTreatImportedTimelineAsVnOffsets(
      String selectedTimelineName,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      AnimationProject imported,
      PuppeteerLauncherPanel.LaunchTimelineMode launchMode
  ) {
    if (imported == null || snapshot == null) return false;
    if (selectedTimelineName != null && !selectedTimelineName.isBlank()) return false;
    if (launchMode == PuppeteerLauncherPanel.LaunchTimelineMode.NEW_FROM_SNAPSHOT) return false;
    if (!imported.getSceneEntitySnapshotsView().isEmpty()) return false;
    return snapshot.hasTimelineContext();
  }

  /** Loads the position's timeline and reports a failure. */
  public AnimationProject importTimelineFromSnapshot(PuppeteerLauncherPanel.SceneSnapshot snapshot) {
    return importTimelineFromSnapshot(snapshot, true);
  }

  /**
   * Loads the position's timeline, written in the script or referenced by name. Returns null if there is none or it
   * can't be read.
   */
  public AnimationProject importTimelineFromSnapshot(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      boolean showWarningOnFailure
  ) {
    if (snapshot == null) return null;
    String preferredTimelineName = snapshot.preferredTimelineName();
    if (snapshot.hasInlineTimeline()) {
      try {
        return CodeImporter.importCode(
            preferredTimelineName != null && !preferredTimelineName.isBlank() ? preferredTimelineName : "inline_timeline",
            wrapInlineTimeline(snapshot.inlineTimelineBody));
      } catch (Exception ex) {
        if (showWarningOnFailure) {
          onFailure.accept("inline timeline", ex);
        }
        return null;
      }
    }
    if (preferredTimelineName != null && !preferredTimelineName.isBlank()) {
      return importNamedTimeline(preferredTimelineName, showWarningOnFailure);
    }
    return null;
  }

  /** Loads one of the timelines written in the script. Returns null if it is empty or can't be read. */
  AnimationProject importInlineTimelineFromSnapshot(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.InlineTimelineContext context,
      boolean showWarningOnFailure
  ) {
    if (context == null || context.body() == null || context.body().isBlank()) return null;
    String name = inlineTimelineName(snapshot, context);
    try {
      return CodeImporter.importCode(name, wrapInlineTimeline(context.body()));
    } catch (Exception ex) {
      if (showWarningOnFailure) {
        onFailure.accept(name, ex);
      }
      return null;
    }
  }

  /** Returns a name made of the story label and the line, starting from 1. */
  private static String inlineTimelineName(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.InlineTimelineContext context
  ) {
    String base = snapshot != null && snapshot.currentLabel != null && !snapshot.currentLabel.isBlank()
        ? snapshot.currentLabel
        : "inline_timeline";
    String normalized = base.replaceAll("[^A-Za-z0-9_]+", "_")
        .replaceAll("_+", "_")
        .replaceAll("^_+|_+$", "");
    if (normalized.isBlank()) normalized = "inline_timeline";
    int line = context == null ? 1 : Math.max(1, context.startLine() + 1);
    return normalized + "_inline_" + line;
  }

  /** Turns the lines of a timeline into complete JES code. */
  private static String wrapInlineTimeline(String body) {
    String content = body != null ? body.strip() : "";
    if (content.isEmpty()) return "timeline {\n}\n";
    return "timeline {\n" + content + "\n}\n";
  }

  /**
   * Loads a timeline from the project's {@code scripts/timelines} folder. Returns null if it is missing or can't be
   * read.
   */
  public AnimationProject importNamedTimeline(String selectedName, boolean showWarningOnFailure) {
    if (projectRoot == null || selectedName == null || selectedName.isBlank()) return null;
    try {
      File timelinesDir = new File(projectRoot, "scripts/timelines");
      File jesFile = new File(timelinesDir, selectedName + ".jes");
      if (!jesFile.isFile()) return null;
      String code = Files.readString(jesFile.toPath());
      return CodeImporter.importCode(selectedName, code);
    } catch (Exception ex) {
      if (showWarningOnFailure) {
        onFailure.accept(selectedName, ex);
      }
      return null;
    }
  }
}
