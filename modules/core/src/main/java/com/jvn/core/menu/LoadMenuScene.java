package com.jvn.core.menu;

import static com.jvn.core.menu.MenuSceneText.resolveDisplayText;
import static com.jvn.core.menu.MenuSceneText.summarizeRpgState;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.engine.Engine;
import com.jvn.core.localization.Localization;
import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuActionType;
import com.jvn.core.menu.config.MenuLayoutSpec;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import com.jvn.core.scene.Scene;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnScenarioLoader;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnEntryScriptResolver;
import com.jvn.core.vn.save.VnSaveData;
import com.jvn.core.vn.save.VnSaveManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The menu for loading saves. It lists the newest saves first, in pages, and lets the player mark favorites.
 * If several games share a save folder, only saves of the current script are listed.
 *
 * <p>A save that can't be read is still listed if it surely belongs to this game, so that the player can
 * delete it.
 */
public class LoadMenuScene implements Scene {
  private static final Logger LOG = LoggerFactory.getLogger(LoadMenuScene.class);
  /** File in the save folder that holds the names of the favorites, separated by commas. */
  private static final String FAVORITES_FILE_NAME = ".load-favorites.properties";
  private static final String FAVORITES_PROPERTY = "favorites";
  private final Engine engine;
  private final VnSaveManager saveManager;
  private final String defaultScriptName;
  private final com.jvn.core.vn.VnSettings settingsModel;
  private final AudioFacade audio;
  private final MenuProfile menuProfile;
  private final MenuScreenSpec menuScreen;
  private final MenuLayoutSpec menuLayout;
  private final VnScenarioLoader scenarioLoader = new VnScenarioLoader();
  private final MenuNavigation navigation;
  private final List<String> saves = new ArrayList<>();
  /** What the listed saves contain, read once per refresh because the menu shows it on every frame. */
  private final Map<String, VnSaveData> contents = new HashMap<>();
  /** Why listed saves can't be loaded, by name. Such saves have no entry in {@link #contents}. */
  private final Map<String, SaveProblem> problems = new HashMap<>();
  private final Set<String> recoverable = new HashSet<>();
  /** Preview images that were already looked up, by save name. {@code null} is stored for a save without one. */
  private final Map<String, String> previewImages = new HashMap<>();
  private final Set<String> favorites = new HashSet<>();
  /** The start script in the form that is used for comparing; identifies the saves of this game. */
  private final String scopedScriptName;
  /** The scenario id of the start script, or {@code null} if it couldn't be loaded. */
  private final String scopedScenarioId;
  private VnScene gameplayVnScene;
  private boolean favoritesOnly = false;
  private int selected = -1;
  /** Shown in place of the hints until the selection changes or a save loads. */
  private String loadError;

  /**
   * Creates the menu with the game's own menus.
   *
   * @param saveManager where the saves are; must not be {@code null}
   * @param settingsModel the player's settings; {@code null} means defaults
   * @param audio may be {@code null}
   */
  public LoadMenuScene(Engine engine, VnSaveManager saveManager, String defaultScriptName, com.jvn.core.vn.VnSettings settingsModel, AudioFacade audio) {
    this(engine, saveManager, defaultScriptName, settingsModel, audio, null);
  }

  /**
   * Creates the menu and reads the saves.
   *
   * @param saveManager where the saves are; must not be {@code null}
   * @param defaultScriptName script used to start a new game and to recognize the saves of this game; a
   *     default is found if it is blank
   * @param settingsModel the player's settings; {@code null} means defaults
   * @param audio may be {@code null}
   * @param profile the game's menus; {@code null} loads them from the assets
   */
  public LoadMenuScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      com.jvn.core.vn.VnSettings settingsModel,
      AudioFacade audio,
      MenuProfile profile
  ) {
    this.engine = engine;
    this.saveManager = saveManager;
    String resolvedDefault = VnEntryScriptResolver.resolveEntryScript(defaultScriptName, null);
    this.defaultScriptName = resolvedDefault == null ? "story/prologue.vns" : resolvedDefault;
    this.settingsModel = settingsModel == null ? new com.jvn.core.vn.VnSettings() : settingsModel;
    this.audio = audio;
    this.menuProfile = MenuProfileLoader.loadIfNull(profile);
    this.menuScreen = menuProfile.screen("load");
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
    this.navigation = new MenuNavigation(
        engine, "load", menuProfile, this.settingsModel, this.saveManager, this.defaultScriptName, () -> audio);
    this.scopedScriptName = normalizeScriptName(this.defaultScriptName);
    this.scopedScenarioId = resolveScenarioIdForScript(this.defaultScriptName);
    loadFavoritesFromDisk();
    refresh();
  }

  /** Why a listed save cannot be loaded. */
  private enum SaveProblem {
    INCOMPATIBLE("incompatible game data", "This save requires game data that this version cannot load."),
    DAMAGED("damaged", "Could not load this save. The file may be damaged."),
    NEWER("needs a newer version", "This save was made with a newer version of the game engine."),
    UNAVAILABLE("cannot be opened", "Could not open this save. Another program may be using the file.");

    /** Short text shown after the name of the save. */
    private final String label;
    /** Explanation shown when the player tries to load it. */
    private final String message;

    /** Creates a problem. Both texts are English and are translated when they are shown. */
    SaveProblem(String label, String message) {
      this.label = label;
      this.message = message;
    }

    /**
     * Finds the problem that an exception stands for. Exceptions of the file system count as
     * {@code UNAVAILABLE}, and everything that isn't recognized as {@code DAMAGED}.
     */
    static SaveProblem of(Exception e) {
      if (e instanceof VnSaveManager.NewerSaveException) return NEWER;
      if (e instanceof java.io.InvalidClassException || e instanceof ClassNotFoundException
          || e.getCause() instanceof ClassNotFoundException) return INCOMPATIBLE;
      return e instanceof FileSystemException || e instanceof FileNotFoundException ? UNAVAILABLE : DAMAGED;
    }
  }

  /** Returns the contents of the selected save, or {@code null} if none is selected or it can't be read. */
  private VnSaveData selectedSave() {
    String name = getSelectedName();
    return name == null ? null : contents.get(name);
  }

  /** The names to show, in the order of {@link #getSaves()}. Saves that cannot be loaded are marked. */
  public List<String> getDisplayNames() {
    List<String> names = new ArrayList<>(saves.size());
    for (String name : saves) {
      SaveProblem problem = problems.get(name);
      if (problem == null) names.add(name);
      else names.add(name + " (" + Localization.translateText(
          recoverable.contains(name) ? "damaged, backup available" : problem.label) + ")");
    }
    return names;
  }

  /** Returns when the selected save was made, or {@code null} if none is selected or it can't be read. */
  public Long getSelectedTimestamp() {
    VnSaveData data = selectedSave();
    return data == null ? null : data.getSaveTimestamp();
  }

  /** Returns the scenario of the selected save, or {@code null} if none is selected or it can't be read. */
  public String getSelectedScenarioId() {
    VnSaveData data = selectedSave();
    return data == null ? null : data.getScenarioId();
  }

  /**
   * Returns the story position of the selected save, or {@code null} if none is selected or it can't be read.
   */
  public Integer getSelectedNodeIndex() {
    VnSaveData data = selectedSave();
    return data == null ? null : data.getCurrentNodeIndex();
  }

  /**
   * Reads all saves again and keeps the selected one selected if it is still there. This accesses the disk.
   */
  public void refresh() {
    String selectedName = selected >= 0 && selected < saves.size() ? saves.get(selected) : null;
    saves.clear();
    contents.clear();
    problems.clear();
    recoverable.clear();
    loadError = null;
    previewImages.clear();
    List<String> names = new ArrayList<>(saveManager.listSaves());
    favorites.retainAll(names);
    boolean gameScoped = saveManager.isGameScoped();
    List<String> filtered = new ArrayList<>();
    try {
      var times = new HashMap<String, Long>();
      for (String n : names) {
        try {
          VnSaveData d = saveManager.load(n);
          times.put(n, d.getSaveTimestamp());
          if (gameScoped || matchesCurrentScope(d)) {
            if (!favoritesOnly || favorites.contains(n)) {
              filtered.add(n);
              contents.put(n, d);
            }
          }
        } catch (Exception e) {
          WarnOnce.warn("Save " + n + " could not be read: " + e);
          // In a folder shared by several games, there is no way to tell whether an unreadable save is from this one.
          if (gameScoped && (!favoritesOnly || favorites.contains(n))) {
            filtered.add(n);
            SaveProblem problem = SaveProblem.of(e);
            problems.put(n, problem);
            if (problem == SaveProblem.DAMAGED && saveManager.canRecover(n)) recoverable.add(n);
            times.put(n, saveManager.lastModified(n));
          }
        }
      }
      filtered.sort(Comparator.comparing((String n) -> times.getOrDefault(n, 0L)).reversed());
    } catch (Exception e) {
      // reason: timestamp-based sort is best-effort; unsorted list is a safe fallback
      LOG.warn("Save list sort failed, falling back to insertion order", e);
    }
    saves.addAll(filtered);
    if (selectedName != null) {
      int idx = saves.indexOf(selectedName);
      if (idx >= 0) {
        selected = idx;
        return;
      }
    }
    selected = saves.isEmpty() ? -1 : Math.max(0, Math.min(selected, saves.size() - 1));
  }

  /** Returns the live list of the names of the saves that are listed. */
  public List<String> getSaves() { return saves; }
  /** Returns the index of the selected save, or -1 if none is selected. */
  public int getSelected() { return selected; }
  /** Returns where the saves are. */
  public VnSaveManager getSaveManager() { return saveManager; }
  /** Returns the script that a new game starts with. */
  public String getDefaultScriptName() { return defaultScriptName; }
  /** Returns the player's settings. */
  public com.jvn.core.vn.VnSettings getSettingsModel() { return settingsModel; }
  /** Returns the audio, or {@code null} if there is none. */
  public AudioFacade getAudioFacade() { return audio; }
  /** Returns the story that is shown behind the menu, or {@code null} if there is none. */
  public VnScene getGameplayVnScene() { return gameplayVnScene; }
  /** Sets the story that is shown behind the menu, and returns this menu. */
  public LoadMenuScene withGameplayVnScene(VnScene scene) {
    this.gameplayVnScene = scene;
    return this;
  }
  /** Returns the number of saves that are listed. */
  public int getItemCount() { return saves.size(); }
  /** Returns whether only favorites are listed. */
  public boolean isFavoritesOnly() { return favoritesOnly; }

  /** Returns the number of saves on a page. If the layout sets no limit, all saves are on one page. */
  public int getPageSize() {
    Integer configured = menuLayout != null ? menuLayout.maxVisibleItems() : null;
    return configured != null && configured > 0 ? configured : Math.max(1, saves.size());
  }

  /** Returns the number of pages, at least 1. */
  public int getPageCount() {
    if (saves.isEmpty()) return 1;
    int pageSize = getPageSize();
    return Math.max(1, (saves.size() + pageSize - 1) / pageSize);
  }

  /** Returns the page with the selected save, starting at 0. */
  public int getCurrentPageIndex() {
    if (saves.isEmpty()) return 0;
    int pageSize = getPageSize();
    int maxPage = Math.max(0, getPageCount() - 1);
    return Math.max(0, Math.min(maxPage, selected / pageSize));
  }

  /** Returns the index of the first save on the current page. */
  public int getVisibleStartIndex() {
    int pageSize = getPageSize();
    int start = getCurrentPageIndex() * pageSize;
    return Math.max(0, Math.min(start, Math.max(0, saves.size() - 1)));
  }

  /** Returns the number of saves on the current page. */
  public int getVisibleCount() {
    if (saves.isEmpty()) return 0;
    int start = getVisibleStartIndex();
    return Math.max(0, Math.min(getPageSize(), saves.size() - start));
  }

  /** Returns the current page as a scroll position from 0 (first) to 1 (last). */
  public double getPageProgress01() {
    int pages = getPageCount();
    if (pages <= 1) return 0.0;
    return (double) getCurrentPageIndex() / (double) (pages - 1);
  }

  /** Goes forward or back by a number of pages without passing the first or last. */
  public void movePage(int deltaPages) {
    if (deltaPages == 0) return;
    setPageIndex(getCurrentPageIndex() + deltaPages);
  }

  /**
   * Goes to a page, limited to the existing ones, and keeps the selection at the same place on the page if
   * possible.
   */
  public void setPageIndex(int pageIndex) {
    if (saves.isEmpty()) {
      selected = -1;
      return;
    }
    int pages = getPageCount();
    int pageSize = getPageSize();
    int clampedPage = Math.max(0, Math.min(pageIndex, pages - 1));
    int local = Math.max(0, Math.min(pageSize - 1, selected % pageSize));
    int next = clampedPage * pageSize + local;
    if (next >= saves.size()) next = clampedPage * pageSize;
    setSelected(next);
  }

  /** Goes to the page nearest to a scroll position from 0 to 1. Used for dragging the scroll bar. */
  public void setPageFromProgress01(double progress01) {
    int pages = getPageCount();
    if (pages <= 1) return;
    double t = progress01;
    if (Double.isNaN(t) || Double.isInfinite(t)) t = 0.0;
    if (t < 0.0) t = 0.0;
    if (t > 1.0) t = 1.0;
    int targetPage = (int) Math.round(t * (pages - 1));
    setPageIndex(targetPage);
  }

  /** Returns whether a listed save is a favorite; {@code false} for an invalid index. */
  public boolean isFavoriteAt(int index) {
    if (index < 0 || index >= saves.size()) return false;
    return favorites.contains(saves.get(index));
  }

  /**
   * Marks or unmarks a save as a favorite and stores that on disk.
   *
   * @return whether it is a favorite now; {@code false} if the index is invalid
   */
  public boolean toggleFavoriteAt(int index) {
    if (index < 0 || index >= saves.size()) return false;
    String name = saves.get(index);
    if (name == null || name.isBlank()) return false;
    boolean nowFavorite;
    if (favorites.contains(name)) {
      favorites.remove(name);
      nowFavorite = false;
    } else {
      favorites.add(name);
      nowFavorite = true;
    }
    saveFavoritesToDisk();
    if (favoritesOnly) {
      refresh();
    }
    return nowFavorite;
  }

  /**
   * Marks or unmarks the selected save as a favorite.
   *
   * @return whether it is a favorite now
   */
  public boolean toggleFavoriteSelected() {
    return toggleFavoriteAt(selected);
  }

  /** Switches between all saves and favorites. */
  public void toggleFavoritesOnly() {
    favoritesOnly = !favoritesOnly;
    refresh();
  }

  /** Returns the layout of the menu. */
  public MenuLayoutSpec getMenuLayout() { return menuLayout; }
  /** Returns the menu as it is configured. */
  public MenuScreenSpec getMenuScreen() { return menuScreen; }
  /** Returns the default style of the menu's items. */
  public MenuStyleSpec getDefaultMenuStyle() { return menuProfile.style(menuScreen.defaultStyleId()); }

  /**
   * Returns the style of a list row. Rows without a menu item of their own use the {@code save_slot} item's
   * style.
   */
  public MenuStyleSpec getStyleForIndex(int idx) {
    if (idx < 0) return menuProfile.style(menuScreen.defaultStyleId());
    if (idx < menuScreen.items().size()) {
      var item = menuScreen.items().get(idx);
      String styleId = (item != null && item.styleId() != null && !item.styleId().isBlank())
          ? item.styleId()
          : menuScreen.defaultStyleId();
      return menuProfile.style(styleId);
    }
    MenuStyleSpec slotStyle = MenuItemLookup.styleForItemId(menuProfile, menuScreen, "save_slot", "slot", "entry");
    if (slotStyle != null) return slotStyle;
    if (!menuScreen.items().isEmpty()) {
      var repeated = menuScreen.items().get(Math.floorMod(idx, menuScreen.items().size()));
      String styleId = (repeated != null && repeated.styleId() != null && !repeated.styleId().isBlank())
          ? repeated.styleId()
          : menuScreen.defaultStyleId();
      return menuProfile.style(styleId);
    }
    return menuProfile.style(menuScreen.defaultStyleId());
  }

  /** Returns the title in the player's language. */
  public String getDisplayTitle() {
    String t = resolveDisplayText(menuScreen.titleText());
    String resolved = t != null ? t : Localization.t("load.title");
    return !resolved.isBlank() && "load journey".equalsIgnoreCase(resolved.trim()) ? "Load Save" : resolved;
  }

  /** Returns the subtitle in the player's language, or {@code null} if there is none. */
  public String getDisplaySubtitle() {
    return resolveDisplayText(menuScreen.subtitleText());
  }

  /** Returns the key hints in the player's language or, after a failed attempt to load, the error message. */
  public String getDisplayHints() {
    if (loadError != null) return loadError;
    if (recoverable.contains(getSelectedName())) {
      return Localization.translateText("Open this slot to restore its backup.");
    }
    String t = resolveDisplayText(menuScreen.hintsText());
    if (t == null) {
      return Localization.t("common.select") + ": Enter    " + Localization.t("common.back") + ": Esc    "
          + Localization.t("load.delete") + ": Delete    " + Localization.t("load.rename") + ": R";
    }
    return t;
  }

  /** Returns whether the selection continues at the other end of the list. */
  public boolean wrapsSelection() { return menuScreen.wrapSelection(); }

  /**
   * Moves the selection by a number of saves. Whether it continues at the other end depends on the menu. This
   * also clears the error message.
   */
  public void moveSelection(int delta) {
    loadError = null;
    if (saves.isEmpty()) return;
    if (selected < 0 || selected >= saves.size()) {
      selected = delta < 0 ? Math.max(0, saves.size() - 1) : 0;
      return;
    }
    int count = saves.size();
    if (menuScreen.wrapSelection()) {
      selected = (selected + delta + count) % count;
    } else {
      selected = Math.max(0, Math.min(selected + delta, count - 1));
    }
  }
  /** Selects a save. An index beyond the end selects the last one, and a negative index selects none. */
  public void setSelected(int idx) {
    if (idx != selected) loadError = null;
    int count = saves.size();
    if (count <= 0) { selected = -1; return; }
    if (idx < 0) { selected = -1; return; }
    selected = Math.max(0, Math.min(idx, count - 1));
  }

  /** Returns what activating a save does. It is the same for all saves and usually loads the save. */
  public MenuActionSpec getSelectedAction() {
    MenuActionSpec action = MenuItemLookup.actionForItemId(menuScreen, "save_slot", "slot", "entry");
    return action != null ? action : new MenuActionSpec(MenuActionType.LOAD_MENU, null);
  }

  /**
   * Returns the menu item that describes a list row, or {@code null}. Rows without an item of their own use
   * the {@code save_slot} item.
   */
  public MenuItemSpec getMenuItemSpec(int idx) {
    if (idx < 0) return null;
    if (idx < menuScreen.items().size()) {
      return menuScreen.items().get(idx);
    }
    MenuItemSpec template = MenuItemLookup.itemForItemId(menuScreen, "save_slot", "slot", "entry");
    if (template != null) return template;
    if (!menuScreen.items().isEmpty()) {
      return menuScreen.items().get(Math.floorMod(idx, menuScreen.items().size()));
    }
    return null;
  }

  /**
   * Runs the menu's action, giving the game's own menu action handler the first chance for custom ones.
   *
   * @return whether the action was handled
   */
  public boolean activateSelected() {
    return activateSelected(null);
  }

  /** The caller may offer recovery. Without explicit confirmation the slot stays unchanged. */
  public boolean activateSelected(java.util.function.Predicate<String> confirmRecovery) {
    MenuActionSpec action = getSelectedAction();
    if (navigation.runCustomAction(action, selectedItemId())) {
      return true;
    }
    return switch (action.type()) {
      case LOAD_MENU -> {
        String name = getSelectedName();
        if (confirmRecovery != null && recoverable.contains(name)) {
          if (confirmRecovery.test(name) && name.equals(getSelectedName())) recoverSelected(name);
        } else {
          loadSelected();
        }
        yield true;
      }
      case NEW_GAME -> {
        navigation.startStory(defaultScriptName);
        yield true;
      }
      case RUN_SCRIPT -> {
        navigation.startStory(action.target());
        yield true;
      }
      case SETTINGS_MENU -> {
        navigation.openSettings(action.target());
        yield true;
      }
      case OPEN_MENU -> {
        navigation.openMenu(action.target());
        yield true;
      }
      case MAIN_MENU -> {
        navigation.openMenu("main");
        yield true;
      }
      case SAVE_MENU -> {
        navigation.openSaveMenu();
        yield true;
      }
      case BACK -> {
        if (engine != null) {
          engine.scenes().pop();
        }
        yield true;
      }
      case QUIT -> {
        if (navigation.openQuitConfirmation(action.target()) == null && engine != null) {
          engine.stop();
        }
        yield true;
      }
      case NOOP -> true;
      default -> true;
    };
  }

  private void recoverSelected(String name) {
    try {
      saveManager.recoverSave(name);
      refresh();
      loadError = Localization.translateText("Backup restored. Select again to load.");
    } catch (Exception e) {
      LOG.warn("Could not restore the backup for {}", name, e);
      refresh();
      loadError = Localization.translateText("Could not restore this backup.");
    }
  }

  /**
   * Returns the id of the menu item that describes the selected row. Without a selection it is that of the
   * first row. Returns {@code null} if the menu has no items.
   */
  private String selectedItemId() {
    MenuItemSpec item = getMenuItemSpec(selected);
    if (item == null) item = getMenuItemSpec(0);
    return item == null ? null : item.id();
  }

  /** Returns the path of the folder with the saves. */
  public String getSaveDirectory() { return saveManager.getSaveDirectory(); }
  /** Returns the name of the selected save, or {@code null}. */
  public String getSelectedName() {
    if (saves.isEmpty() || selected < 0 || selected >= saves.size()) return null;
    return saves.get(selected);
  }
  /** Returns a line about the party in the selected save, or {@code null} if there is none. */
  public String getSelectedRpgSummary() {
    VnSaveData data = selectedSave();
    if (data == null) return null;
    try {
      return summarizeRpgState(data.getRpgState());
    } catch (Exception e) {
      WarnOnce.warn("The party summary of save " + getSelectedName() + " could not be shown: " + e);
      return null;
    }
  }

  /**
   * Deletes the selected save from disk without asking.
   *
   * @return whether it was deleted
   */
  public boolean deleteSelected() {
    if (saves.isEmpty() || selected < 0 || selected >= saves.size()) return false;
    String name = saves.get(selected);
    boolean ok = saveManager.deleteSave(name);
    if (ok && name != null) {
      favorites.remove(name);
      saveFavoritesToDisk();
    }
    refresh();
    if (!ok) loadError = Localization.translateText("Could not delete this save.");
    return ok;
  }

  /**
   * Renames the selected save and keeps its favorite mark.
   *
   * @return {@code false} if nothing is selected, the name is blank or taken, or the file can't be renamed
   */
  public boolean renameSelected(String newName) {
    if (saves.isEmpty() || selected < 0 || selected >= saves.size() || newName == null || newName.isBlank()) return false;
    String old = saves.get(selected);
    boolean ok = saveManager.renameSave(old, newName);
    if (ok) {
      String oldSanitized = sanitizeSaveName(old);
      String newSanitized = sanitizeSaveName(newName);
      if (oldSanitized != null && newSanitized != null && favorites.remove(oldSanitized)) {
        favorites.add(newSanitized);
      }
      saveFavoritesToDisk();
    }
    refresh();
    return ok;
  }

  /**
   * Try to provide a preview image path for the selected save.
   * Uses the currentBackgroundId from the saved data and maps it via the scenario's backgrounds.
   * Returns a classpath resource path (e.g., game/images/bg_room.png) or null when there is none.
   */
  public String getSelectedPreviewImagePath() {
    VnSaveData data = selectedSave();
    if (data == null) return null;
    String name = getSelectedName();
    if (!previewImages.containsKey(name)) previewImages.put(name, findPreviewImage(data));
    return previewImages.get(name);
  }

  /**
   * Finds the image of the background that a save shows. For that, it loads the story that the save belongs to.
   *
   * @return the path of the image, or {@code null} if the save has no background or the story doesn't know it
   */
  private String findPreviewImage(VnSaveData data) {
    String bgId = data.getCurrentBackgroundId();
    if (bgId == null) return null;
    String scenId = data.getScenarioId();
    String script = scenId != null ? resolveScriptForScenarioId(scenId) : null;
    VnScenario scen = loadScenario(script != null ? script : defaultScriptName);
    if (scen == null) return null;
    com.jvn.core.vn.VnBackground bg = scen.getBackground(bgId);
    return bg != null ? bg.getImagePath() : null;
  }

  /**
   * Loads the selected save and shows its story. If that fails, the menu stays open and {@link
   * #getDisplayHints()} gives the reason.
   */
  public void loadSelected() {
    if (saves.isEmpty() || selected < 0 || selected >= saves.size()) return;
    String name = saves.get(selected);
    loadError = null;
    try {
      VnSaveData data = saveManager.load(name);
      String script = data.getScriptName();
      if (script == null || script.isBlank()) {
        String scenId = data.getScenarioId();
        script = scenId != null ? resolveScriptForScenarioId(scenId) : null;
      }
      if (script == null) {
        LOG.warn("Could not resolve script from save data, falling back to {}", defaultScriptName);
        script = defaultScriptName;
      }
      VnScenario scenario = loadScenario(script);
      VnScene scene = new VnScene(scenario);
      scene.getState().setSourceScriptName(script);
      navigation.connect(scene);
      saveManager.applyToState(data, scene.getState());
      navigation.applyVolumes(scene);
      if (!scene.restoreMusic()) MenuAudioLifecycle.beginGameplay(engine, audio);
      engine.scenes().push(scene);
    } catch (Exception e) {
      LOG.error("Could not load save {}", name, e);
      loadError = Localization.translateText(SaveProblem.of(e).message);
    }
  }

  /**
   * Returns whether a save belongs to this game. It is enough if either the script or the scenario id is the
   * same as that of the start script.
   */
  private boolean matchesCurrentScope(VnSaveData data) {
    if (data == null) return false;
    String saveScriptName = normalizeScriptName(data.getScriptName());
    String saveScenarioId = TextValues.trimOr(data.getScenarioId(), null);
    boolean scriptMatch = saveScriptName != null && scopedScriptName != null && saveScriptName.equals(scopedScriptName);
    boolean scenarioMatch = saveScenarioId != null && scopedScenarioId != null && saveScenarioId.equals(scopedScenarioId);
    return scriptMatch || scenarioMatch;
  }

  /**
   * Loads a script to find out its scenario id. Returns {@code null} for a blank name or if the script can't be
   * loaded.
   */
  private String resolveScenarioIdForScript(String scriptName) {
    String scopedScript = normalizeScriptName(scriptName);
    if (scopedScript == null) return null;
    try {
      VnScenario scenario = scenarioLoader.load(scopedScript);
      return scenario == null ? null : TextValues.trimOr(scenario.getId(), null);
    } catch (Exception e) {
      LOG.debug("Could not resolve scenario ID for script '{}': {}", scopedScript, e.toString());
      return null;
    }
  }

  /**
   * Loads a story. If that fails, the reason is logged and a short story that tells the player about it is
   * returned.
   */
  private VnScenario loadScenario(String scriptName) {
    try {
      return scenarioLoader.load(scriptName);
    } catch (Exception e) {
      LOG.warn("Failed to load script '{}': {}", scriptName, e.toString());
      return MenuScenarioFallbacks.missingScriptScenario(scriptName, e);
    }
  }

  /**
   * Searches the scripts of the game for the one that declares a scenario id with {@code @scenario}. Only the
   * first 50 lines of each script are read, and only the first declaration in it counts. Scripts that can't be
   * read are skipped.
   *
   * @return path of the script, or {@code null} if none declares the id
   */
  private String resolveScriptForScenarioId(String scenarioId) {
    try {
      AssetCatalog assets = new AssetCatalog();
      List<String> scripts = assets.listScripts();
      Pattern p = Pattern.compile("^@scenario\\s+(.+)$");
      for (String s : scripts) {
        try (InputStream in = assets.open(AssetType.SCRIPT, s);
             BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
          String line;
          int lines = 0;
          while ((line = br.readLine()) != null && lines++ < 50) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            Matcher m = p.matcher(line);
            if (m.matches()) {
              String id = m.group(1);
              if (scenarioId.equals(id)) return s;
              break;
            }
          }
        } catch (Exception e) {
          LOG.debug("Failed to inspect script {}: {}", s, e.toString());
        }
      }
    } catch (Exception e) {
      LOG.warn("Failed to resolve script for scenarioId {}: {}", scenarioId, e.toString());
    }
    return null;
  }

  @Override
  public void update(long deltaMs) { }

  /**
   * Returns the form of a script name that is used for comparing, see
   * {@link VnEntryScriptResolver#normalizeScriptKey}.
   */
  private static String normalizeScriptName(String scriptName) {
    return VnEntryScriptResolver.normalizeScriptKey(scriptName);
  }

  /** Returns the file with the favorites, or {@code null} if there is no save folder. */
  private Path favoritesFilePath() {
    try {
      String dir = saveManager != null ? saveManager.getSaveDirectory() : null;
      if (dir == null || dir.isBlank()) return null;
      return Paths.get(dir).resolve(FAVORITES_FILE_NAME);
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Reads the favorites. A missing file means that there are none. If reading fails, this is only logged for
   * debugging.
   */
  private void loadFavoritesFromDisk() {
    favorites.clear();
    Path path = favoritesFilePath();
    if (path == null || !Files.exists(path)) return;
    Properties p = new Properties();
    try (InputStream in = Files.newInputStream(path)) {
      p.load(new InputStreamReader(in));
      String raw = p.getProperty(FAVORITES_PROPERTY, "");
      if (raw == null || raw.isBlank()) return;
      String[] parts = raw.split(",");
      for (String part : parts) {
        String name = sanitizeSaveName(part);
        if (name != null) favorites.add(name);
      }
    } catch (Exception e) {
      LOG.debug("Could not load load-menu favorites from {}: {}", path, e.toString());
    }
  }

  /**
   * Writes the favorites, sorted by name. If writing fails, this is only logged for debugging, and the
   * favorites last until the menu is closed.
   */
  private void saveFavoritesToDisk() {
    Path path = favoritesFilePath();
    if (path == null) return;
    try {
      if (path.getParent() != null) Files.createDirectories(path.getParent());
      List<String> ordered = new ArrayList<>(favorites);
      ordered.sort(String::compareToIgnoreCase);
      String joined = String.join(",", ordered);
      Properties p = new Properties();
      p.setProperty(FAVORITES_PROPERTY, joined);
      try (var out = Files.newOutputStream(path)) {
        p.store(out, "Load menu favorites");
      }
    } catch (Exception e) {
      LOG.debug("Could not save load-menu favorites to {}: {}", path, e.toString());
    }
  }

  /** Returns the file name used for a save, or {@code null} for a blank name. */
  private String sanitizeSaveName(String name) {
    if (name == null) return null;
    String t = name.trim();
    if (t.isEmpty()) return null;
    return saveManager.sanitizeSaveName(t);
  }
}
