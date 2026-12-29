package com.jvn.core.menu.gallery;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.vn.VnPersistentStore;

/**
 * Loads and manages gallery/CG entries from a {@code gallery.properties} file.
 *
 * <h2>File format</h2>
 * <pre>
 * # gallery.properties
 * entry.ids=sunset_kiss,classroom_fight,ending_a
 *
 * entry.sunset_kiss.image=assets/cg/sunset_kiss.png
 * entry.sunset_kiss.category=Chapter 3
 * entry.sunset_kiss.order=1
 *
 * entry.classroom_fight.image=assets/cg/classroom_fight.png
 * entry.classroom_fight.category=Chapter 1
 * entry.classroom_fight.order=0
 *
 * entry.ending_a.image=assets/cg/ending_a.png
 * entry.ending_a.category=Endings
 * entry.ending_a.order=0
 * </pre>
 */
public final class GalleryRegistry {
  /** Path of the file in the game's folder or on the class path. */
  private static final String DEFAULT_FILE = "config/gallery/gallery.properties";

  private final List<GalleryEntry> entries;
  private final Map<String, List<GalleryEntry>> byCategory;

  /** Groups the entries by category. The categories have the order in which they first appear. */
  private GalleryRegistry(List<GalleryEntry> entries) {
    this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
    Map<String, List<GalleryEntry>> map = new LinkedHashMap<>();
    for (GalleryEntry e : this.entries) {
      map.computeIfAbsent(e.category(), k -> new ArrayList<>()).add(e);
    }
    this.byCategory = Collections.unmodifiableMap(map);
  }

  /** Returns all entries. */
  public List<GalleryEntry> entries() { return entries; }
  /** Returns the entries by category, in the order in which the categories first appear. */
  public Map<String, List<GalleryEntry>> byCategory() { return byCategory; }
  /** Returns whether there are no entries. */
  public boolean isEmpty() { return entries.isEmpty(); }

  /** Returns whether the player has unlocked an image. Without an entry or store it counts as locked. */
  public boolean isUnlocked(GalleryEntry entry, VnPersistentStore store) {
    if (entry == null || store == null) return false;
    return GalleryFiles.isUnlocked(entry.unlockFlag(), store);
  }

  /** Records that the player has unlocked an image. Does nothing if an argument is {@code null}. */
  public void unlock(GalleryEntry entry, VnPersistentStore store) {
    if (entry == null || store == null) return;
    store.put(entry.unlockFlag(), Boolean.TRUE);
  }

  /** Returns how many entries the player has unlocked. */
  public int unlockedCount(VnPersistentStore store) {
    int count = 0;
    for (GalleryEntry e : entries) {
      if (isUnlocked(e, store)) count++;
    }
    return count;
  }

  /** Returns the entry that uses an image, or {@code null}. Backslashes count as slashes, but case matters. */
  public GalleryEntry findByImagePath(String imagePath) {
    if (imagePath == null || imagePath.isBlank()) return null;
    String normalized = imagePath.trim().replace('\\', '/');
    for (GalleryEntry e : entries) {
      if (normalized.equals(e.imagePath().replace('\\', '/'))) return e;
    }
    return null;
  }

  // --- Loading ---

  /**
   * Loads the gallery from its default file.
   *
   * @see #load(String)
   */
  public static GalleryRegistry load() {
    return load(DEFAULT_FILE);
  }

  /**
   * Loads the gallery from a file or, if there is none, from the class path. A missing or unreadable file
   * gives an empty gallery.
   */
  public static GalleryRegistry load(String path) {
    return GalleryFiles.load(path, GalleryRegistry::parse).orElseGet(() -> new GalleryRegistry(List.of()));
  }

  /** Reads a gallery from UTF-8 text and closes the stream. Lines without {@code =} are ignored. */
  public static GalleryRegistry parse(InputStream is) throws IOException {
    return parseProperties(GalleryFiles.readProperties(is));
  }

  /**
   * Builds a gallery from its properties. Entries without an image are left out, and the rest are sorted by
   * {@code order} and then by id.
   */
  public static GalleryRegistry parseProperties(Map<String, String> props) {
    List<GalleryEntry> entries = new ArrayList<>();
    for (String id : GalleryFiles.ids(props, "entry.ids")) {
      String prefix = "entry." + id + ".";
      String image = props.getOrDefault(prefix + "image", "");
      if (image.isBlank()) continue;
      String category = props.getOrDefault(prefix + "category", "Default");
      int order = GalleryFiles.order(props, prefix + "order");
      String unlockFlag = props.getOrDefault(prefix + "unlockFlag", null);
      entries.add(new GalleryEntry(id, image, category, order, unlockFlag));
    }
    entries.sort(Comparator.comparingInt(GalleryEntry::order).thenComparing(GalleryEntry::id));
    return new GalleryRegistry(entries);
  }
}
