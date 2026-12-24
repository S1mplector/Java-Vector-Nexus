package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;

class VnSaveManagerSlotSafetyTest {
  @TempDir Path saves;
  private VnSaveManager manager;

  @BeforeEach
  void createManager() {
    manager = new VnSaveManager(saves.toString());
  }

  @Test
  void autosaveRecoversFromACorruptSlotAndKeepsItsContents() throws Exception {
    for (int i = 0; i < 3; i++) manager.autosave(state("old"));
    Files.writeString(slot("_autosave_1"), "{broken");

    assertEquals("_autosave_1", manager.autosave(state("new")));

    assertEquals("new", manager.load("_autosave_1").getVariables().get("marker"));
    assertEquals("{broken", Files.readString(saves.resolve("_autosave_1.json.corrupt")));
    assertEquals(3, manager.listAutoSaves().size());
    for (int i = 0; i < 4; i++) manager.autosave(state("later"));
  }

  @Test
  void autosaveToAnExplicitCorruptSlotRecovers() throws Exception {
    Files.writeString(slot("_autosave_0"), "{broken");

    manager.autosave(state("new"), 0);

    assertEquals("new", manager.load("_autosave_0").getVariables().get("marker"));
  }

  @Test
  void autosaveSkipsSlotsFromANewerEngine() throws Exception {
    for (int i = 0; i < 3; i++) manager.autosave(state("old"));
    String newer = newerSchema(Files.readString(slot("_autosave_0")));
    Files.writeString(slot("_autosave_0"), newer);

    for (int i = 0; i < 4; i++) assertFalse("_autosave_0".equals(manager.autosave(state("new"))));

    assertEquals(newer, Files.readString(slot("_autosave_0")));
  }

  @Test
  void autosaveFailsWithoutTouchingSlotsWhenAllAreNewer() throws Exception {
    for (int i = 0; i < 3; i++) {
      manager.autosave(state("old"), i);
      Files.writeString(slot("_autosave_" + i), newerSchema(Files.readString(slot("_autosave_" + i))));
    }
    String before = Files.readString(slot("_autosave_0"));

    assertThrows(IOException.class, () -> manager.autosave(state("new")));

    assertEquals(before, Files.readString(slot("_autosave_0")));
  }

  @Test
  void manualSaveStillRefusesToReplaceAnUnreadableSlot() throws Exception {
    Files.writeString(slot("manual"), "{broken");

    assertThrows(IOException.class, () -> manager.save(state("new"), "manual"));

    assertEquals("{broken", Files.readString(slot("manual")));
  }

  @Test
  void renameRefusesToReplaceAnotherSave() throws Exception {
    manager.save(state("first"), "A");
    manager.save(state("second"), "B");

    assertFalse(manager.renameSave("A", "B"));

    assertEquals("first", manager.load("A").getVariables().get("marker"));
    assertEquals("second", manager.load("B").getVariables().get("marker"));
  }

  @Test
  void renameRefusesToHideALegacySave() throws Exception {
    manager.save(state("first"), "A");
    Files.writeString(saves.resolve("old.sav"), "legacy");

    assertFalse(manager.renameSave("A", "old"));

    assertEquals(List.of("A", "old"), manager.listSaves());
  }

  @Test
  void renameMovesTheSaveAndItsThumbnail() throws Exception {
    manager.save(state("first"), "A");
    Files.writeString(saves.resolve("A.png"), "thumbnail");

    assertTrue(manager.renameSave("A", "B"));
    assertTrue(manager.renameSave("B", "B"), "keeping the same name is not a collision");

    assertEquals(List.of("B"), manager.listSaves());
    assertEquals("thumbnail", Files.readString(saves.resolve("B.png")));
  }

  @Test
  void nonLatinNamesKeepSeparateSlots() throws Exception {
    String chapterOne = "\u7b2c\u4e00\u7ae0";
    String chapterTwo = "\u7b2c\u4e8c\u7ae0";
    manager.save(state("one"), chapterOne);
    manager.save(state("two"), chapterTwo);

    assertEquals("one", manager.load(chapterOne).getVariables().get("marker"));
    assertEquals("two", manager.load(chapterTwo).getVariables().get("marker"));
    assertEquals(2, manager.listSaves().size());
  }

  @Test
  void equivalentUnicodeSpellingsUseOneSlot() {
    assertEquals(manager.sanitizeSaveName("Caf\u00e9"), manager.sanitizeSaveName("Cafe\u0301"));
  }

  @Test
  void unsafeCharactersAreStillReplaced() {
    assertEquals(".._a_b_c_d", manager.sanitizeSaveName("../a\\b:c d"));
  }

  private Path slot(String name) {
    return saves.resolve(name + ".json");
  }

  private static String newerSchema(String json) {
    String changed = json.replaceFirst("(\"schemaVersion\"\\s*:\\s*)\\d+", "$1999");
    assertFalse(changed.equals(json));
    return changed;
  }

  private static VnState state(String marker) {
    VnState state = new VnState();
    state.setScenario(new VnScenarioBuilder("slots").dialogue("N", "Line").end().build());
    state.setVariable("marker", marker);
    return state;
  }
}
