package com.jvn.core.assets;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * Keeps recently used values up to a limit and forgets those that weren't used for the longest time. Besides
 * the number of entries, their total weight can be limited, which for images is the memory they use.
 *
 * <p>All methods can be called from several threads. They wait for each other, and that includes the loading in
 * {@link #computeIfAbsent}.
 *
 * @param <V> type of the values, such as an image of the platform
 */
public class BoundedImageCache<V> {

  private int maxEntries;
  private final long maxWeight;
  private final ToLongFunction<? super V> weightFunction;
  /** A value with the weight that it had when it was added. */
  private record Entry<V>(V value, long weight) {}

  /** The entries, the one that wasn't used for the longest time first. */
  private final LinkedHashMap<String, Entry<V>> map;
  private final AtomicLong hits = new AtomicLong();
  private final AtomicLong misses = new AtomicLong();
  private long currentWeight;
  /** The key that was last looked up without success, for diagnostics. */
  private String lastMiss = "";

  /** Creates a cache that is limited only by the number of its entries. */
  public BoundedImageCache(int maxEntries) {
    this(maxEntries, Long.MAX_VALUE, ignored -> 1L);
  }

  /**
   * Creates an LRU cache constrained by both entry count and total value weight.
   * Weights are measured once on insertion; reinsert a mutated value to update its weight.
   * Values whose individual weight exceeds the budget are returned to callers
   * but not retained by the cache.
   */
  public BoundedImageCache(
      int maxEntries,
      long maxWeight,
      ToLongFunction<? super V> weightFunction
  ) {
    if (maxEntries < 1) throw new IllegalArgumentException("maxEntries must be >= 1");
    if (maxWeight < 1L) throw new IllegalArgumentException("maxWeight must be >= 1");
    if (weightFunction == null) throw new IllegalArgumentException("weightFunction cannot be null");
    this.maxEntries = maxEntries;
    this.maxWeight = maxWeight;
    this.weightFunction = weightFunction;
    this.map = new LinkedHashMap<>(16, 0.75f, true);
  }

  /** Returns the cached value, or {@code null} if absent. */
  public synchronized V get(String key) {
    Entry<V> entry = map.get(key);
    V v = entry == null ? null : entry.value();
    if (v != null) hits.incrementAndGet();
    else { misses.incrementAndGet(); lastMiss = key; }
    return v;
  }

  /**
   * Returns a cached value, or loads and stores it. The cache is locked while loading, so that other threads
   * wait.
   *
   * @param loader creates the value for a key; {@code null} means that there is none, which isn't remembered
   * @return the value, or {@code null} if the loader found none
   */
  public synchronized V computeIfAbsent(String key, Function<String, V> loader) {
    Entry<V> entry = map.get(key);
    V existing = entry == null ? null : entry.value();
    if (existing != null) {
      hits.incrementAndGet();
      return existing;
    }
    misses.incrementAndGet();
    lastMiss = key;
    V computed = loader.apply(key);
    if (computed != null) {
      putInternal(key, computed);
    }
    return computed;
  }

  /**
   * Stores a value, replacing the one with the same key. {@code null} is ignored. A value that is heavier than
   * the whole limit isn't kept, but still removes the old one.
   */
  public synchronized void put(String key, V value) {
    if (value != null) putInternal(key, value);
  }

  /** Removes and returns one entry, or {@code null} when the key is absent. */
  public synchronized V remove(String key) {
    Entry<V> removed = map.remove(key);
    if (removed != null) currentWeight -= removed.weight();
    return removed == null ? null : removed.value();
  }

  /** Removes all entries whose key fulfills a condition. {@code null} removes none. */
  public synchronized void removeKeysIf(Predicate<String> predicate) {
    if (predicate == null) return;
    Iterator<Map.Entry<String, Entry<V>>> iterator = map.entrySet().iterator();
    while (iterator.hasNext()) {
      Map.Entry<String, Entry<V>> entry = iterator.next();
      if (predicate.test(entry.getKey())) {
        currentWeight = currentWeight - entry.getValue().weight();
        iterator.remove();
      }
    }
  }

  /** Removes all entries from the cache. */
  public synchronized void clear() {
    map.clear();
    currentWeight = 0L;
  }

  /** Returns the current number of entries. */
  public synchronized int size() {
    return map.size();
  }

  /** Returns the configured maximum number of entries. */
  public synchronized int maxEntries() {
    return maxEntries;
  }

  /** Changes the entry ceiling and immediately evicts LRU entries if necessary. */
  public synchronized void setMaxEntries(int maxEntries) {
    if (maxEntries < 1) throw new IllegalArgumentException("maxEntries must be >= 1");
    this.maxEntries = maxEntries;
    evictToBudget();
  }

  /** Returns the configured total value-weight budget. */
  public long maxWeight() { return maxWeight; }

  /** Returns the total estimated weight currently retained. */
  public synchronized long currentWeight() { return currentWeight; }

  /** Returns the cumulative hit count since construction or last reset. */
  public long hitCount() {
    return hits.get();
  }

  /** Returns the cumulative miss count since construction or last reset. */
  public long missCount() {
    return misses.get();
  }

  /** Returns a copy of the cached keys, least recently used first. This doesn't count as using them. */
  public synchronized java.util.List<String> residentKeys() {
    return new java.util.ArrayList<>(map.keySet());
  }

  /**
   * Returns the state of the cache for diagnostics, without affecting which entries are forgotten first.
   *
   * @param name name of the cache in the diagnostics
   */
  public synchronized com.jvn.core.diagnostics.RunTelemetry.Cache inspect(String name) {
    String resident = map.isEmpty() ? "" : map.lastEntry().getKey();
    return new com.jvn.core.diagnostics.RunTelemetry.Cache(name, map.size(), currentWeight,
        hits.get(), misses.get(), resident == null ? "" : resident, lastMiss == null ? "" : lastMiss);
  }

  /**
   * Stores a value and first removes others until it fits. The order of these steps avoids an overflow with a
   * very large limit.
   */
  private void putInternal(String key, V value) {
    long weight = weightOf(value);
    Entry<V> previous = map.remove(key);
    if (previous != null) currentWeight -= previous.weight();
    if (weight > maxWeight) return;

    // Make room before addition so even a Long.MAX_VALUE budget cannot overflow.
    Iterator<Map.Entry<String, Entry<V>>> iterator = map.entrySet().iterator();
    while (currentWeight > maxWeight - weight && iterator.hasNext()) {
      currentWeight -= iterator.next().getValue().weight();
      iterator.remove();
    }
    map.put(key, new Entry<>(value, weight));
    currentWeight += weight;
    evictToBudget();
  }

  /** Removes the entries that weren't used for the longest time until both limits are kept. */
  private void evictToBudget() {
    Iterator<Map.Entry<String, Entry<V>>> iterator = map.entrySet().iterator();
    while ((map.size() > maxEntries || currentWeight > maxWeight) && iterator.hasNext()) {
      Map.Entry<String, Entry<V>> eldest = iterator.next();
      currentWeight = currentWeight - eldest.getValue().weight();
      iterator.remove();
    }
  }

  /** Returns the weight of a value, which is at least 1. If it can't be determined, it is 1. */
  private long weightOf(V value) {
    if (value == null) return 0L;
    try {
      return Math.max(1L, weightFunction.applyAsLong(value));
    } catch (RuntimeException ignored) {
      return 1L;
    }
  }

}
