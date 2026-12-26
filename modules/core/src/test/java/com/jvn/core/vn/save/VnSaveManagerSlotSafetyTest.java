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

import com.jvn.core.vn.CharacterPosition;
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

  private record Progress(int coins) implements java.io.Serializable {}

  @Test
  void unregisteredGameTypeIsNotCorruption() throws Exception {
    checkProtectedSlot(6, VnSaveTypes.BlockedTypeException.class);
  }

  @Test
  void newerSchemaIsDetectedBeforeReadingCustomGameState() throws Exception {
    checkProtectedSlot(VnSaveData.CURRENT_SCHEMA_VERSION + 1, VnSaveManager.NewerSaveException.class);
  }

  private void checkProtectedSlot(int version, Class<? extends IOException> reason) throws Exception {
    var data = new VnSaveData();
    data.setScenarioId("slots");
    data.setSchemaVersion(version);
    data.setRpgState(new Progress(45));
    String original = VnSaveSerializer.toJson(data);
    Path file = Files.writeString(slot("_autosave_0"), original);

    assertThrows(reason, () -> manager.load("_autosave_0"));
    assertThrows(reason, () -> manager.autosave(state("new"), 0));
    assertEquals("_autosave_1", manager.autosave(state("new")));
    assertEquals(original, Files.readString(file));
    assertFalse(Files.exists(saves.resolve("_autosave_0.json.corrupt")));
  }

  @Test
  void unsupportedNumbersInNewerSavesDoNotTriggerRecovery() throws Exception {
    String original = "{\"schemaVersion\":99,\"futureValue\":9223372036854775808}";
    Path file = Files.writeString(slot("_autosave_0"), original);
    assertEquals("_autosave_1", manager.autosave(state("new")));
    assertEquals(original, Files.readString(file));
  }

  @Test
  void secondRecoveryKeepsTheFirstBackup() throws Exception {
    Path file = slot("_autosave_0");
    Files.writeString(file, "{first");
    manager.autosave(state("one"), 0);
    Files.writeString(file, "{second");
    manager.autosave(state("two"), 0);
    assertEquals("{first", Files.readString(saves.resolve("_autosave_0.json.corrupt")));
    assertEquals("{second", Files.readString(saves.resolve("_autosave_0.json.corrupt-2")));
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

  @Test
  void autosaveReplacesTheOldestSlot() throws Exception {
    for (String marker : List.of("1", "2", "3")) {
      manager.autosave(state(marker));
      Thread.sleep(5); // Slots are compared by their time in milliseconds.
    }

    assertEquals("_autosave_0", manager.autosave(state("4")));
    Thread.sleep(5);
    assertEquals("_autosave_1", manager.autosave(state("5")));

    assertEquals("4", manager.load("_autosave_0").getVariables().get("marker"));
    assertEquals("5", manager.load("_autosave_1").getVariables().get("marker"));
    assertEquals("3", manager.load("_autosave_2").getVariables().get("marker"));
  }

  @Test
  void deletingAnOldFormatSaveRemovesIt() throws Exception {
    Files.writeString(saves.resolve("old.sav"), "legacy");
    assertEquals(List.of("old"), manager.listSaves());

    assertTrue(manager.deleteSave("old"));

    assertEquals(List.of(), manager.listSaves());
  }

  @Test
  void customPositionsAndDecimalsKeepTheirExactValues() throws Exception {
    VnState before = state("exact");
    before.setVariable("score", 1234567.891);
    before.showCharacter(CharacterPosition.at(0.3, 0.4), "alice", "neutral");
    manager.save(before, "exact");

    VnState after = state("other");
    manager.applyToState(manager.load("exact"), after);

    assertEquals(1234567.891, after.getVariables().get("score"));
    assertEquals(1, after.getVisibleCharacters().size());
    CharacterPosition position = after.getCharacterPosition("alice");
    assertEquals(0.3, position.getXFraction());
    assertEquals(0.4, position.getYFraction());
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

  @Test
  void renamesALegacySaveWithItsThumbnail() throws Exception {
    Files.writeString(saves.resolve("old.sav"), "legacy");
    Files.writeString(saves.resolve("old.png"), "picture");

    assertTrue(manager.renameSave("old", "new"));

    assertEquals("legacy", Files.readString(saves.resolve("new.sav")));
    assertEquals("picture", Files.readString(saves.resolve("new.png")));
    assertFalse(Files.exists(saves.resolve("old.sav")));
  }
}
