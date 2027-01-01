package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class VnExecutionTest {
  @Test void yieldsWithoutSkippingCommandsOrDialogue() {
    var builder = new VnScenarioBuilder("setup");
    for (int i = 0; i < 2000; i++) builder.external("count", "x");
    var scene = new VnScene(builder.dialogue("A", "Ready").end().build());
    int[] calls = {0};
    scene.setInterop((command, active) -> {
      calls[0]++;
      return VnInteropResult.advance();
    });
    scene.onEnter();
    assertEquals(1000, calls[0]);
    scene.advanceFromClick();
    scene.update(16);
    assertEquals(2000, calls[0]);
    scene.advance();
    scene.update(16);
    assertEquals(VnNodeType.DIALOGUE, scene.getState().getCurrentNode().getType());
    assertEquals(1, scene.getState().getRollbackStack().size());
    assertFalse(scene.hasActiveError());
  }

  @Test void suspendedCommandSurvivesRollbackAndForward() {
    var builder = new VnScenarioBuilder("test").dialogue("A", "Before");
    for (int i = 0; i < 1000; i++) builder.waitMs(0);
    var scene = new VnScene(builder.background("room").dialogue("B", "After").build());
    scene.onEnter();
    scene.advance();
    assertNull(scene.getState().getCurrentBackgroundId());
    assertTrue(scene.rollback());
    assertTrue(scene.rollforward());
    assertEquals("room", scene.getState().getCurrentBackgroundId());
    assertEquals(2, scene.getState().getRollbackStack().size());
  }

  @Test void stepOffDialogueAndReportTheFailingInclude() {
    var scene = new VnScene(new VnScenarioBuilder("test").dialogue("A", "Before")
        .sourceLocation("part.vns", 2).external("bad", "x")
        .sourceLocation("main.vns", 3).dialogue("B", "After").build());
    scene.setInterop((cmd, active) -> { throw new IllegalArgumentException("bad command"); });
    scene.onEnter();
    scene.stepDialogue();
    assertTrue(scene.isPausedAtBreakpoint());
    assertNull(scene.getActiveError());
    scene.resumeBreakpoint(false);
    assertEquals("part.vns", scene.getActiveError().getSourceName());
    assertEquals(2, scene.getActiveError().getLineNumber());
    assertEquals(3, scene.getState().getCurrentNode().getSourceLine());
  }

  @Test void loopReportsLineAndStopsUntilDismissed() {
    var scene = new VnScene(new VnScenarioBuilder("loop").label("again").sourceLine(13)
        .jump("again").build());
    scene.onEnter();
    for (int i = 0; i < 99; i++) scene.update(16);
    var error = scene.getActiveError();
    assertNotNull(error);
    assertEquals(13, error.getLineNumber());
    scene.update(16);
    assertSame(error, scene.getActiveError());
    scene.clearActiveError();
    scene.update(16);
    assertFalse(scene.hasActiveError());
  }

  @Test void breakBeforeSideEffectsThenStepAndContinue() {
    var scene = new VnScene(new VnScenarioBuilder("debug").sourceLine(2).background("room")
        .sourceLine(3).dialogue("A", "Hi").sourceLine(4).dialogue("A", "Bye").build());
    scene.setBreakpointPredicate(line -> line == 2 || line == 4);
    scene.onEnter();
    assertTrue(scene.isPausedAtBreakpoint());
    scene.update(16);
    scene.advance();
    assertNull(scene.getState().getCurrentBackgroundId());
    scene.resumeBreakpoint(true);
    assertEquals("room", scene.getState().getCurrentBackgroundId());
    assertTrue(scene.isPausedAtBreakpoint());
    assertEquals(0, scene.getState().getRollbackStack().size());
    scene.resumeBreakpoint(false);
    assertFalse(scene.isPausedAtBreakpoint());
    assertEquals(1, scene.getState().getRollbackStack().size());
    scene.advance();
    assertTrue(scene.isPausedAtBreakpoint());
    assertTrue(scene.rollback());
    assertFalse(scene.isPausedAtBreakpoint());
    assertEquals(3, scene.getState().getCurrentNode().getSourceLine());
  }
}
