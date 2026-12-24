package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VnPersistentStoreRecoveryTest {
  @TempDir Path directory;
  private Path file;
  private Path corrupt;

  @BeforeEach
  void paths() {
    file = directory.resolve("persistent.json");
    corrupt = directory.resolve("persistent.json.corrupt");
  }

  @Test
  void truncatedFileKeepsIntactValuesAndTheOriginalBytes() throws Exception {
    String damaged = "{\n  \"ending_a\": true,\n  \"route\": \"north\",\n  \"gold\": 12";
    Files.writeString(file, damaged);

    new VnPersistentStore(file).put("ending_b", true);

    // gold may have been cut short, so it is not trusted.
    assertEquals(Map.of("ending_a", true, "route", "north", "ending_b", true),
        new VnPersistentStore(file).snapshot());
    assertEquals(damaged, Files.readString(corrupt));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "\0\0\0\0", "not json", "{\"a\" 1}", "{\"a\": \"unfinished"})
  void unreadableContentIsSetAsideBeforeTheFirstWrite(String damaged) throws Exception {
    Files.writeString(file, damaged);
    VnPersistentStore store = new VnPersistentStore(file);
    assertEquals(damaged, Files.readString(file), "loading alone must not change the file");

    store.put("ending", true);

    assertEquals(damaged, Files.readString(corrupt));
    assertEquals(Map.of("ending", true), new VnPersistentStore(file).snapshot());
  }

  @Test
  void invalidTextEncodingIsSetAside() throws Exception {
    byte[] damaged = {'{', '"', 'a', '"', ':', '1', ',', '"', (byte) 0xFF, '"', ':', '2', '}'};
    Files.write(file, damaged);

    new VnPersistentStore(file).put("b", 3);

    assertArrayEquals(damaged, Files.readAllBytes(corrupt));
    assertEquals(1, new VnPersistentStore(file).get("a"));
  }

  @Test
  void earlierCorruptCopiesAreKept() throws Exception {
    Files.writeString(corrupt, "first");
    Files.writeString(file, "second");

    new VnPersistentStore(file).put("ending", true);

    assertEquals("first", Files.readString(corrupt));
    assertEquals("second", Files.readString(directory.resolve("persistent.json.corrupt-2")));
  }

  @Test
  void aSecondStoreDoesNotUndoARepairMadeByTheFirst() throws Exception {
    Files.writeString(file, "{\"ending_a\": true, \"gold\": 1");
    VnPersistentStore first = new VnPersistentStore(file);
    VnPersistentStore second = new VnPersistentStore(file);

    first.put("ending_b", true);
    second.put("ending_c", true);

    assertEquals(Map.of("ending_a", true, "ending_b", true, "ending_c", true),
        new VnPersistentStore(file).snapshot());
  }

  @Test
  void progressSavedWhileTheFileIsInaccessibleIsMergedLater() throws Exception {
    Files.createDirectory(file); // reading a directory fails without the content being corrupt
    VnPersistentStore store = new VnPersistentStore(file);
    store.put("ending_b", true);
    assertTrue(Files.isDirectory(file));
    assertFalse(Files.exists(corrupt));

    Files.delete(file);
    Files.writeString(file, "{\"ending_a\": true, \"gold\": 100}");
    store.add("gold", 1);

    VnPersistentStore reloaded = new VnPersistentStore(file);
    assertEquals(true, reloaded.get("ending_a"));
    assertEquals(true, reloaded.get("ending_b"));
    assertEquals(101, ((Number) reloaded.get("gold")).doubleValue());
  }

  @Test
  void validFilesStillLoadIncludingHandEditedOnes() throws Exception {
    Files.writeString(file, "\uFEFF{ \"a\": 1, \"b\": 2.5, \"c\": \"x\\ny\", \"d\": null, \"e\": NaN, }\n");
    VnPersistentStore store = new VnPersistentStore(file);

    store.put("f", false);

    VnPersistentStore reloaded = new VnPersistentStore(file);
    assertEquals(1, reloaded.get("a"));
    assertEquals(2.5, reloaded.get("b"));
    assertEquals("x\ny", reloaded.get("c"));
    assertTrue(reloaded.contains("d"));
    assertEquals("NaN", reloaded.get("e"));
    assertEquals(false, reloaded.get("f"));
    assertFalse(Files.exists(corrupt));
  }

  @Test
  void removingAndClearingStillWork() throws Exception {
    Files.writeString(file, "{\"a\": 1, \"b\": 2, \"c\": 3");
    VnPersistentStore store = new VnPersistentStore(file);
    store.remove("a");
    assertEquals(Map.of("b", 2), new VnPersistentStore(file).snapshot());

    store.clear();
    assertEquals(Map.of(), new VnPersistentStore(file).snapshot());
  }
}
