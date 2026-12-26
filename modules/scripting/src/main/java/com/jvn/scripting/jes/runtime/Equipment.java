package com.jvn.scripting.jes.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * The item ids that an entity has equipped, by slot name. This class only stores them. Bonuses are applied by
 * {@link JesScene2D}.
 */
public class Equipment {
  private final Map<String,String> slots = new HashMap<>();

  /** Returns the live, mutable map of slots to item ids. */
  public Map<String,String> getSlots() { return slots; }

  /** Returns the item in a slot, or {@code null} if the slot is empty. */
  public String get(String slot) {
    if (slot == null) return null;
    return slots.get(slot);
  }

  /**
   * Puts an item in a slot, replacing what was there. A blank or {@code null} item empties the slot; a blank
   * or {@code null} slot name does nothing.
   */
  public void set(String slot, String itemId) {
    if (slot == null || slot.isBlank()) return;
    if (itemId == null || itemId.isBlank()) {
      slots.remove(slot);
    } else {
      slots.put(slot, itemId);
    }
  }
}
