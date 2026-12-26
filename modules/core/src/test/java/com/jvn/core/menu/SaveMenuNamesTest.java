package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Path;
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
}
