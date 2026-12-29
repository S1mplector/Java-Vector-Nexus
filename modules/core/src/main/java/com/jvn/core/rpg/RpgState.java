package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * All RPG data of a game in one object that can be saved: the stats, inventory and equipment of each character,
 * by the character's id, and one quest log.
 */
public class RpgState implements Serializable {
  private final Map<String, RpgStats> actors = new HashMap<>();
  private final Map<String, Inventory> inventories = new HashMap<>();
  private final Map<String, Equipment> equipment = new HashMap<>();
  private final QuestLog questLog = new QuestLog();

  /** Returns the live map of stats by character id. */
  public Map<String, RpgStats> getActors() { return actors; }
  /** Returns the live map of inventories by owner id. */
  public Map<String, Inventory> getInventories() { return inventories; }
  /** Returns the live map of equipment by character id. */
  public Map<String, Equipment> getEquipment() { return equipment; }
  /** Returns the quests of the player. */
  public QuestLog getQuestLog() { return questLog; }

  /** Returns the stats of a character, creating empty ones the first time. */
  public RpgStats actor(String id) { return actors.computeIfAbsent(id, k -> new RpgStats()); }
  /** Returns the inventory of a character, creating an empty one the first time. */
  public Inventory inventory(String id) { return inventories.computeIfAbsent(id, k -> new Inventory()); }
  /** Returns the equipment of a character, creating an empty set the first time. */
  public Equipment equip(String id) { return equipment.computeIfAbsent(id, k -> new Equipment()); }
}
