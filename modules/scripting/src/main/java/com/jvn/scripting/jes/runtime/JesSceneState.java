package com.jvn.scripting.jes.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * A copy of the parts of a JES scene that a save has to remember.
 *
 * <p>{@code JesScene2D.saveState} fills one and {@code loadState} applies it to a scene that was built from the
 * same script. It holds the player, the positions of entities, and their stats, inventories and equipment, all
 * found by entity name. Items lying in the scene, the state of AI and running timelines are not included.
 */
public class JesSceneState {
  /** Name of the entity that the player controls. */
  public String playerName;
  /** Position of the player as x and y in world units. */
  public double[] playerPosition;
  /** Direction that the player looks in. */
  public String playerFacing;
  /** Position of each entity as x and y in world units, by entity name. */
  public Map<String,double[]> entityPositions = new HashMap<>();
  /** Stats of each entity that has some, by entity name. */
  public Map<String, StatsSnapshot> stats = new HashMap<>();
  /** Number of each item that an entity carries: by entity name, then by item id. */
  public Map<String, Map<String,Integer>> inventories = new HashMap<>();
  /** Number of slots of each inventory, by entity name. */
  public Map<String, Integer> inventorySlots = new HashMap<>();
  /** Items that an entity wears: by entity name, then the item id by slot. */
  public Map<String, Map<String,String>> equipment = new HashMap<>();

  /** Saved values of a {@link Stats}. Attack, defense and speed are stored without their bonuses. */
  public static class StatsSnapshot {
    public double maxHp;
    public double hp;
    public double maxMp;
    public double mp;
    public double atk;
    public double def;
    public double speed;
    public double atkBonus;
    public double defBonus;
    public double speedBonus;
    public String deathCall;
    public boolean removeOnDeath;
  }
}
