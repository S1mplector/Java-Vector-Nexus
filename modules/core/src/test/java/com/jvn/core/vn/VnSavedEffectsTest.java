package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.rollback.VnRollbackEntry;
import com.jvn.core.vn.save.VnSaveData;
import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.core.vn.save.VnSaveSerializer;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.core.vn.ui.VnOverlayScreenSpec;
import com.jvn.core.vn.ui.VnReactiveOverlayScreenSpec;
import com.jvn.core.vn.ui.VnReactiveScreenSpec;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VnSavedEffectsTest {
  private static final String STAGE = """
      [group hero party]
      [screen show status title=Status buttons=Close|hide|status]
      [screen show alert title=Alert timer=2000]
      [particles rain duration=3000]
      Narrator: One.
      [screen clear]
      [group hero none]
      [screen show other title=Other]
      [group rival party]
      Narrator: Two.
      """;

  @TempDir Path saves;

  @Test
  void quickLoadRebuildsTheStackAndRemainingTimersWithoutReplayingCommands() throws Exception {
    VnScene scene = start(STAGE);
    scene.update(400);
    assertTrue(scene.quickSave());
    scene.advance();
    assertTrue(scene.getState().hasOverlayScreen("other"));
    addTransientEffects(scene.getState());

    assertTrue(scene.quickLoad());
    VnState state = scene.getState();
    assertStage(state, 1600);
    assertEquals(2600, state.getActiveParticleRemainingMs());
    assertEquals("Close", state.getOverlayScreens().get(0).getButtons().get(0).label());
    assertNoTransientEffects(state);
    scene.update(1600);
    assertEquals("status", state.getTopOverlayScreen().getId());
    assertFalse(Files.readString(saves.resolve("_quicksave.json")).contains("Close|hide"));
  }

  @Test
  void repeatedSaveLoadAndRollbackDoesNotDuplicateOrAgeTheSnapshots() throws Exception {
    VnScene scene = start(STAGE);
    for (int i = 0; i < 100; i++) {
      assertTrue(scene.quickSave());
      scene.update(1300);
      scene.advance();
      addTransientEffects(scene.getState());
      assertTrue(scene.rollback());
      assertStage(scene.getState(), 2000);
      assertNoTransientEffects(scene.getState());
      scene.update(350);
      assertTrue(scene.rollforward());
      assertTrue(scene.getState().hasOverlayScreen("other"));
      assertEquals(Map.of("rival", "party"), scene.getState().getDynamicGroups());
      assertNoTransientEffects(scene.getState());
      assertTrue(scene.quickLoad());
      assertStage(scene.getState(), 2000);
      assertEquals(1, scene.getState().getRollbackStack().size());
      assertFalse(scene.canRollback());
    }
  }

  @Test
  void screenCallKeepsItsCountdownAndUnblocksAfterBothLoadAndRollforward() throws Exception {
    String script = """
        Narrator: Before.
        [screen call prompt timer=2000 timertarget=yes returnkey=answer]
        Narrator: After.
        """;
    VnScene scene = start(script);
    scene.advance();
    scene.update(750);
    assertTrue(scene.quickSave());
    assertTrue(scene.rollback());
    assertFalse(scene.getState().hasOverlayScreens());
    assertTrue(scene.rollforward());
    assertPromptReturns(scene);

    VnScene loaded = start(script);
    assertTrue(loaded.quickLoad());
    assertPromptReturns(loaded);
  }

  private static void assertPromptReturns(VnScene scene) {
    VnState state = scene.getState();
    assertEquals(1250, state.getTopOverlayScreen().getTimerRemainingMs());
    scene.update(1249);
    assertEquals(VnNodeType.EXTERNAL, state.getCurrentNode().getType());
    scene.update(1);
    assertEquals("yes", state.getVariable("answer"));
    assertFalse(state.hasOverlayScreens());
    assertEquals("After.", state.getCurrentNode().getDialogue().getText());
  }

  @Test
  void transitionResumesAtItsDestinationOnLoadAndRollforward() throws Exception {
    String script = """
        Narrator: Before.
        [transition fade 10000 bg=park]
        Narrator: After.
        """;
    VnScene scene = start(script);
    scene.advance();
    assertNotNull(scene.getState().getActiveTransition());
    assertTrue(scene.quickSave());
    assertTrue(scene.rollback());
    assertNoTransientEffects(scene.getState());
    assertTrue(scene.rollforward());
    assertNoTransientEffects(scene.getState());
    assertEquals("park", scene.getState().getCurrentBackgroundId());
    assertEquals("After.", scene.getState().getCurrentNode().getDialogue().getText());
    assertTrue(scene.quickLoad());
    assertNoTransientEffects(scene.getState());
    assertEquals("park", scene.getState().getCurrentBackgroundId());
    assertEquals("After.", scene.getState().getCurrentNode().getDialogue().getText());
  }

  @Test
  void reactiveRollbackRebindsTheDefinitionAndCopiesEachCountdown() {
    VnState source = new VnState();
    source.setVariable("score", 7);
    VnReactiveScreenSpec hud = new VnReactiveScreenSpec("hud", "Score", "${score}", "",
        0, 0, 1, 1, false, false, true, false, 500, "hide", "", "", List.of());
    source.showOverlayScreen(new VnReactiveOverlayScreenSpec(hud, source, false));
    source.updateOverlayScreens(100);
    VnRollbackEntry entry = VnRollbackEntry.capture(source, null, null);
    source.updateOverlayScreens(400);
    source.setVariable("score", 5);

    VnState destination = new VnState();
    entry.applyTo(destination);
    destination.setVariable("score", 12);
    assertEquals("12", destination.getTopOverlayScreen().getText());
    destination.updateOverlayScreens(250);
    entry.applyTo(destination);
    assertEquals("7", destination.getTopOverlayScreen().getText());
    assertEquals(400, destination.getTopOverlayScreen().getTimerRemainingMs());
  }

  @Test
  void olderSavesClearUnrecordedEffectsAndPreserveTheOriginalFile() throws Exception {
    VnScene scene = start(STAGE);
    assertTrue(scene.quickSave());
    Path slot = saves.resolve("_quicksave.json");
    VnSaveData old = scene.getQuickSaveManager().quickLoad();
    old.setSchemaVersion(11);
    String legacy = VnSaveSerializer.toJson(old);
    Files.writeString(slot, legacy);
    addTransientEffects(scene.getState());

    assertTrue(scene.quickLoad());
    assertNoTransientEffects(scene.getState());
    assertTrue(scene.getState().getDynamicGroups().isEmpty());
    assertFalse(scene.getState().hasOverlayScreens());
    assertNotNull(scene.getState().getActiveParticleCommand());
    assertEquals(legacy, Files.readString(saves.resolve("_quicksave.json.pre-migration")));
  }

  @Test
  void changedOrMissingScreenCommandsAreIgnored() throws Exception {
    VnScene scene = start(STAGE);
    assertTrue(scene.quickSave());
    VnSaveData data = scene.getQuickSaveManager().quickLoad();
    data.setOverlayScreens(List.of(
        new VnSaveData.OverlayRef("status", 0, 0),
        new VnSaveData.OverlayRef("missing", 1, 0),
        new VnSaveData.OverlayRef("outside", Integer.MAX_VALUE, 0)));
    new VnSaveManager(saves.toString()).applyToState(data, scene.getState());
    assertFalse(scene.getState().hasOverlayScreens());
  }

  private static void assertStage(VnState state, long remainingMs) {
    assertEquals(Map.of("hero", "party"), state.getDynamicGroups());
    assertEquals(List.of("status", "alert"), state.getOverlayScreens().stream().map(VnOverlayScreenSpec::getId).toList());
    assertEquals(remainingMs, state.getTopOverlayScreen().getTimerRemainingMs());
  }

  private static void addTransientEffects(VnState state) {
    state.setCurrentBackgroundId("other");
    state.setActiveTransition(VnTransition.builder(VnTransition.TransitionType.FADE).build());
    state.triggerFlash(1, 1, 1, 1, 2500);
    state.triggerScreenShake(5, 2000);
  }

  private static void assertNoTransientEffects(VnState state) {
    assertNull(state.getActiveTransition());
    assertNull(state.getPreviousBackgroundIdDuringTransition());
    assertEquals(0f, state.getFlashAlpha());
    assertEquals(0f, state.getScreenShakeMagnitude());
  }

  private VnScene start(String script) throws Exception {
    VnScene scene = new VnScene(new VnScriptParser().parseFromString(
        "@scenario saved_effects\n@label start\n" + script + "\n[end]\n"));
    scene.setInterop(new DefaultVnInterop());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    return scene;
  }
}
