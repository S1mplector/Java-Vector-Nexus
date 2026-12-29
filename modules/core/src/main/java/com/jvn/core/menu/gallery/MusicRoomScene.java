package com.jvn.core.menu.gallery;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnPersistentStore;

/**
 * The screen in which a player can listen to the music they have unlocked. It shows the tracks of one category
 * at a time and plays the selected one once, as background music.
 *
 * <p>Tracks replace whatever music is playing, and leaving the screen stops them. The menu below then starts
 * its own music again.
 */
public class MusicRoomScene implements Scene {
  private final Engine engine;
  private final AudioFacade audio;
  private final VnPersistentStore persistentStore;
  private final MusicRoomRegistry registry;

  private List<String> categories = new ArrayList<>();
  private int categoryIndex = 0;
  private List<MusicRoomEntry> currentEntries = new ArrayList<>();
  private int selectedIndex = 0;

  private MusicRoomEntry nowPlaying = null;
  private boolean playing = false;

  /**
   * Creates the music room with the tracks from the default file.
   *
   * @param engine used to leave the screen; may be {@code null}
   * @param audio plays the tracks; may be {@code null}
   * @param persistentStore what the player has unlocked; {@code null} reads it from the game's usual file
   */
  public MusicRoomScene(Engine engine, AudioFacade audio, VnPersistentStore persistentStore) {
    this(engine, audio, persistentStore, MusicRoomRegistry.load());
  }

  /**
   * Creates the music room.
   *
   * @param engine used to leave the screen; may be {@code null}
   * @param audio plays the tracks; may be {@code null}
   * @param persistentStore what the player has unlocked; {@code null} reads it from the game's usual file
   * @param registry the tracks; {@code null} loads the default file
   */
  public MusicRoomScene(Engine engine, AudioFacade audio, VnPersistentStore persistentStore, MusicRoomRegistry registry) {
    this.engine = engine;
    this.audio = audio;
    this.persistentStore = persistentStore != null ? persistentStore : new VnPersistentStore();
    this.registry = registry != null ? registry : MusicRoomRegistry.load();
    rebuildCategories();
  }

  // --- Accessors for renderer ---

  /** Returns all tracks of the music room. */
  public MusicRoomRegistry getRegistry() { return registry; }
  /** Returns what the player has unlocked, never {@code null}. */
  public VnPersistentStore getPersistentStore() { return persistentStore; }
  /** Returns the names of the categories. */
  public List<String> getCategories() { return categories; }
  /** Returns the index of the current category. */
  public int getCategoryIndex() { return categoryIndex; }
  /** Returns the name of the current category, or an empty string if there are none. */
  public String getCurrentCategory() { return categories.isEmpty() ? "" : categories.get(categoryIndex); }
  /** Returns the tracks of the current category, locked ones included. */
  public List<MusicRoomEntry> getCurrentEntries() { return currentEntries; }
  /** Returns the index of the selected track. */
  public int getSelectedIndex() { return selectedIndex; }
  /** Returns the track that was started here, or {@code null} if there is none. */
  public MusicRoomEntry getNowPlaying() { return nowPlaying; }
  /**
   * Returns whether a track was started here and not stopped since. It stays {@code true} when the track
   * reaches its end.
   */
  public boolean isPlaying() { return playing; }

  /** Returns whether the player has unlocked a track. */
  public boolean isUnlocked(MusicRoomEntry entry) {
    return registry.isUnlocked(entry, persistentStore);
  }

  // --- Navigation ---

  /** Moves the selection without going past the ends of the list. */
  public void moveSelection(int delta) {
    if (currentEntries.isEmpty()) return;
    selectedIndex = Math.max(0, Math.min(selectedIndex + delta, currentEntries.size() - 1));
  }

  /** Shows the next category, starting over after the last. */
  public void nextCategory() {
    if (categories.size() <= 1) return;
    categoryIndex = (categoryIndex + 1) % categories.size();
    onCategoryChanged();
  }

  /** Shows the previous category, continuing with the last before the first. */
  public void prevCategory() {
    if (categories.size() <= 1) return;
    categoryIndex = (categoryIndex - 1 + categories.size()) % categories.size();
    onCategoryChanged();
  }

  /** Plays the selected track if it is unlocked. */
  public void activateSelected() {
    if (selectedIndex < 0 || selectedIndex >= currentEntries.size()) return;
    MusicRoomEntry entry = currentEntries.get(selectedIndex);
    if (!isUnlocked(entry)) return;
    playTrack(entry);
  }

  /** Stops the music, even if it wasn't started here. */
  public void stopPlayback() {
    if (audio != null) audio.stopBgm();
    nowPlaying = null;
    playing = false;
  }

  /** Stops the music and leaves the music room. */
  public void back() {
    stopPlayback();
    if (engine != null) engine.scenes().pop();
  }

  // --- Lifecycle ---

  @Override
  public void update(long deltaMs) {
    // Future: track playback progress for visualizer
  }

  @Override
  public void onEnter() {
    rebuildCategories();
  }

  @Override
  public void onExit() {
    stopPlayback();
  }

  // --- Internal ---

  /** Plays a track once from its beginning. Does nothing without audio. */
  private void playTrack(MusicRoomEntry entry) {
    if (audio == null || entry == null) return;
    audio.playBgm(entry.audioPath(), false);
    nowPlaying = entry;
    playing = true;
  }

  /**
   * Reads the categories from the registry and selects the first track of the current one. Its index is reduced
   * if there are fewer categories now.
   */
  private void rebuildCategories() {
    Map<String, List<MusicRoomEntry>> cats = registry.byCategory();
    categories = new ArrayList<>(cats.keySet());
    if (categories.isEmpty()) {
      currentEntries = new ArrayList<>();
    } else {
      categoryIndex = Math.min(categoryIndex, categories.size() - 1);
      currentEntries = new ArrayList<>(cats.getOrDefault(categories.get(categoryIndex), List.of()));
    }
    selectedIndex = 0;
  }

  /** Shows the category that was chosen and selects its first track. */
  private void onCategoryChanged() {
    Map<String, List<MusicRoomEntry>> cats = registry.byCategory();
    currentEntries = new ArrayList<>(cats.getOrDefault(categories.get(categoryIndex), List.of()));
    selectedIndex = 0;
  }
}
