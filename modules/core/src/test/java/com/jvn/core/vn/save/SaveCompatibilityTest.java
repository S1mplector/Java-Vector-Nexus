package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveCompatibilityTest {
  @TempDir Path root;

  @Test void futureSlotIsNeverDowngraded() throws IOException {
    VnSaveManager manager = new VnSaveManager(root.toString());
    VnSaveData future = new VnSaveData();
    future.setSchemaVersion(VnSaveData.CURRENT_SCHEMA_VERSION + 1);
    Path file = root.resolve("future.json");
    String original = VnSaveSerializer.toJson(future);
    Files.writeString(file, original);
    assertThrows(IOException.class, () -> manager.load("future"));
    assertThrows(IOException.class, () -> manager.save(new VnSaveData(), "future"));
    assertThrows(IOException.class, () -> manager.save(future, "other"));
    assertEquals(original, Files.readString(file));
    assertFalse(Files.exists(root.resolve("other.json")));
  }

  @Test void originalSurvivesRepeatedMigration() throws Exception {
    VnSaveManager manager = new VnSaveManager(root.toString());
    VnSaveData old = new VnSaveData();
    old.setSchemaVersion(1);
    old.setCurrentNodeIndex(17);
    String original = VnSaveSerializer.toJson(old);
    Files.writeString(root.resolve("story.json"), original);
    assertEquals(VnSaveData.CURRENT_SCHEMA_VERSION, manager.load("story").getSchemaVersion());
    assertEquals(17, manager.load("story").getCurrentNodeIndex());
    assertEquals(original, Files.readString(root.resolve("story.json.pre-migration")));
  }
}
