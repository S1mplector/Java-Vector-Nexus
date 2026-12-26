package com.jvn.core.vn;

import com.jvn.core.vn.save.VnSaveManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class VnSceneQuickSaveLoadTest {
  @Test
  public void quickSaveLoadRestoresState() throws Exception {
    // Build scenario
    VnScenario scenario = new VnScenarioBuilder("qs_story")
        .addBackground("room", "game/images/bg_room.png")
        .dialogue("", "Line 1")
        .dialogue("", "Line 2")
        .end()
        .build();

    VnScene scene = new VnScene(scenario);

    // Use temp dir for quick save
    Path tmp = Files.createTempDirectory("vn_quick_test");
    VnSaveManager mgr = new VnSaveManager(tmp.toString());
    VnQuickSaveManager qsm = new VnQuickSaveManager(mgr);
    scene.setQuickSaveManager(qsm);

    // Advance once and set some flags
    scene.advance(); // go to Line 2
    scene.getState().setSkipMode(true);
    scene.getState().setUiHidden(true);

    assertTrue(scene.quickSave());

    // Change state
    scene.getState().setSkipMode(false);
    scene.getState().setUiHidden(false);
    scene.getState().setCurrentBackgroundId("room");
    scene.getState().setVariable("x", 42);

    assertTrue(scene.quickLoad());

    // Verify restored
    assertTrue(scene.getState().isSkipMode());
    assertTrue(scene.getState().isUiHidden());
    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }

  @Test
  public void quickAndAutosavesOfAnotherUntitledScriptAreRefused() throws Exception {
    VnQuickSaveManager saves = new VnQuickSaveManager(
        new VnSaveManager(Files.createTempDirectory("vn_quick_untitled").toString()));
    VnScene first = untitledScene("story/first.vns", saves);
    first.advance();
    assertTrue(first.quickSave());
    assertTrue(first.autoSave());

    VnScene second = untitledScene("story/second.vns", saves);
    assertFalse(second.quickLoad());
    assertFalse(second.autoLoadLatest());
    assertEquals(0, second.getState().getCurrentNodeIndex());

    VnScene firstAgain = untitledScene("story/first.vns", saves);
    assertTrue(firstAgain.quickLoad());
    assertEquals(1, firstAgain.getState().getCurrentNodeIndex());
  }

  @Test
  void quickAndAutosavesOfAnotherStoryAreRefused(@TempDir Path dir) {
    var saves = new VnQuickSaveManager(new VnSaveManager(dir.toString()));
    VnScene first = namedStory("first", saves);
    first.advance();
    assertTrue(first.quickSave());
    assertTrue(first.autoSave());

    VnScene second = namedStory("second", saves);
    assertFalse(second.quickLoad());
    assertFalse(second.autoLoadLatest());
    assertEquals(0, second.getState().getCurrentNodeIndex());
    assertTrue(namedStory("first", saves).quickLoad());
  }

  private static VnScene namedStory(String id, VnQuickSaveManager saves) {
    VnScene scene = new VnScene(new VnScenarioBuilder(id)
        .dialogue("", "Line 1").dialogue("", "Line 2").end().build());
    scene.setQuickSaveManager(saves);
    return scene;
  }

  private static VnScene untitledScene(String script, VnQuickSaveManager saves) {
    VnScene scene = new VnScene(new VnScenarioBuilder(VnScenario.UNTITLED_ID)
        .dialogue("", "Line 1").dialogue("", "Line 2").end().build());
    scene.getState().setSourceScriptName(script);
    scene.setQuickSaveManager(saves);
    return scene;
  }

  @Test
  void loadingStartsFreshHistoryOnlyAfterSuccess(@TempDir Path dir) {
    for (boolean autosave : new boolean[]{false, true}) {
      var scene = new VnScene(new VnScenarioBuilder("history")
          .dialogue("N", "A").dialogue("N", "B").dialogue("N", "C").end().build());
      var saves = new VnSaveManager(dir.resolve(autosave ? "auto" : "quick").toString());
      scene.setQuickSaveManager(new VnQuickSaveManager(saves));
      scene.onEnter();
      assertTrue(autosave ? scene.autoSave() : scene.quickSave());
      scene.advance();
      scene.advance();
      assertEquals(2, scene.getState().getCurrentNodeIndex());
      assertFalse(autosave ? scene.quickLoad() : scene.autoLoadLatest());
      assertTrue(scene.canRollback());
      assertEquals(3, scene.getState().getHistory().size());
      assertTrue(autosave ? scene.autoLoadLatest() : scene.quickLoad());
      assertEquals("A", text(scene));
      assertEquals(1, scene.getState().getHistory().size());
      assertFalse(scene.rollback());
      assertFalse(scene.rollforward());
      scene.advance();
      assertTrue(scene.rollback());
      assertEquals("A", text(scene));
    }
  }

  @Test
  void unknownSourceCannotMatchANamedUntitledScript(@TempDir Path dir) {
    var saves = new VnQuickSaveManager(new VnSaveManager(dir.toString()));
    var anonymous = untitledScene(null, saves);
    assertTrue(anonymous.quickSave());
    assertTrue(anonymous.quickLoad());
    var named = untitledScene("chapter.vns", saves);
    assertFalse(named.quickLoad());
    assertTrue(named.quickSave());
    assertFalse(anonymous.quickLoad());
    assertTrue(untitledScene("scripts/chapter.vns", saves).quickLoad());
  }

  @Test
  public void quickLoadCommandStopsAtTheSavedLine() throws Exception {
    VnScene scene = new VnScene(new VnScenarioBuilder("qs_command")
        .dialogue("", "Saved").dialogue("", "Later").external("save", "quickload").dialogue("", "After").end().build());
    scene.setInterop(new DefaultVnInterop());
    scene.setQuickSaveManager(new VnQuickSaveManager(
        new VnSaveManager(Files.createTempDirectory("vn_quick_command").toString())));
    scene.onEnter();
    assertTrue(scene.quickSave());
    for (int i = 0; i < 5 && !"Later".equals(text(scene)); i++) scene.advance();
    assertEquals("Later", text(scene));

    scene.advance();
    if ("Later".equals(text(scene))) scene.advance();
    assertEquals("Saved", text(scene));
  }

  private static String text(VnScene scene) {
    return scene.getState().getCurrentNode().getDialogue().getText();
  }

  @Test
  void saveAutoCommandKeepsThePlayersQuickSave(@TempDir Path dir) {
    VnScene scene = new VnScene(new VnScenarioBuilder("checkpoint")
        .dialogue("", "First").dialogue("", "Second").end().build());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(dir.toString())));
    scene.onEnter();
    assertTrue(scene.quickSave());
    scene.advance();

    new DefaultVnInterop().handle(new VnExternalCommand("save", "auto"), scene);

    assertTrue(scene.autoLoadLatest());
    assertEquals("Second", text(scene));
    assertTrue(scene.quickLoad());
    assertEquals("First", text(scene));
  }
}
