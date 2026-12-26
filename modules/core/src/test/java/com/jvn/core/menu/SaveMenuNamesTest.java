package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene.SceneManager;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveMenuNamesTest {
  @Test
  void newSavesMadeInTheSameSecondAreAllKept(@TempDir Path dir) {
    VnSaveManager saves = new VnSaveManager(dir.toString());
    VnScene story = new VnScene(new VnScenarioBuilder("demo").dialogue("", "Line").end().build());
    for (int i = 0; i < 4; i++) {
      SaveMenuScene menu = new SaveMenuScene(null, saves, story);
      menu.saveNew(menu.generateSaveName());
    }

    assertEquals(4, saves.listSaves().size());
  }

  @Test
  void savesChangedInTheLoadMenuAreUpdatedWhenThePlayerReturns(@TempDir Path dir) throws Exception {
    VnSaveManager saves = new VnSaveManager(dir.toString());
    VnScene story = new VnScene(new VnScenarioBuilder("demo").dialogue("", "Line").end().build());
    story.getState().setSourceScriptName("demo.vns");
    for (String name : List.of("a", "b", "c")) {
      saves.save(story.getState(), name);
      Thread.sleep(5);
    }
    SaveMenuScene menu = new SaveMenuScene(null, saves, story, "demo.vns");
    assertEquals(List.of("c", "b", "a"), menu.getSaves());
    menu.setSelected(3);

    SceneManager scenes = new SceneManager();
    scenes.push(menu);
    LoadMenuScene load = new LoadMenuScene(null, saves, "demo.vns", null, null);
    scenes.push(load);
    load.setSelected(load.getSaves().indexOf("c"));
    assertTrue(load.deleteSelected());
    scenes.pop();

    assertEquals(List.of("b", "a"), menu.getSaves());
    assertEquals("a", menu.getSelectedName());
    assertEquals(saves.load("a").getSaveTimestamp(), menu.getSelectedTimestamp());

    saves.deleteSave("a");
    menu.onResume();
    assertEquals("b", menu.getSelectedName());

    menu.setSelected(0);
    menu.onResume();
    assertTrue(menu.isNewItemSelected());
  }

  @Test
  void theTimeOfTheSelectedSaveIsReadOnlyWhenTheListIsRefreshed(@TempDir Path dir) throws Exception {
    VnSaveManager saves = new VnSaveManager(dir.toString());
    VnScene story = new VnScene(new VnScenarioBuilder("demo").dialogue("", "Line").end().build());
    SaveMenuScene menu = new SaveMenuScene(null, saves, story);
    assertNull(menu.getSelectedTimestamp());
    menu.saveNew("slot");
    menu.setSelected(1);
    long first = saves.load("slot").getSaveTimestamp();
    assertEquals(first, menu.getSelectedTimestamp());

    menu.renameSelected("renamed");
    assertEquals("renamed", menu.getSelectedName());
    assertEquals(saves.load("renamed").getSaveTimestamp(), menu.getSelectedTimestamp());

    assertTrue(saves.deleteSave("renamed"));
    assertNotNull(menu.getSelectedTimestamp());
    menu.refresh();
    assertNull(menu.getSelectedTimestamp());
  }
}
