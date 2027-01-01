package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.jvn.editor.ui.actioneditor.PuppeteerTimelineImports;
import org.junit.jupiter.api.Test;

/** Which timeline {@link PuppeteerLauncherPanel#resolveSnapshot(String, int)} finds at a line, and where it starts. */
class PuppeteerTimelineAtLineTest {

  @Test
  void aClearedAnimationIsOpenedInsteadOfTheOneBeforeIt() {
    String source = "@external jes_timeline wave\nNarrator: Hello\ntimeline {\n}";
    var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 2);
    assertTrue(snapshot.hasInlineTimeline());
    assertEquals(2, snapshot.inlineTimelineStartLine);
    assertNotNull(new PuppeteerTimelineImports(null, (name, problem) -> fail(problem)).importTimelineFromSnapshot(snapshot));
    assertFalse(PuppeteerLauncherPanel.resolveSnapshot(source, 1).hasInlineTimeline());
  }

  @Test
  void lineSeparatorsInPastedTextDoNotMoveLineNumbers() {
    String source = "Narrator: One\u2028two\u0085three\u2029four\ntimeline {\n  wait 100\n}\n@external jes_timeline wave";
    var snapshot = PuppeteerLauncherPanel.resolveSnapshot(source, 2);
    assertEquals(1, snapshot.inlineTimelineStartLine);
    assertEquals(3, snapshot.inlineTimelineHistory.getFirst().endLine());
    assertEquals(4, PuppeteerLauncherPanel.resolveSnapshot(source, 4).referencedTimelineLine);
  }
}
