package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnStoragePaths;
import com.jvn.core.vn.save.VnSaveData;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoadMenuDamagedSaveTest {
  @TempDir Path home;
  private final String oldHome = System.getProperty("user.home");
  private final String oldGame = System.getProperty(VnStoragePaths.GAME_ID_PROPERTY);

  @BeforeEach
  void useTemporaryGameFolder() {
    System.setProperty("user.home", home.toString());
    System.setProperty(VnStoragePaths.GAME_ID_PROPERTY, "demo-game");
  }

  @AfterEach
  void restoreFolder() {
    System.setProperty("user.home", oldHome);
    if (oldGame == null) System.clearProperty(VnStoragePaths.GAME_ID_PROPERTY);
    else System.setProperty(VnStoragePaths.GAME_ID_PROPERTY, oldGame);
  }

  @Test
  void savesThatCannotBeLoadedAreMarkedAndCanBeDeleted() throws Exception {
    VnSaveManager saves = new VnSaveManager();
    assertTrue(saves.isGameScoped());
    writeSaves(saves);
    LoadMenuScene menu = menu(saves);
    assertEquals(Set.of("good", "broken (damaged)", "future (needs a newer version)"),
        Set.copyOf(menu.getDisplayNames()));

    menu.setSelected(menu.getSaves().indexOf("future"));
    menu.loadSelected();
    assertTrue(menu.getDisplayHints().contains("newer version"));
    menu.setSelected(menu.getSaves().indexOf("broken"));
    assertNull(menu.getSelectedTimestamp());
    assertNull(menu.getSelectedPreviewImagePath());
    menu.loadSelected();
    assertTrue(menu.getDisplayHints().contains("damaged"));
    assertTrue(menu.deleteSelected());
    assertEquals(Set.of("good", "future"), Set.copyOf(menu.getSaves()));
  }

  @Test
  void damagedSlotOffersRecoveryOnlyAfterConfirmationAndStaysInTheMenu() throws Exception {
    VnSaveManager saves = new VnSaveManager();
    writeSaves(saves);
    Path file = Path.of(saves.getSaveDirectory(), "good.json");
    String original = Files.readString(file);
    saves.save(saves.load("good"), "good");
    Files.writeString(file, "{broken");
    LoadMenuScene menu = menu(saves);
    menu.setSelected(menu.getSaves().indexOf("good"));
    assertTrue(menu.getDisplayNames().get(menu.getSelected()).contains("backup available"));
    assertTrue(menu.getDisplayHints().contains("restore"));
    menu.activateSelected(name -> false);
    assertEquals("{broken", Files.readString(file));
    menu.activateSelected(name -> name.equals("good"));
    assertEquals(original, Files.readString(file));
    assertEquals("good", menu.getSelectedName());
    assertEquals("demo", menu.getSelectedScenarioId());
    assertTrue(menu.getDisplayHints().contains("Backup restored"));
  }

  @Test
  void unregisteredGameDataIsMarkedIncompatible() throws Exception {
    VnSaveManager saves = new VnSaveManager();
    VnSaveData data = new VnSaveData();
    data.setRpgState(java.net.URI.create("game:chapter"));
    com.jvn.core.vn.save.VnSaveSerializer.writeToFile(data, Path.of(saves.getSaveDirectory(), "chapter.json"));
    assertEquals(java.util.List.of("chapter (incompatible game data)"), menu(saves).getDisplayNames());
  }

  @Test
  void showingASaveDoesNotReadItsFileAgain() throws Exception {
    VnSaveManager saves = new VnSaveManager();
    writeSaves(saves);
    LoadMenuScene menu = menu(saves);
    menu.setSelected(menu.getSaves().indexOf("good"));
    Files.delete(Path.of(saves.getSaveDirectory(), "good.json"));
    assertEquals("demo", menu.getSelectedScenarioId());
  }

  @Test
  void damagedSavesInASharedFolderAreLeftOut() throws Exception {
    VnSaveManager saves = new VnSaveManager(home.resolve("shared").toString());
    writeSaves(saves);
    assertEquals(java.util.List.of("good"), menu(saves).getDisplayNames());
  }

  private static LoadMenuScene menu(VnSaveManager saves) {
    return new LoadMenuScene(
        new Engine(ApplicationConfig.builder().build()), saves, "demo.vns", new VnSettings(), null);
  }

  private static void writeSaves(VnSaveManager saves) throws Exception {
    VnState state = new VnState();
    state.setScenario(new VnScenarioBuilder("demo").build());
    state.setSourceScriptName("demo.vns");
    saves.save(state, "good");
    Path folder = Path.of(saves.getSaveDirectory());
    String good = Files.readString(folder.resolve("good.json"));
    Files.writeString(folder.resolve("broken.json"), good.substring(0, good.length() / 2));
    String future = good.replaceFirst("(\"schemaVersion\"\\s*:\\s*)" + VnSaveData.CURRENT_SCHEMA_VERSION, "$1999");
    Files.writeString(folder.resolve("future.json"), future);
  }
}
