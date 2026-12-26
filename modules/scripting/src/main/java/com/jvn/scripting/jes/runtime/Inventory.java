package com.jvn.scripting.jes.runtime;

import java.util.HashMap;
import java.util.Map;

/** Counts of items by item id. Only {@link #addBounded} respects limits. */
public class Inventory {
  private int slots;
  private final Map<String,Integer> itemCounts = new HashMap<>();

  /** Returns how many different items fit in the inventory. Zero or less means no limit. */
  public int getSlots() { return slots; }

  /**
   * Sets how many different items fit in the inventory; zero or less for no limit. Items already in it are
   * kept.
   */
  public void setSlots(int slots) { this.slots = slots; }

  /** Returns the live, mutable map of item ids to counts. */
  public Map<String,Integer> getItemCounts() { return itemCounts; }

  /** Returns how many of an item there are; 0 for an unknown or {@code null} id. */
  public int getCount(String itemId) {
    if (itemId == null) return 0;
    Integer c = itemCounts.get(itemId);
    return c == null ? 0 : c;
  }

  /** Adds items without checking the slot or stack limits. A blank id or a count below 1 does nothing. */
  public void add(String itemId, int count) {
    if (itemId == null || itemId.isBlank()) return;
    if (count <= 0) return;
    int existing = getCount(itemId);
    int total = existing + count;
    itemCounts.put(itemId, total);
  }

  /**
   * Adds items within the limits. A stack that would become too large is filled up and the rest is lost.
   *
   * @param maxPerItem largest count of this item; zero or less for no limit
   * @return whether the count changed; {@code false} also when a new item finds no free slot
   */
  public boolean addBounded(String itemId, int count, int maxPerItem) {
    if (itemId == null || itemId.isBlank()) return false;
    if (count <= 0) return false;
    boolean hasItem = itemCounts.containsKey(itemId);
    if (slots > 0 && !hasItem && itemCounts.size() >= slots) return false;
    int existing = getCount(itemId);
    long totalLong = (long) existing + (long) count;
    int total = (int) totalLong;
    if (maxPerItem > 0 && total > maxPerItem) {
      total = maxPerItem;
    }
    if (total <= 0 || total == existing) return false;
    itemCounts.put(itemId, total);
    return true;
  }

  /**
   * Removes items, or nothing at all if there are fewer than {@code count}.
   *
   * @return whether the items were removed
   */
  public boolean remove(String itemId, int count) {
    if (itemId == null || itemId.isBlank()) return false;
    if (count <= 0) return false;
    int existing = getCount(itemId);
    if (existing < count) return false;
    int remaining = existing - count;
    if (remaining <= 0) itemCounts.remove(itemId);
    else itemCounts.put(itemId, remaining);
    return true;
  }
}
