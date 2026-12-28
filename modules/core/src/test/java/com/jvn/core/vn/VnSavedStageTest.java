package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.core.vn.script.VnScriptParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that saving, loading and rolling back keep who is on stage, with which expression, and the game's own data. */
class VnSavedStageTest {
  private static final String MOVE = """
      [char hero global on]
      [show hero left neutral]
      [move hero right happy 1000]
      Narrator: One.
      Narrator: Two.
      """;

  @TempDir Path saves;

  @Test
  @DisplayName("Bug 1: a save made during a move keeps the new expression")
  void saveDuringAMoveKeepsTheNewExpression() throws Exception {
    VnScene scene = start(MOVE);
    run(scene, 200);
    assertTrue(scene.quickSave());

    VnScene loaded = start(MOVE);
    assertTrue(loaded.quickLoad());
    run(loaded, 3000);

    assertEquals("happy", loaded.getState().getCharacterExpression("hero"));
  }

  @Test
  @DisplayName("Bug 1: rolling back to the line after a move keeps the new expression")
  void rollbackToTheLineAfterAMoveKeepsTheNewExpression() throws Exception {
    VnScene scene = start(MOVE);
    run(scene, 3000);
    assertEquals("happy", scene.getState().getCharacterExpression("hero"));
    scene.advance();

    assertTrue(scene.rollback());
    run(scene, 3000);

    assertEquals("happy", scene.getState().getCharacterExpression("hero"));
  }

  @Test
  @DisplayName("Bug 1: a second move right after the first keeps the new expression")
  void secondMoveKeepsTheExpressionOfTheFirst() throws Exception {
    VnScene scene = start("""
        [char hero global on]
        [show hero left neutral]
        [move hero right happy 500]
        [move hero left 500]
        Narrator: One.
        """);
    run(scene, 4000);

    assertEquals("happy", scene.getState().getCharacterExpression("hero"));
  }

  @Test
  @DisplayName("Bug 2: a character whose place was taken is still there after a load")
  void displacedCharacterIsThereAfterALoad() throws Exception {
    VnScene scene = start("Narrator: One.");
    displaceHeroAndShowBob(scene.getState());
    assertEquals(List.of("bob", "hero"), onStage(scene.getState()));
    assertTrue(scene.quickSave());

    VnScene loaded = start("Narrator: One.");
    assertTrue(loaded.quickLoad());

    assertHeroIsDisplaced(loaded.getState());
  }

  @Test
  @DisplayName("Bug 2: a character whose place was taken is still there after rolling back")
  void displacedCharacterIsThereAfterRollingBack() throws Exception {
    VnScene scene = start("Narrator: One.\nNarrator: Two.\nNarrator: Three.");
    displaceHeroAndShowBob(scene.getState());
    scene.advance();
    scene.advance();

    assertTrue(scene.rollback());

    assertHeroIsDisplaced(scene.getState());
  }

  @Test
  @DisplayName("Bug 3: a save that would lose the game's own data is refused and the old one is kept")
  void saveThatWouldLoseGameDataIsRefused() throws Exception {
    VnScene scene = start("Narrator: One.");
    assertTrue(scene.quickSave());
    Path file = saves.resolve("_quicksave.json");
    String before = Files.readString(file);

    Map<String, Object> gameData = new HashMap<>(Map.of("gold", 5));
    gameData.put("window", new Object()); // Java can't write this object to a file.
    for (Object unsavable : new Object[] {gameData, new Object()}) {
      scene.getState().setRpgState(unsavable);
      assertFalse(scene.quickSave(), "The save was reported as successful, but the game's data is not in it");
      assertEquals(before, Files.readString(file));
    }
  }

  /** A timeline moves the hero away from the center, and then Bob takes that place. */
  private static void displaceHeroAndShowBob(VnState state) {
    state.showCharacter(CharacterPosition.CENTER, "hero", "happy", 7);
    state.recordTimelineDisplacement("hero", 300, 0, true, false);
    state.showCharacter(CharacterPosition.CENTER, "bob", "neutral");
  }

  private static void assertHeroIsDisplaced(VnState state) {
    assertEquals(List.of("bob", "hero"), onStage(state));
    VnState.DetachedCharacterSlot hero = state.getDetachedCharacter("hero");
    assertEquals("happy", hero.getSlot().getExpression());
    assertEquals(7, hero.getSlot().getLayerOrder());
    assertEquals(CharacterPosition.CENTER, hero.getBasePosition());
    assertEquals(300, state.getTimelineDisplacement("hero").getX());
  }

  private static List<String> onStage(VnState state) {
    TreeSet<String> ids = new TreeSet<>();
    state.getVisibleCharacters().values().forEach(slot -> ids.add(slot.getCharacterId()));
    state.getDetachedCharacters().values().forEach(detached -> ids.add(detached.getSlot().getCharacterId()));
    return List.copyOf(ids);
  }

  private VnScene start(String commands) throws Exception {
    VnScene scene = new VnScene(new VnScriptParser().parseFromString("""
        @scenario saved_stage
        @character hero "Hero"
        @charimg hero neutral neutral.png
        @charimg hero happy happy.png
        @character bob "Bob"
        @charimg bob neutral bob.png
        @label start
        """ + commands + "\n[end]\n"));
    scene.setInterop(new DefaultVnInterop());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    return scene;
  }

  private static void run(VnScene scene, int milliseconds) {
    for (int time = 0; time < milliseconds; time += 16) scene.update(16);
  }
}
