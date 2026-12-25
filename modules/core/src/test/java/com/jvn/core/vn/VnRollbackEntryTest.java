package com.jvn.core.vn;

import com.jvn.core.vn.rollback.VnRollbackEntry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VnRollbackEntryTest {
  @Test
  void applyToRestoresExtendedState() {
    VnScenario scenario = new VnScenarioBuilder("rollback_story")
        .addCharacter("hero", "Hero")
        .addBackground("room", "game/images/bg_room.png")
        .dialogue("Hero", "Line", "hero", "neutral", CharacterPosition.LEFT)
        .end()
        .build();

    VnState state = new VnState();
    state.setScenario(scenario);
    state.setCurrentNodeIndex(1);
    state.setCurrentBackgroundId("room");
    state.setVariable("flag", true);
    state.markNodeAsRead(0);
    state.showCharacter(CharacterPosition.LEFT, "hero", "smile", 20);
    state.pushCallStack(9);
    state.pushCallStack(12);
    state.setCharacterGlobalPositionEnabled("hero", true);
    state.setCharacterDefinedPosition("hero", CharacterPosition.RIGHT);
    state.setSkipMode(true);
    state.setAutoPlayMode(true);
    state.setAutoPlayTimer(777L);
    state.setUiHidden(true);

    VnRollbackEntry entry = VnRollbackEntry.capture(state, "Hero", "Line");

    // Mutate all captured fields.
    state.setCurrentNodeIndex(0);
    state.setCurrentBackgroundId("other");
    state.setVariable("flag", false);
    state.setReadNodes(java.util.Set.of());
    state.clearAllCharacters();
    state.clearCallStack();
    state.setGlobalPositionState(java.util.Set.of(), java.util.Map.of());
    state.setSkipMode(false);
    state.setAutoPlayMode(false);
    state.setAutoPlayTimer(0L);
    state.setUiHidden(false);

    entry.applyTo(state);

    assertEquals(1, state.getCurrentNodeIndex());
    assertEquals("room", state.getCurrentBackgroundId());
    assertEquals(true, state.getVariables().get("flag"));
    assertTrue(state.getReadNodes().contains(0));
    assertEquals("hero", state.getVisibleCharacters().get(CharacterPosition.LEFT).getCharacterId());
    assertEquals(20, state.getVisibleCharacters().get(CharacterPosition.LEFT).getLayerOrder());
    assertEquals(java.util.List.of(9, 12), state.getCallStackSnapshot());
    assertTrue(state.isCharacterGlobalPositionEnabled("hero"));
    assertEquals(CharacterPosition.RIGHT, state.getCharacterDefinedPosition("hero"));
    assertTrue(state.isSkipMode());
    assertTrue(state.isAutoPlayMode());
    assertEquals(777L, state.getAutoPlayTimer());
    assertTrue(state.isUiHidden());
  }

  @Test
  void applyToRestoresDisplaySlots() {
    VnState state = new VnState();
    state.showCharacter(CharacterPosition.CENTER, "body", "neutral", 0, "body");
    state.showCharacter(CharacterPosition.CENTER, "head", "neutral", 10, "head");

    VnRollbackEntry entry = VnRollbackEntry.capture(state, "narrator", "snapshot");
    state.clearAllCharacters();

    entry.applyTo(state);

    assertEquals(2, state.getVisibleCharacters().size());
    CharacterPosition bodySlot = state.getDisplaySlotPosition("body");
    CharacterPosition headSlot = state.getDisplaySlotPosition("head");
    assertTrue(bodySlot != null && headSlot != null);
    assertEquals(CharacterPosition.CENTER, bodySlot.getBasePosition());
    assertEquals(CharacterPosition.CENTER, headSlot.getBasePosition());
    assertEquals("body", state.getVisibleCharacters().get(bodySlot).getCharacterId());
    assertEquals("head", state.getVisibleCharacters().get(headSlot).getCharacterId());
    assertEquals(10, state.getVisibleCharacters().get(headSlot).getLayerOrder());
  }

  @Test
  void rollbackDuringExpressionTransitionRestoresTargetExpressionDeterministically() {
    VnState state = new VnState();
    state.showCharacter(CharacterPosition.CENTER, "lily", "neutral");
    assertTrue(state.setCharacterExpression("lily", "talking", 240));
    assertTrue(state.getExpressionTransition("lily") != null);

    VnRollbackEntry entry = VnRollbackEntry.capture(state, "Lily", "Line");
    state.setCharacterExpression("lily", "neutral", 0);

    entry.applyTo(state);

    assertEquals("talking", state.getCharacterExpression("lily"));
    assertNull(state.getExpressionTransition("lily"));
  }

  @Test
  void eachEntryKeepsTheNodesReadWhenItWasCaptured() {
    VnState state = new VnState();
    state.setReadNodes(java.util.Set.of(1, 2));
    VnRollbackEntry first = VnRollbackEntry.capture(state, null, null);
    state.markNodeAsRead(3);
    state.markNodeAsRead(3);
    VnRollbackEntry second = VnRollbackEntry.capture(state, null, null);

    // Go back and read something else, as a player does by picking another choice.
    first.applyTo(state);
    assertEquals(java.util.Set.of(1, 2), state.getReadNodes());
    state.markNodeAsRead(4);
    VnRollbackEntry other = VnRollbackEntry.capture(state, null, null);

    assertEquals(java.util.Set.of(1, 2), first.getReadNodes());
    assertEquals(java.util.Set.of(1, 2, 3), second.getReadNodes());
    assertEquals(java.util.Set.of(1, 2, 4), other.getReadNodes());

    second.applyTo(state);
    assertEquals(java.util.Set.of(1, 2, 3), state.getReadNodes());
    assertTrue(state.isNodeRead(3));
    org.junit.jupiter.api.Assertions.assertFalse(state.isNodeRead(4));
  }

  @Test
  void entriesShareTheReadNodesInsteadOfCopyingThem() {
    VnState state = new VnState();
    for (int i = 0; i < 50; i++) state.markNodeAsRead(i);
    var chain = state.getReadNodeChain();
    VnRollbackEntry entry = VnRollbackEntry.capture(state, null, null);
    state.markNodeAsRead(50);

    entry.applyTo(state);

    org.junit.jupiter.api.Assertions.assertSame(chain, state.getReadNodeChain());
  }

  @Test
  void builtEntriesKeepTheGivenReadNodes() {
    assertEquals(java.util.Set.of(5, 6),
        VnRollbackEntry.builder().readNodes(java.util.Set.of(5, 6)).build().getReadNodes());
    assertTrue(VnRollbackEntry.builder().readNodes(null).build().getReadNodes().isEmpty());
    assertTrue(VnRollbackEntry.builder().build().getReadNodes().isEmpty());
  }

  @Test
  void charactersFadingOutAreNotRestoredByRollbackOrSaves() throws Exception {
    VnState state = new VnState();
    state.setScenario(threeLines());
    state.showCharacter(CharacterPosition.LEFT, "hero", "neutral");
    state.showCharacter(CharacterPosition.RIGHT, "friend", "neutral");
    state.hideCharacterAnimated(CharacterPosition.LEFT);

    VnRollbackEntry entry = VnRollbackEntry.capture(state, null, null);
    var saves = new com.jvn.core.vn.save.VnSaveManager(java.nio.file.Files.createTempDirectory("vn_fade").toString());
    saves.save(state, "fading");

    entry.applyTo(state);
    assertEquals(java.util.Set.of(CharacterPosition.RIGHT), state.getVisibleCharacters().keySet());
    assertEquals(1, saves.load("fading").getVisibleCharacters().size());
  }

  @Test
  void eachRollbackGoesOneLineBackAndEachRollforwardOneLineOn() {
    VnScene scene = new VnScene(threeLines());
    scene.onEnter();
    assertEquals(false, scene.canRollback());
    assertEquals(false, scene.rollback());
    next(scene);
    next(scene);
    assertEquals("Three", line(scene));

    assertTrue(scene.rollback());
    assertEquals("Two", line(scene));
    assertTrue(scene.rollback());
    assertEquals("One", line(scene));
    assertEquals(false, scene.rollback());

    assertTrue(scene.rollforward());
    assertEquals("Two", line(scene));
    assertTrue(scene.rollforward());
    assertEquals("Three", line(scene));
    assertEquals(false, scene.rollforward());
    assertTrue(scene.rollback());
    assertEquals("Two", line(scene));
    next(scene);
    assertEquals("Three", line(scene));
  }

  @Test
  void rollbackTurnsSkipOffAndLeavesAutoPlayAlone() {
    VnScene scene = new VnScene(threeLines());
    scene.getState().setSkipMode(true);
    scene.onEnter();
    next(scene);
    scene.getState().setSkipMode(false);
    scene.getState().setAutoPlayMode(true);

    assertTrue(scene.rollback());
    assertEquals(false, scene.getState().isSkipMode());
    assertTrue(scene.getState().isAutoPlayMode());
  }

  private static VnScenario threeLines() {
    return new VnScenarioBuilder("three").dialogue("", "One").dialogue("", "Two").dialogue("", "Three").end().build();
  }

  private static String line(VnScene scene) {
    return scene.getState().getCurrentNode().getDialogue().getText();
  }

  private static void next(VnScene scene) {
    int before = scene.getState().getCurrentNodeIndex();
    for (int i = 0; i < 5 && scene.getState().getCurrentNodeIndex() == before; i++) scene.advance();
  }
}
