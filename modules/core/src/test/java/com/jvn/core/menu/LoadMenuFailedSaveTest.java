package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoadMenuFailedSaveTest {
  @TempDir Path dir;

  @Test
  void tellsThePlayerWhenASaveCannotBeLoaded() throws Exception {
    VnSaveManager saves = new VnSaveManager(dir.toString());
    VnState state = new VnState();
    state.setScenario(new VnScenarioBuilder("demo").build());
    state.setSourceScriptName("demo.vns");
    saves.save(state, "slot");
    Engine engine = new Engine(ApplicationConfig.builder().build());
    LoadMenuScene menu = new LoadMenuScene(engine, saves, "demo.vns", new VnSettings(), null);
    assertTrue(menu.getSaves().contains("slot"));
    String hints = menu.getDisplayHints();
    try (var files = Files.list(dir)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) Files.writeString(file, "damaged");
    }

    menu.setSelected(menu.getSaves().indexOf("slot"));
    menu.loadSelected();
    assertNotEquals(hints, menu.getDisplayHints());

    menu.moveSelection(1);
    assertEquals(hints, menu.getDisplayHints());
  }
}
