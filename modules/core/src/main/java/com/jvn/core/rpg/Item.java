package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** The definition of an item. */
public class Item implements Serializable {
  /** What kind of item it is. */
  public enum Type { CONSUMABLE, EQUIPMENT, KEY }

  private String id;
  private String name;
  private String description;
  private Type type = Type.CONSUMABLE;
  private Map<String, Double> modifiers = new HashMap<>();

  /** Returns the id. */
  public String getId() { return id; }
  /** Sets the id. */
  public void setId(String id) { this.id = id; }
  /** Returns the name shown to the player. */
  public String getName() { return name; }
  /** Sets the name shown to the player. */
  public void setName(String name) { this.name = name; }
  /** Returns the description shown to the player. */
  public String getDescription() { return description; }
  /** Sets the description shown to the player. */
  public void setDescription(String description) { this.description = description; }
  /** Returns what kind of item it is, never {@code null}. */
  public Type getType() { return type; }
  /** Sets the type. {@code null} means {@code CONSUMABLE}. */
  public void setType(Type type) { this.type = type == null ? Type.CONSUMABLE : type; }

  /** Returns the live map of the item's modifiers by name. */
  public Map<String, Double> getModifiers() { return modifiers; }
  /**
   * Sets the values that this item changes, by name. The map is kept, not copied; {@code null} means none.
   */
  public void setModifiers(Map<String, Double> modifiers) { this.modifiers = modifiers == null ? new HashMap<>() : modifiers; }
}
