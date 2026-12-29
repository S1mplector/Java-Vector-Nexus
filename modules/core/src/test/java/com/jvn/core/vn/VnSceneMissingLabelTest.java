package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** A jump to a label that doesn't exist shows the error screen and is not repeated. */
class VnSceneMissingLabelTest {
  @Test
  void jumpContinuesWithTheNextStep() {
    VnScene scene = started(new VnScenarioBuilder("jump").jump("nowhere").dialogue("Narrator", "After").end());

    assertMissing(scene);
    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  /** A failed call must not leave a return address behind, or a later return would go there. */
  @Test
  void callContinuesWithTheNextStepAndLeavesNoReturnAddress() {
    VnScene scene = started(new VnScenarioBuilder("call").call("nowhere").dialogue("Narrator", "After").end());

    assertMissing(scene);
    assertEquals(1, scene.getState().getCurrentNodeIndex());
    assertEquals(-1, scene.getState().popCallStack());
  }

  @Test
  void conditionalJumpIsHandledOnce() {
    AtomicInteger calls = new AtomicInteger();
    VnScene scene = new VnScene(
        new VnScenarioBuilder("cond").external("cond", "if 1 == 1 goto nowhere").dialogue("Narrator", "After").end().build());
    DefaultVnInterop interop = new DefaultVnInterop();
    scene.setInterop((command, vnScene) -> {
      calls.incrementAndGet();
      return interop.handle(command, vnScene);
    });
    scene.onEnter();

    assertMissing(scene);
    assertEquals(1, calls.get());
    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  /** The player can still take another choice. */
  @Test
  void choiceStaysOpen() {
    VnScene scene = started(new VnScenarioBuilder("choice")
        .choiceWithTargets(new String[][] {{"Broken", "nowhere"}, {"Fine", "there"}})
        .label("there").dialogue("Narrator", "There").end());

    scene.selectChoice(0);
    assertMissing(scene);
    assertEquals(0, scene.getState().getCurrentNodeIndex());

    scene.clearActiveError();
    scene.selectChoice(1);
    assertFalse(scene.hasActiveError());
    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void jumpFromOutsideDoesNotRunTheCurrentStepAgain() {
    VnScene scene = started(new VnScenarioBuilder("outside").dialogue("Narrator", "Here").end());

    scene.jumpToLabel("nowhere");

    assertMissing(scene);
    assertEquals(0, scene.getState().getCurrentNodeIndex());
  }

  private static VnScene started(VnScenarioBuilder story) {
    VnScene scene = new VnScene(story.build());
    scene.onEnter();
    return scene;
  }

  private static void assertMissing(VnScene scene) {
    assertTrue(scene.hasActiveError());
    assertEquals("Label 'nowhere' not found", scene.getActiveError().getMessage());
  }
}
