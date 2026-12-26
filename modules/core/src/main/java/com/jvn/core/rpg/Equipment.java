package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** The items a character wears, by slot. */
public class Equipment implements Serializable {
  private final Map<String, String> slots = new HashMap<>();

  /** Returns the live map from slots to item ids. */
  public Map<String, String> getSlots() { return slots; }

  /**
   * Puts an item in a slot, replacing the one there. A blank item id empties the slot. Does nothing if the
   * slot is blank.
   */
  public void set(String slot, String itemId) {
    if (slot == null || slot.isBlank()) return;
    if (itemId == null || itemId.isBlank()) slots.remove(slot);
    else slots.put(slot, itemId);
  }

  /** Returns the id of the item in a slot, or {@code null} if it is empty. */
  public String get(String slot) { return slots.get(slot); }
}
