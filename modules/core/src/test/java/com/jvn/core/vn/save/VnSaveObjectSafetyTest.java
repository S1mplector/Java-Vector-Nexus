package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jvn.core.rpg.Item;
import com.jvn.core.rpg.Quest;
import com.jvn.core.rpg.QuestStage;
import com.jvn.core.rpg.RpgState;

class VnSaveObjectSafetyTest {
  @TempDir Path saves;
  private VnSaveManager manager;

  @BeforeEach
  void reset() {
    Unexpected.ran = false;
    manager = new VnSaveManager(saves.toString());
  }

  @Test
  void jsonSaveCannotRunCodeFromAnUnexpectedType() throws Exception {
    Path file = writeJsonWithPayload(new ArrayList<>(List.of(new Unexpected())));
    String original = Files.readString(file);

    IOException error = assertThrows(IOException.class, () -> manager.load("slot"));

    assertFalse(Unexpected.ran);
    assertTrue(error.getMessage().contains(Unexpected.class.getName()), error.getMessage());
    assertEquals(original, Files.readString(file));
  }

  @Test
  void legacySaveCannotRunCodeFromAnUnexpectedType() throws Exception {
    VnSaveData data = new VnSaveData();
    data.setVariables(new HashMap<>(Map.of("trap", new Unexpected())));
    Path file = Files.write(saves.resolve("slot.sav"), serialize(data));

    assertThrows(IOException.class, () -> manager.load("slot"));

    assertFalse(Unexpected.ran);
    assertTrue(Files.exists(file));
  }

  @Test
  void legacySaveWithOrdinaryValuesStillLoads() throws Exception {
    VnSaveData data = new VnSaveData();
    data.setVariables(new HashMap<>(Map.of(
        "text", "a", "whole", 1, "big", 2L, "decimal", 1.5, "flag", true,
        "list", List.of(1, "b"), "map", Map.of("k", 1f), "array", new int[] {1, 2})));
    data.setVisibleCharacters(new HashMap<>(Map.of("CENTER", new String[] {"hero", "happy"})));
    data.setRpgState(rpgState());
    Files.write(saves.resolve("slot.sav"), serialize(data));

    VnSaveData loaded = manager.load("slot");

    assertEquals("a", loaded.getVariables().get("text"));
    assertEquals("hero", loaded.getVisibleCharacters().get("CENTER")[0]);
    assertInstanceOf(RpgState.class, loaded.getRpgState());
  }

  @Test
  void engineRpgStateSurvivesASaveAndLoad() throws Exception {
    VnSaveData data = new VnSaveData();
    data.setRpgState(new ArrayList<>(List.of(rpgState(), new Item())));

    manager.save(data, "slot");

    List<?> loaded = assertInstanceOf(List.class, manager.load("slot").getRpgState());
    RpgState state = assertInstanceOf(RpgState.class, loaded.get(0));
    assertEquals(3, state.inventory("hero").getCount("potion"));
    assertEquals("Stage", state.getQuestLog().get("q").getCurrentStage().getDescription());
    assertInstanceOf(Item.class, loaded.get(1));
  }

  @Test
  void unregisteredGameTypeIsRefusedWhenSavingInsteadOfWhenLoading() throws Exception {
    VnSaveData data = new VnSaveData();
    manager.save(data, "slot");
    String original = Files.readString(saves.resolve("slot.json"));
    data.setRpgState(new Unexpected());

    IOException error = assertThrows(IOException.class, () -> manager.save(data, "slot"));

    assertTrue(error.getMessage().contains("VnSaveTypes.allow"), error.getMessage());
    assertEquals(original, Files.readString(saves.resolve("slot.json")));
  }

  @Test
  void registeredGameTypeAndItsNestedTypesSurvive() throws Exception {
    VnSaveTypes.allow(GameState.class);
    VnSaveData data = new VnSaveData();
    data.setRpgState(new GameState(new GameState.Position(3, 4)));

    manager.save(data, "slot");

    GameState loaded = assertInstanceOf(GameState.class, manager.load("slot").getRpgState());
    assertEquals(new GameState.Position(3, 4), loaded.position);
  }

  private static RpgState rpgState() {
    RpgState state = new RpgState();
    state.actor("hero");
    state.equip("hero");
    state.inventory("hero").add("potion", 3);
    Quest quest = new Quest("q", "Quest");
    quest.addStage(new QuestStage("s", "Stage"));
    state.getQuestLog().add(quest);
    return state;
  }

  private Path writeJsonWithPayload(Serializable payload) throws IOException {
    String empty = VnSaveSerializer.toJson(new VnSaveData());
    String encoded = Base64.getEncoder().encodeToString(serialize(payload));
    String json = empty.replaceFirst("\"rpgStateSerialized\": null", "\"rpgStateSerialized\": \"" + encoded + "\"");
    assertTrue(json.contains(encoded));
    return Files.writeString(saves.resolve("slot.json"), json);
  }

  private static byte[] serialize(Object value) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
      out.writeObject(value);
    }
    return bytes.toByteArray();
  }

  static final class Unexpected implements Serializable {
    private static final long serialVersionUID = 1L;
    static boolean ran;

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
      ran = true;
      in.defaultReadObject();
    }
  }

  static final class GameState implements Serializable {
    private static final long serialVersionUID = 1L;
    final Position position;

    GameState(Position position) {
      this.position = position;
    }

    record Position(int x, int y) implements Serializable {}
  }
}
