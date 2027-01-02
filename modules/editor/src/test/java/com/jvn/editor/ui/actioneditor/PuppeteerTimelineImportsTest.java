package com.jvn.editor.ui.actioneditor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.editor.ui.PuppeteerLauncherPanel.LaunchTimelineMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PuppeteerTimelineImportsTest {
  private static final String TIMELINE = """
      timeline {
        move "hero" { x: 40 dur: 500 }
      }
      """;

  @TempDir Path root;
  private final List<String> failures = new ArrayList<>();

  private PuppeteerTimelineImports imports() {
    return new PuppeteerTimelineImports(root.toFile(), (name, error) -> failures.add(name));
  }

  private void writeTimeline(String name, String code) throws Exception {
    Files.createDirectories(root.resolve("scripts/timelines"));
    Files.writeString(root.resolve("scripts/timelines").resolve(name + ".jes"), code);
  }

  @Test
  void plainAndCompactPreviewsRestoreTheRuntimeBaseAndMovingPivot() {
    var original = new AnimationProject();
    // The preceding shot has already moved the actor 30 pixels from its runtime base.
    original.setSceneEntitySnapshots(List.of(new AnimationProject.SceneEntitySnapshot(
        "hero", "sprite", "hero.png", 990, 800, 100, 200, 0.5, 1, 0, true, 1,
        940, 600, 1040, 800, 960, 800)));
    var actor = original.getOrCreateTrack("hero");
    actor.addKeyframe(PropertyType.X, new Keyframe(0, 990));
    actor.addKeyframe(PropertyType.X, new Keyframe(500, 1150));
    actor.addKeyframe(PropertyType.PIVOT_X, new Keyframe(0, 0.5));
    actor.addKeyframe(PropertyType.PIVOT_X, new Keyframe(500, 0));
    for (String code : List.of(CodeExporter.export(original), CodeExporter.exportCompact(original))) {
      var staged = CodeImporter.importCode("test", code, original);
      for (int time : new int[]{0, 250, 500}) {
        assertEquals(actor.getValueAt(PropertyType.X, time),
            staged.getTrack("hero").getValueAt(PropertyType.X, time), 0.5, code);
      }
    }
    // An ordinary import still hands the offsets to the story loader.
    assertEquals(40, CodeImporter.importCode("test", TIMELINE).getTrack("hero").getValueAt(PropertyType.X, 500));
  }

  @Test
  void loadsANamedTimelineFromTheProject() throws Exception {
    writeTimeline("wave", TIMELINE);
    assertNotNull(imports().importNamedTimeline("wave", true).getTrack("hero"));
    assertNull(imports().importNamedTimeline("missing", true));
    assertEquals(List.of(), failures);
  }

  @Test
  void reportsAnUnreadableTimelineOnlyWhenAsked() throws Exception {
    // Not valid UTF-8, so reading it fails.
    writeTimeline("broken", "");
    Files.write(root.resolve("scripts/timelines/broken.jes"), new byte[] {(byte) 0xC3, (byte) 0x28});
    assertNull(imports().importNamedTimeline("broken", false));
    assertEquals(List.of(), failures);
    assertNull(imports().importNamedTimeline("broken", true));
    assertEquals(List.of("broken"), failures);
  }

  @Test
  void readsAnInlineTimelineAsOffsetsUnlessAnotherTimelineWasChosen() {
    String source = "@charimg hero neutral hero.png\n[show hero center neutral]\n" + TIMELINE + "Narrator: done\n";
    var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 3);
    var imported = imports().importTimelineFromSnapshot(snapshot);
    assertNotNull(imported.getTrack("hero"));
    assertTrue(PuppeteerTimelineImports.shouldTreatImportedTimelineAsVnOffsets(
        null, snapshot, imported, LaunchTimelineMode.AUTO));
    assertFalse(PuppeteerTimelineImports.shouldTreatImportedTimelineAsVnOffsets(
        "wave", snapshot, imported, LaunchTimelineMode.AUTO));
    assertFalse(PuppeteerTimelineImports.shouldTreatImportedTimelineAsVnOffsets(
        null, snapshot, imported, LaunchTimelineMode.NEW_FROM_SNAPSHOT));
    assertTrue(PuppeteerTimelineImports.shouldPrimeLoadedTimelineScene(
        null, snapshot, imported, LaunchTimelineMode.LOAD_TIMELINE));
  }
}
