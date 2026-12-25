package com.jvn.core.vn;

import com.jvn.core.vn.save.VnSaveManager;
import org.junit.jupiter.api.Test;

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

  private static VnScene untitledScene(String script, VnQuickSaveManager saves) {
    VnScene scene = new VnScene(new VnScenarioBuilder(VnScenario.UNTITLED_ID)
        .dialogue("", "Line 1").dialogue("", "Line 2").end().build());
    scene.getState().setSourceScriptName(script);
    scene.setQuickSaveManager(saves);
    return scene;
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
}
