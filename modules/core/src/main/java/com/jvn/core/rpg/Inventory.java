package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Item counts by item id, with an optional limit on the number of different items. */
public class Inventory implements Serializable {
  private int slots;
  private final Map<String, Integer> itemCounts = new HashMap<>();

  /** Returns how many different items fit. 0 or less means there is no limit. */
  public int getSlots() { return slots; }
  /** Sets how many different items fit. 0 or less means there is no limit. Items already held are kept. */
  public void setSlots(int slots) { this.slots = Math.max(0, slots); }

  /** Returns a live view of the counts by item id. It can't be changed. */
  public Map<String, Integer> getItemCounts() { return Collections.unmodifiableMap(itemCounts); }

  /** Returns how many of an item there are, 0 if there are none. */
  public int getCount(String itemId) {
    if (itemId == null) return 0;
    return itemCounts.getOrDefault(itemId, 0);
  }

  /**
   * Adds items. The limit applies to different items, not to how many there are of each.
   *
   * @return whether they were added; {@code false} if the inventory is full, the id is blank or the count
   *     isn't positive
   */
  public boolean add(String itemId, int count) {
    if (itemId == null || itemId.isBlank() || count <= 0) return false;
    boolean hasItem = itemCounts.containsKey(itemId);
    if (slots > 0 && !hasItem && itemCounts.size() >= slots) return false;
    itemCounts.put(itemId, getCount(itemId) + count);
    return true;
  }

  /**
   * Removes items. If there aren't enough, nothing is removed.
   *
   * @return whether they were removed
   */
  public boolean remove(String itemId, int count) {
    if (itemId == null || itemId.isBlank() || count <= 0) return false;
    int existing = getCount(itemId);
    if (existing < count) return false;
    int remaining = existing - count;
    if (remaining <= 0) itemCounts.remove(itemId);
    else itemCounts.put(itemId, remaining);
    return true;
  }
}
