package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jvn.core.vn.save.VnSaveManager;

class VnScenePlaybackRegressionTest {
  private static final int FRAMES_PAST_BLOCK = 100;

  @Test
  void clickingPastWaitDoesNotSkipTheNextLine() {
    VnScene scene = enter(waitScenario());
    finishLine(scene);
    assertEquals(VnNodeType.WAIT, scene.getState().getCurrentNode().getType());

    scene.advanceFromClick();
    assertEquals(2, scene.getState().getCurrentNodeIndex());
    runFrames(scene);

    assertEquals(2, scene.getState().getCurrentNodeIndex());
    assertTrue(scene.getState().getTextRevealProgress() > 0, "text should reveal without the old wait");
  }

  @Test
  void rollforwardResumesOnlyTheRemainingWait() {
    VnScene scene = enter(waitScenario());
    finishLine(scene);
    scene.update(400);
    assertTrue(scene.rollback());
    assertTrue(scene.rollforward());
    assertEquals("One", scene.getState().getRetainedDialogue().getText());
    scene.update(599);
    assertEquals(1, scene.getState().getCurrentNodeIndex());
    scene.update(1);
    assertEquals(2, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void unattendedWaitStillAdvancesOnItsOwn() {
    VnScene scene = enter(waitScenario());
    finishLine(scene);

    runFrames(scene);

    assertEquals(2, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void clickingPastTransitionDoesNotSkipTheNextLine() {
    VnScenario scenario = VnScenario.builder("transition")
        .addNode(VnNode.builder(VnNodeType.TRANSITION)
            .transition(VnTransition.builder(VnTransition.TransitionType.FADE).durationMs(1000).build()).build())
        .addNode(line("First"))
        .addNode(line("Second"))
        .addNode(VnNode.builder(VnNodeType.END).build())
        .build();
    VnScene scene = enter(scenario);

    scene.advanceFromClick();
    assertEquals(1, scene.getState().getCurrentNodeIndex());
    runFrames(scene);

    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void leavingAnInteropBlockDiscardsItsCondition() {
    VnScenario scenario = VnScenario.builder("interop")
        .addNode(VnNode.builder(VnNodeType.EXTERNAL).external(new VnExternalCommand("test", "")).build())
        .addNode(line("First"))
        .addNode(line("Second"))
        .addNode(VnNode.builder(VnNodeType.END).build())
        .build();
    boolean[] completed = {false};
    VnScene scene = new VnScene(scenario);
    scene.setInterop((command, target) -> {
      target.beginInteropBlock(() -> completed[0]);
      return VnInteropResult.block();
    });
    scene.onEnter();

    scene.advanceFromClick();
    completed[0] = true;
    runFrames(scene);

    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void quickLoadDuringWaitStaysOnTheLoadedLine(@TempDir Path saves) {
    VnScene scene = new VnScene(waitScenario());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    assertTrue(scene.quickSave());
    finishLine(scene);

    assertTrue(scene.quickLoad());
    runFrames(scene);

    assertEquals(0, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void autosaveLoadDuringWaitStaysOnTheLoadedLine(@TempDir Path saves) {
    VnScene scene = new VnScene(waitScenario());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    assertTrue(scene.autoSave());
    finishLine(scene);

    assertTrue(scene.autoLoadLatest());
    runFrames(scene);

    assertEquals(0, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void skipModeStopsAtUnreadTextWhenUnreadSkippingIsOff() {
    VnScene scene = enter(waitScenario());
    scene.getState().getSettings().setSkipUnreadText(false);
    scene.getState().setSkipMode(true);

    runFrames(scene);

    assertEquals(0, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void skipModePassesReadTextAndStopsAtTheFirstUnreadLine() {
    VnScenario scenario = new VnScenarioBuilder("skip")
        .dialogue("N", "One").dialogue("N", "Two").dialogue("N", "Three").end().build();
    VnScene scene = new VnScene(scenario);
    scene.getState().markNodeAsRead(0);
    scene.getState().markNodeAsRead(1);
    scene.getState().getSettings().setSkipUnreadText(false);
    scene.getState().setSkipMode(true);
    scene.onEnter();

    runFrames(scene);

    assertEquals(2, scene.getState().getCurrentNodeIndex());
  }

  @Test
  void skipModePassesUnreadTextWhenUnreadSkippingIsOn() {
    VnScene scene = enter(waitScenario());
    scene.getState().getSettings().setSkipUnreadText(true);
    scene.getState().setSkipMode(true);

    scene.update(16);

    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  private static VnScenario waitScenario() {
    return new VnScenarioBuilder("wait")
        .dialogue("N", "One").waitMs(1000).dialogue("N", "Two").dialogue("N", "Three").end().build();
  }

  private static VnNode line(String text) {
    return VnNode.builder(VnNodeType.DIALOGUE)
        .dialogue(DialogueLine.builder().speakerName("N").text(text).build()).build();
  }

  @Test
  void lockedChoicesCannotBeSelected() {
    VnScenario scenario = new VnScenarioBuilder("choices")
        .choice(
            Choice.builder().text("Off").targetLabel("off").enabled(false).build(),
            Choice.builder().text("Needs key").targetLabel("off").condition("has_key").build(),
            Choice.builder().text("Open").targetLabel("open").build())
        .label("off").dialogue("", "Locked").end()
        .label("open").dialogue("", "Opened").end()
        .build();
    VnScene scene = enter(scenario);
    scene.getState().setVariable("has_key", false);

    scene.selectChoice(0);
    scene.selectChoice(1);
    assertEquals(VnNodeType.CHOICE, scene.getState().getCurrentNode().getType());

    scene.selectChoice(2);
    assertEquals("Opened", scene.getState().getCurrentNode().getDialogue().getText());
  }

  @Test
  void autoPlayWaitsForItsDelayBeforeTheNextLine() {
    VnScene scene = enter(new VnScenarioBuilder("auto")
        .dialogue("", "One").dialogue("", "Two").end().build());
    scene.getState().getSettings().setAutoPlayDelay(500);
    scene.getState().setAutoPlayMode(true);
    scene.getState().setTextRevealProgress(Integer.MAX_VALUE);

    scene.update(250);
    scene.update(249);
    assertEquals("One", scene.getState().getCurrentNode().getDialogue().getText());

    scene.update(1);
    assertEquals("Two", scene.getState().getCurrentNode().getDialogue().getText());
  }

  private static VnScene enter(VnScenario scenario) {
    VnScene scene = new VnScene(scenario);
    scene.onEnter();
    return scene;
  }

  private static void finishLine(VnScene scene) {
    scene.getState().setTextRevealProgress(Integer.MAX_VALUE);
    scene.advance();
  }

  private static void runFrames(VnScene scene) {
    for (int i = 0; i < FRAMES_PAST_BLOCK; i++) scene.update(16);
  }
}
