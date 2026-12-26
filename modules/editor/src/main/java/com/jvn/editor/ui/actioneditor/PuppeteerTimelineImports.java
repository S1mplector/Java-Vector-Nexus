package com.jvn.editor.ui.actioneditor;

import java.io.File;
import java.nio.file.Files;
import java.util.function.BiConsumer;

import com.jvn.editor.ui.PuppeteerLauncherPanel;

/** Loads the timeline that Puppeteer opens for a story position, and decides how to read it. */
public final class PuppeteerTimelineImports {

  private final File projectRoot;
  private final BiConsumer<String, Exception> onFailure;

  /** {@code onFailure} is told the timeline's name when an import that should be reported fails. */
  public PuppeteerTimelineImports(File projectRoot, BiConsumer<String, Exception> onFailure) {
    this.projectRoot = projectRoot;
    this.onFailure = onFailure;
  }

  public static boolean shouldApplySnapshotTimelineAtCursor(
      String selectedTimelineName,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    if (selectedTimelineName != null && !selectedTimelineName.isBlank()) return false;
    if (snapshot == null) return false;
    if (snapshot.hasInlineTimeline()) return true;
    return snapshot.referencedTimelineName != null && !snapshot.referencedTimelineName.isBlank();
  }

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

  public AnimationProject importTimelineFromSnapshot(PuppeteerLauncherPanel.SceneSnapshot snapshot) {
    return importTimelineFromSnapshot(snapshot, true);
  }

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

  private static String wrapInlineTimeline(String body) {
    String content = body != null ? body.strip() : "";
    if (content.isEmpty()) return "timeline {\n}\n";
    return "timeline {\n" + content + "\n}\n";
  }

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
