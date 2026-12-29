package com.jvn.core.menu.gallery;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.jvn.core.engine.Engine;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnPersistentStore;

/**
 * The screen with the images that a player has unlocked. It shows the images of one category at a time in
 * pages, and a selected image in full.
 *
 * <p>The scene holds the selection, and the platform's renderer draws it and passes on the input. Locked images
 * are part of the pages, so that the player sees that there are more.
 */
public class GalleryScene implements Scene {
  private final Engine engine;
  private final VnPersistentStore persistentStore;
  private final GalleryRegistry registry;

  private List<String> categories = new ArrayList<>();
  private int categoryIndex = 0;
  private List<GalleryEntry> currentEntries = new ArrayList<>();
  private int selectedIndex = 0;
  private int columns = 4;
  private int page = 0;
  private int pageSize = 12; // columns * rows (e.g. 4×3)

  // Fullscreen CG viewer
  private boolean viewingFullscreen = false;
  private GalleryEntry fullscreenEntry = null;

  /**
   * Creates the gallery with the images from the default file.
   *
   * @param engine used to leave the screen; may be {@code null}
   * @param persistentStore what the player has unlocked; {@code null} reads it from the game's usual file
   */
  public GalleryScene(Engine engine, VnPersistentStore persistentStore) {
    this(engine, persistentStore, GalleryRegistry.load());
  }

  /**
   * Creates the gallery screen.
   *
   * @param engine used to leave the screen; may be {@code null}
   * @param persistentStore what the player has unlocked; {@code null} reads it from the game's usual file
   * @param registry the images; {@code null} loads the default file
   */
  public GalleryScene(Engine engine, VnPersistentStore persistentStore, GalleryRegistry registry) {
    this.engine = engine;
    this.persistentStore = persistentStore != null ? persistentStore : new VnPersistentStore();
    this.registry = registry != null ? registry : GalleryRegistry.load();
    rebuildCategories();
  }

  // --- Accessors for renderer ---

  /** Returns all images of the gallery. */
  public GalleryRegistry getRegistry() { return registry; }
  /** Returns what the player has unlocked, never {@code null}. */
  public VnPersistentStore getPersistentStore() { return persistentStore; }
  /** Returns the names of the categories. */
  public List<String> getCategories() { return categories; }
  /** Returns the index of the current category. */
  public int getCategoryIndex() { return categoryIndex; }
  /** Returns the name of the current category, or an empty string if there are none. */
  public String getCurrentCategory() { return categories.isEmpty() ? "" : categories.get(categoryIndex); }
  /** Returns the entries of the current category on all pages, locked ones included. */
  public List<GalleryEntry> getCurrentEntries() { return currentEntries; }
  /** Returns the index of the selected entry on the current page. */
  public int getSelectedIndex() { return selectedIndex; }
  /** Returns the number of images in a row. */
  public int getColumns() { return columns; }
  /** Returns the current page, starting at 0. */
  public int getPage() { return page; }
  /** Returns the number of images on a page. */
  public int getPageSize() { return pageSize; }
  /** Returns whether an image is shown in full. */
  public boolean isViewingFullscreen() { return viewingFullscreen; }
  /** Returns the image that is shown in full, or {@code null} if there is none. */
  public GalleryEntry getFullscreenEntry() { return fullscreenEntry; }

  /** Returns the number of pages in the current category, at least 1. */
  public int getPageCount() {
    return currentEntries.isEmpty() ? 1 : (int) Math.ceil((double) currentEntries.size() / pageSize);
  }

  /** Returns the entries on the current page, locked ones included. */
  public List<GalleryEntry> getPageEntries() {
    int start = page * pageSize;
    int end = Math.min(start + pageSize, currentEntries.size());
    if (start >= currentEntries.size()) return List.of();
    return currentEntries.subList(start, end);
  }

  /** Returns whether the player has unlocked an entry. */
  public boolean isUnlocked(GalleryEntry entry) {
    return registry.isUnlocked(entry, persistentStore);
  }

  /** Returns the number of images in all categories. */
  public int getTotalCount() { return registry.entries().size(); }
  /** Returns how many images the player has unlocked in all categories. */
  public int getUnlockedCount() { return registry.unlockedCount(persistentStore); }

  // --- Navigation ---

  /**
   * Moves the selection within the page without going past its ends. Does nothing while an image is shown in
   * full.
   */
  public void moveSelection(int delta) {
    if (viewingFullscreen) return;
    int count = getPageEntries().size();
    if (count <= 0) return;
    selectedIndex = Math.max(0, Math.min(selectedIndex + delta, count - 1));
  }

  /** Moves the selection by whole rows. It stops at the first or last entry of the page. */
  public void moveSelectionRow(int rowDelta) {
    moveSelection(rowDelta * columns);
  }

  /** Goes to the next page, if there is one, and selects its first entry. */
  public void nextPage() {
    if (page < getPageCount() - 1) {
      page++;
      selectedIndex = 0;
    }
  }

  /** Goes to the previous page, if there is one, and selects its first entry. */
  public void prevPage() {
    if (page > 0) {
      page--;
      selectedIndex = 0;
    }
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

  /** Shows the selected image in full if it is unlocked. If an image is already shown, this closes it. */
  public void activateSelected() {
    if (viewingFullscreen) {
      closeFullscreen();
      return;
    }
    List<GalleryEntry> pageEntries = getPageEntries();
    if (selectedIndex < 0 || selectedIndex >= pageEntries.size()) return;
    GalleryEntry entry = pageEntries.get(selectedIndex);
    if (isUnlocked(entry)) {
      viewingFullscreen = true;
      fullscreenEntry = entry;
    }
  }

  /** Closes the image that is shown in full. */
  public void closeFullscreen() {
    viewingFullscreen = false;
    fullscreenEntry = null;
  }

  /** Closes the image shown in full or, if there is none, leaves the gallery. */
  public void back() {
    if (viewingFullscreen) {
      closeFullscreen();
      return;
    }
    if (engine != null) engine.scenes().pop();
  }

  // --- Lifecycle ---

  @Override
  public void update(long deltaMs) {
    // No animation needed for now
  }

  /** Goes back to the first page of the current category. */
  @Override
  public void onEnter() {
    rebuildCategories();
  }

  // --- Internal ---

  /**
   * Reads the categories from the registry and shows the first page of the current one. Its index is reduced if
   * there are fewer categories now.
   */
  private void rebuildCategories() {
    Map<String, List<GalleryEntry>> cats = registry.byCategory();
    categories = new ArrayList<>(cats.keySet());
    if (categories.isEmpty()) {
      currentEntries = new ArrayList<>();
    } else {
      categoryIndex = Math.min(categoryIndex, categories.size() - 1);
      currentEntries = new ArrayList<>(cats.getOrDefault(categories.get(categoryIndex), List.of()));
    }
    page = 0;
    selectedIndex = 0;
  }

  /** Shows the first page of the category that was chosen. */
  private void onCategoryChanged() {
    Map<String, List<GalleryEntry>> cats = registry.byCategory();
    currentEntries = new ArrayList<>(cats.getOrDefault(categories.get(categoryIndex), List.of()));
    page = 0;
    selectedIndex = 0;
  }
}
