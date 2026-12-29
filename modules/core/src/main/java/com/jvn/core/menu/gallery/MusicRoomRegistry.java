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
 * Loads and manages music-room track entries from {@code music-room.properties}.
 *
 * <h2>File format</h2>
 * <pre>
 * track.ids=main_theme,battle,credits
 *
 * track.main_theme.audio=assets/audio/bgm/main_theme.ogg
 * track.main_theme.title=Main Theme
 * track.main_theme.artist=Composer Name
 * track.main_theme.category=BGM
 * track.main_theme.order=0
 * </pre>
 */
public final class MusicRoomRegistry {
  /** Path of the file in the game's folder or on the class path. */
  private static final String DEFAULT_FILE = "config/gallery/music-room.properties";

  private final List<MusicRoomEntry> entries;
  private final Map<String, List<MusicRoomEntry>> byCategory;

  /** Groups the tracks by category. The categories have the order in which they first appear. */
  private MusicRoomRegistry(List<MusicRoomEntry> entries) {
    this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
    Map<String, List<MusicRoomEntry>> map = new LinkedHashMap<>();
    for (MusicRoomEntry e : this.entries) {
      map.computeIfAbsent(e.category(), k -> new ArrayList<>()).add(e);
    }
    this.byCategory = Collections.unmodifiableMap(map);
  }

  /** Returns all tracks. */
  public List<MusicRoomEntry> entries() { return entries; }
  /** Returns the tracks by category, in the order in which the categories first appear. */
  public Map<String, List<MusicRoomEntry>> byCategory() { return byCategory; }
  /** Returns whether there are no tracks. */
  public boolean isEmpty() { return entries.isEmpty(); }

  /** Returns whether the player has unlocked a track. Without an entry or store it counts as locked. */
  public boolean isUnlocked(MusicRoomEntry entry, VnPersistentStore store) {
    if (entry == null || store == null) return false;
    return GalleryFiles.isUnlocked(entry.unlockFlag(), store);
  }

  /** Records that the player has unlocked a track. Does nothing if an argument is {@code null}. */
  public void unlock(MusicRoomEntry entry, VnPersistentStore store) {
    if (entry == null || store == null) return;
    store.put(entry.unlockFlag(), Boolean.TRUE);
  }

  /**
   * Returns the track that uses an audio file, or {@code null}. Backslashes count as slashes, but case
   * matters.
   */
  public MusicRoomEntry findByAudioPath(String audioPath) {
    if (audioPath == null || audioPath.isBlank()) return null;
    String normalized = audioPath.trim().replace('\\', '/');
    for (MusicRoomEntry e : entries) {
      if (normalized.equals(e.audioPath().replace('\\', '/'))) return e;
    }
    return null;
  }

  // --- Loading ---

  /**
   * Loads the tracks from their default file.
   *
   * @see #load(String)
   */
  public static MusicRoomRegistry load() {
    return load(DEFAULT_FILE);
  }

  /**
   * Loads the tracks from a file or, if there is none, from the class path. A missing or unreadable file
   * gives an empty list.
   */
  public static MusicRoomRegistry load(String path) {
    return GalleryFiles.load(path, MusicRoomRegistry::parse).orElseGet(() -> new MusicRoomRegistry(List.of()));
  }

  /** Reads the tracks from UTF-8 text and closes the stream. Lines without {@code =} are ignored. */
  public static MusicRoomRegistry parse(InputStream is) throws IOException {
    return parseProperties(GalleryFiles.readProperties(is));
  }

  /**
   * Builds the track list from its properties. Tracks without an audio file are left out, and the rest are
   * sorted by {@code order} and then by id.
   */
  public static MusicRoomRegistry parseProperties(Map<String, String> props) {
    List<MusicRoomEntry> entries = new ArrayList<>();
    for (String id : GalleryFiles.ids(props, "track.ids")) {
      String prefix = "track." + id + ".";
      String audio = props.getOrDefault(prefix + "audio", "");
      if (audio.isBlank()) continue;
      String title = props.getOrDefault(prefix + "title", id);
      String artist = props.getOrDefault(prefix + "artist", "");
      String category = props.getOrDefault(prefix + "category", "BGM");
      int order = GalleryFiles.order(props, prefix + "order");
      String unlockFlag = props.getOrDefault(prefix + "unlockFlag", null);
      entries.add(new MusicRoomEntry(id, audio, title, artist, category, order, unlockFlag));
    }
    entries.sort(Comparator.comparingInt(MusicRoomEntry::order).thenComparing(MusicRoomEntry::id));
    return new MusicRoomRegistry(entries);
  }
}
