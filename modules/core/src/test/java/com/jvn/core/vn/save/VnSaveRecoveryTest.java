package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnQuickSaveManager;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VnSaveRecoveryTest {
  @TempDir Path root;
  private VnSaveManager saves;
  private Path current;
  private Path backup;

  @BeforeEach
  void setup() {
    saves = new VnSaveManager(root.toString());
    current = root.resolve("slot.json");
    backup = root.resolve("slot.json.bak");
  }

  private VnState state(int level) {
    VnState state = new VnState();
    state.setScenario(new VnScenarioBuilder("game").dialogue("N", "Line").end().build());
    state.setVariable("level", level);
    return state;
  }

  private void twoSaves() throws IOException {
    saves.save(state(1), "slot");
    saves.save(state(2), "slot");
  }

  @Test
  void oneExactPreviousGenerationStaysOutsideTheSlotList() throws Exception {
    saves.save(state(1), "slot");
    assertFalse(Files.exists(backup));
    for (int i = 2; i <= 10; i++) {
      String previous = Files.readString(current);
      saves.save(state(i), "slot");
      assertEquals(previous, Files.readString(backup));
      assertEquals(List.of("slot"), saves.listSaves());
      assertFalse(saves.canRecover("slot"));
    }
    try (var files = Files.list(root)) {
      assertEquals(2, files.count());
    }
  }

  @Test
  void recoveryIsExplicitRechecksDamageAndPreservesEvidence() throws Exception {
    twoSaves();
    String previous = Files.readString(backup);
    String latest = Files.readString(current);
    Files.writeString(current, "{broken");
    assertTrue(saves.canRecover("slot"));
    assertThrows(IOException.class, () -> saves.load("slot"));
    assertThrows(IOException.class, () -> saves.save(state(3), "slot"));
    assertEquals("{broken", Files.readString(current));
    assertEquals(previous, Files.readString(backup));
    Files.writeString(current, latest);
    assertThrows(IOException.class, () -> saves.recoverSave("slot"));
    assertEquals(latest, Files.readString(current));
    Files.writeString(current, "{broken");
    Files.writeString(root.resolve("slot.json.corrupt"), "old");
    Files.writeString(root.resolve("slot.png"), "old thumbnail");
    saves.recoverSave("slot");
    assertEquals("old", Files.readString(root.resolve("slot.json.corrupt")));
    assertEquals("{broken", Files.readString(root.resolve("slot.json.corrupt-2")));
    assertFalse(Files.exists(root.resolve("slot.png")));
    assertEquals(previous, Files.readString(current));
    assertEquals(previous, Files.readString(backup));
    assertEquals(1, saves.load("slot").getVariables().get("level"));
  }

  @Test
  void failedSerializationLeavesBothGenerationsAlone() throws Exception {
    twoSaves();
    String previous = Files.readString(backup);
    String latest = Files.readString(current);
    VnState bad = state(3);
    bad.setRpgState(new Object());
    assertThrows(IOException.class, () -> saves.save(bad, "slot"));
    assertEquals(previous, Files.readString(backup));
    assertEquals(latest, Files.readString(current));
  }

  @Test
  void incompatibleGameDataAndUnknownVersionsCannotTriggerRecovery() throws Exception {
    twoSaves();
    String previous = Files.readString(backup);
    VnSaveData unsupported = new VnSaveData();
    unsupported.setRpgState(java.net.URI.create("game:chapter"));
    for (String contents : List.of("{\"schemaVersion\":999}", "{}", "{\"nodeIndex\":[]}",
        VnSaveSerializer.toJson(unsupported))) {
      Files.writeString(current, contents);
      assertFalse(saves.canRecover("slot"));
      assertThrows(IOException.class, () -> saves.recoverSave("slot"));
      assertThrows(IOException.class, () -> saves.save(state(3), "slot"));
      assertEquals(contents, Files.readString(current));
      assertEquals(previous, Files.readString(backup));
    }
  }

  @Test
  void bothTheBackupAndItsDestinationMustBeUsable() throws Exception {
    saves.save(state(1), "slot");
    String latest = Files.readString(current);
    Files.createDirectory(backup);
    assertThrows(IOException.class, () -> saves.save(state(2), "slot"));
    assertFalse(saves.deleteSave("slot"));
    assertEquals(latest, Files.readString(current));
    Files.delete(backup);
    Files.writeString(backup, "{\"schemaVersion\":999}");
    assertThrows(IOException.class, () -> saves.save(state(3), "slot"));
    assertEquals(latest, Files.readString(current));
    Files.writeString(current, "{damaged");
    for (String contents : List.of("{\"schemaVersion\":999}", "{}", latest + "trailing", "{bad")) {
      Files.writeString(backup, contents);
      assertFalse(saves.canRecover("slot"));
      assertThrows(IOException.class, () -> saves.recoverSave("slot"));
      assertEquals("{damaged", Files.readString(current));
    }
  }

  @Test
  void autosaveRetainsTheLastGoodBackupAndDoesNotMoveDamageOnFailure() throws Exception {
    saves.autosave(state(1), 0);
    saves.autosave(state(2), 0);
    Path auto = root.resolve("_autosave_0.json");
    Path last = root.resolve("_autosave_0.json.bak");
    String previous = Files.readString(last);
    Files.writeString(auto, "{damaged");
    VnState bad = state(3);
    bad.setRpgState(new Object());
    assertThrows(IOException.class, () -> saves.autosave(bad, 0));
    assertEquals("{damaged", Files.readString(auto));
    assertEquals(previous, Files.readString(last));
    assertFalse(Files.exists(root.resolve("_autosave_0.json.corrupt")));
    saves.autosave(state(4), 0);
    assertEquals(previous, Files.readString(last));
    assertEquals("{damaged", Files.readString(root.resolve("_autosave_0.json.corrupt")));
    assertEquals(4, saves.loadLatestAutoSave().getVariables().get("level"));
    assertEquals(List.of("_autosave_0"), saves.listAutoSaves());
  }

  @Test
  void rotationLeavesRecoverableAndIncompatibleSlotsAlone() throws Exception {
    saves.autosave(state(1), 0);
    saves.autosave(state(2), 0);
    Files.writeString(root.resolve("_autosave_0.json"), "{bad");
    saves.autosave(state(3), 1);
    Files.writeString(root.resolve("_autosave_1.json.bak"), "{\"schemaVersion\":999}");
    for (int i = 0; i < 4; i++) assertEquals("_autosave_2", saves.autosave(state(4)));
    assertTrue(saves.canRecover("_autosave_0"));
    assertEquals(3, saves.load("_autosave_1").getVariables().get("level"));
    assertEquals("{\"schemaVersion\":999}", Files.readString(root.resolve("_autosave_1.json.bak")));
  }

  @Test
  void renameMovesTheBackupAndDeleteRemovesOnlyTheSelectedSlot() throws Exception {
    twoSaves();
    Path next = root.resolve("next.json.bak");
    Files.writeString(next, "unrelated");
    assertFalse(saves.renameSave("slot", "next"));
    assertEquals("unrelated", Files.readString(next));
    assertTrue(Files.exists(backup));
    Files.delete(next);
    Files.writeString(current, "{damaged");
    assertTrue(saves.renameSave("slot", "next"));
    assertTrue(saves.canRecover("next"));
    assertFalse(Files.exists(backup));
    saves.recoverSave("next");
    assertTrue(saves.deleteSave("next"));
    assertFalse(Files.exists(next));
    assertEquals("{damaged", Files.readString(root.resolve("next.json.corrupt")));
    Files.writeString(root.resolve("slot.png"), "unrelated");
    assertFalse(saves.deleteSave("slot"));
    assertEquals("unrelated", Files.readString(root.resolve("slot.png")));
  }

  @Test
  void quickLoadReportsDamageWithoutChangingGameplayAndClearsTheMessageAfterRecovery() throws Exception {
    VnQuickSaveManager quick = new VnQuickSaveManager(saves);
    assertTrue(quick.quickSave(state(1)));
    assertTrue(quick.quickSave(state(2)));
    Files.writeString(root.resolve("_quicksave.json"), "{bad");
    VnState playing = state(3);
    assertFalse(quick.applyQuickLoad(playing, playing.getScenario()));
    assertTrue(quick.getLastFailure().contains("backup"));
    assertEquals(3, playing.getVariable("level"));
    saves.recoverSave("_quicksave");
    assertTrue(quick.applyQuickLoad(playing, playing.getScenario()));
    assertNull(quick.getLastFailure());
    assertEquals(1, playing.getVariable("level"));
    assertTrue(new VnSaveSlotService(root.toString()).deleteSlot(0));
    assertFalse(Files.exists(root.resolve("_quicksave.json.bak")));
  }
}
