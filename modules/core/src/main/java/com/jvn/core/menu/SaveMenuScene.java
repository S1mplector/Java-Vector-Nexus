package com.jvn.core.menu;

import static com.jvn.core.menu.MenuSceneText.resolveDisplayText;
import static com.jvn.core.menu.MenuSceneText.summarizeRpgState;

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
import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnEntryScriptResolver;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.save.VnSaveManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The menu for saving a story. Row 0 makes a new save, and the rows below it are the existing saves, newest
 * first.
 *
 * <p>The scene doesn't ask the player anything itself. Whoever draws it asks for a name or for confirmation and
 * then calls {@link #saveNew}, {@link #saveOverwriteSelected}, {@link #deleteSelected} or
 * {@link #renameSelected}. Saves that can't be read aren't listed.
 */
public class SaveMenuScene implements Scene {
  private static final Logger LOG = LoggerFactory.getLogger(SaveMenuScene.class);
  private final Engine engine;
  private final VnSaveManager saveManager;
  private final VnScene currentVnScene;
  private final String defaultScriptName;
  private final VnSettings settingsModel;
  private final MenuProfile menuProfile;
  private final MenuScreenSpec menuScreen;
  private final MenuLayoutSpec menuLayout;
  private final MenuNavigation navigation;
  private int selected = 0;
  private String saveError;
  private List<String> saves = new ArrayList<>();
  /** When the listed saves were made, read once per refresh because the menu shows it on every frame. */
  private final Map<String, Long> timestamps = new HashMap<>();

  /**
   * Creates the menu with the game's own menus and default start script.
   *
   * @param saveManager where saves are; {@code null} means the default folder
   * @param vnScene the story to save; without one, saving does nothing
   */
  public SaveMenuScene(Engine engine, VnSaveManager saveManager, VnScene vnScene) {
    this(engine, saveManager, vnScene, null, null);
  }

  /**
   * Creates the menu with the game's own menus.
   *
   * @param saveManager where saves are; {@code null} means the default folder
   * @param vnScene the story to save; without one, saving does nothing
   * @param defaultScriptName script that a new game starts with; a default is found if it is blank
   */
  public SaveMenuScene(Engine engine, VnSaveManager saveManager, VnScene vnScene, String defaultScriptName) {
    this(engine, saveManager, vnScene, defaultScriptName, null);
  }

  /**
   * Creates the menu and reads the saves.
   *
   * @param saveManager where saves are; {@code null} means the default folder
   * @param vnScene the story to save; without one, saving does nothing
   * @param defaultScriptName script that a new game starts with; a default is found if it is blank
   * @param profile the game's menus; {@code null} loads them from the assets
   */
  public SaveMenuScene(
      Engine engine,
      VnSaveManager saveManager,
      VnScene vnScene,
      String defaultScriptName,
      MenuProfile profile
  ) {
    this.engine = engine;
    this.saveManager = saveManager == null ? new VnSaveManager() : saveManager;
    this.currentVnScene = vnScene;
    String resolvedDefault = VnEntryScriptResolver.resolveEntryScript(defaultScriptName, null);
    this.defaultScriptName = TextValues.trimOr(resolvedDefault, "story/prologue.vns");
    this.settingsModel = (vnScene != null && vnScene.getState() != null && vnScene.getState().getSettings() != null)
        ? vnScene.getState().getSettings()
        : new VnSettings();
    this.menuProfile = MenuProfileLoader.loadIfNull(profile);
    this.menuScreen = menuProfile.screen("save");
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
    this.navigation = new MenuNavigation(
        engine, "save", menuProfile, settingsModel, this.saveManager, this.defaultScriptName, this::currentAudio);
    refresh();
  }

  /**
   * Reads the list of saves again, newest first. If several games share the folder, only saves of the current
   * story are listed. This accesses the disk.
   */
  public void refresh() {
    saveError = null;
    List<String> list = new ArrayList<>(saveManager.listSaves());
    List<String> filtered = new ArrayList<>();
    timestamps.clear();
    String activeScriptName = resolveActiveScriptName();
    String activeScenarioId = resolveActiveScenarioId();
    boolean filterByScene = !saveManager.isGameScoped() && (activeScriptName != null || activeScenarioId != null);
    try {
      var times = new HashMap<String, Long>();
      for (String n : list) {
        try {
          var data = saveManager.load(n);
          times.put(n, data.getSaveTimestamp());
          if (!filterByScene || matchesCurrentScope(data, activeScriptName, activeScenarioId)) {
            filtered.add(n);
            timestamps.put(n, data.getSaveTimestamp());
          }
        } catch (Exception e) {
          times.put(n, 0L);
        }
      }
      filtered.sort(Comparator.comparing((String n) -> times.getOrDefault(n, 0L)).reversed());
    } catch (Exception e) {
    }
    this.saves = filtered;
    if (selected >= getEntriesCount()) selected = getEntriesCount() - 1;
    if (selected < 0) selected = 0;
  }

  /** Returns the names of the existing saves. Row 0 of the menu isn't among them. */
  public List<String> getSaves() { return saves; }
  /** Returns the index of the selected row. Row 0 is the entry for a new save. */
  public int getSelected() { return selected; }
  /** Returns where the saves are. */
  public VnSaveManager getSaveManager() { return saveManager; }
  /** Returns the script that a new game starts with. */
  public String getDefaultScriptName() { return defaultScriptName; }
  /** Returns the layout of the menu. */
  public MenuLayoutSpec getMenuLayout() { return menuLayout; }
  /** Returns the menu as it is configured. */
  public MenuScreenSpec getMenuScreen() { return menuScreen; }
  /** Returns the default style of the menu's items. */
  public MenuStyleSpec getDefaultMenuStyle() { return menuProfile.style(menuScreen.defaultStyleId()); }
  /** Returns the number of rows, including the entry for a new save. */
  public int getItemCount() { return getEntriesCount(); }
  /** Returns whether the selection continues at the other end of the list. */
  public boolean wrapsSelection() { return menuScreen.wrapSelection(); }

  /** Returns the style of a list row. Row 0 is the entry for a new save. */
  public MenuStyleSpec getStyleForIndex(int idx) {
    String styleId = menuScreen.defaultStyleId();
    if (idx == 0) {
      MenuStyleSpec s = MenuItemLookup.styleForItemId(menuProfile, menuScreen, "new_save", "new_slot", "new");
      if (s != null) return s;
    } else {
      MenuStyleSpec s = MenuItemLookup.styleForItemId(menuProfile, menuScreen, "save_slot", "slot", "entry");
      if (s != null) return s;
    }
    if (idx >= 0 && idx < menuScreen.items().size()) {
      var item = menuScreen.items().get(idx);
      if (item != null && item.styleId() != null && !item.styleId().isBlank()) styleId = item.styleId();
    }
    return menuProfile.style(styleId);
  }

  /** Returns the title in the player's language. */
  public String getDisplayTitle() {
    String t = resolveDisplayText(menuScreen.titleText());
    return t != null ? t : Localization.t("save.title");
  }

  /** Returns the subtitle in the player's language, or {@code null} if there is none. */
  public String getDisplaySubtitle() {
    return resolveDisplayText(menuScreen.subtitleText());
  }

  /** Returns the key hints in the player's language. */
  public String getDisplayHints() {
    if (saveError != null) return saveError;
    String t = resolveDisplayText(menuScreen.hintsText());
    if (t == null) {
      return Localization.t("common.select") + ": Enter    " + Localization.t("common.back") + ": Esc    "
          + Localization.t("save.delete") + ": Delete    " + Localization.t("save.rename") + ": R";
    }
    return t;
  }

  /** Returns the label of the entry for a new save. */
  public String getNewSlotLabel() {
    String custom = labelForItemId("new_save", "new_slot", "new");
    return (custom == null || custom.isBlank()) ? Localization.t("save.new") : custom;
  }

  /** Returns what activating the selected row does, which is usually saving. */
  public MenuActionSpec getSelectedAction() {
    MenuActionSpec action;
    if (isNewItemSelected()) {
      action = MenuItemLookup.actionForItemId(menuScreen, "new_save", "new_slot", "new");
    } else {
      action = MenuItemLookup.actionForItemId(menuScreen, "save_slot", "slot", "entry");
    }
    return action != null ? action : new MenuActionSpec(MenuActionType.SAVE_MENU, null);
  }

  /**
   * Returns the menu item that describes a list row, or {@code null}. All existing saves share the {@code
   * save_slot} item.
   */
  public MenuItemSpec getMenuItemSpec(int idx) {
    if (idx < 0) return null;
    if (idx == 0) {
      MenuItemSpec newSlot = MenuItemLookup.itemForItemId(menuScreen, "new_save", "new_slot", "new");
      if (newSlot != null) return newSlot;
    } else {
      MenuItemSpec saveSlot = MenuItemLookup.itemForItemId(menuScreen, "save_slot", "slot", "entry");
      if (saveSlot != null) return saveSlot;
    }
    if (idx < menuScreen.items().size()) {
      return menuScreen.items().get(idx);
    }
    return null;
  }

  /**
   * Runs the selected row's action if it needs no question to the player first.
   *
   * @return {@code false} if the action is saving, which the caller must do after asking for a name or for
   *     confirmation
   */
  public boolean activateSelectedWithoutPrompt() {
    MenuActionSpec action = getSelectedAction();
    if (navigation.runCustomAction(action, selectedItemId())) {
      return true;
    }
    return switch (action.type()) {
      case NEW_GAME -> {
        navigation.startStory(defaultScriptName);
        yield true;
      }
      case RUN_SCRIPT -> {
        navigation.startStory(action.target());
        yield true;
      }
      case LOAD_MENU -> {
        navigation.openLoadMenu(action.target());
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
      case SAVE_MENU -> false;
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

  /** Returns the id of the menu item that describes the selected row, or {@code null}. */
  private String selectedItemId() {
    MenuItemSpec item = getMenuItemSpec(selected);
    return item == null ? null : item.id();
  }

  /** Moves the selection. Whether it continues at the other end depends on the menu. */
  public void moveSelection(int delta) {
    saveError = null;
    int count = getEntriesCount();
    if (menuScreen.wrapSelection()) {
      selected = (selected + delta + count) % count;
    } else {
      selected = Math.max(0, Math.min(selected + delta, count - 1));
    }
  }
  /** Selects a row, limited to the list. Row 0 is the entry for a new save. */
  public void setSelected(int idx) {
    if (idx != selected) saveError = null;
    int count = getEntriesCount();
    if (idx < 0) idx = 0;
    if (idx >= count) idx = count - 1;
    selected = idx;
  }
  /** Returns the path of the folder with the saves. */
  public String getSaveDirectory() { return saveManager.getSaveDirectory(); }
  /** Returns the story to save, or {@code null} if there is none. */
  public VnScene getCurrentVnScene() { return currentVnScene; }

  /** Returns whether the entry for a new save is selected. */
  public boolean isNewItemSelected() { return selected == 0; }
  /** Returns the name of the selected save, or {@code null} for the entry for a new save. */
  public String getSelectedName() {
    if (isNewItemSelected()) return null;
    int index = selected - 1;
    if (index >= 0 && index < saves.size()) return saves.get(index);
    return null;
  }
  /** Returns the number of rows, including the entry for a new save. */
  public int getEntriesCount() { return saves.size() + 1; } // +1 for "New Save..."

  /**
   * Returns a name for a new save made from the current date and time. A number is added when a save already
   * has that name.
   */
  public String generateSaveName() {
    java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss");
    String name = "Save " + java.time.LocalDateTime.now().format(fmt);
    List<String> taken = saveManager.listSaves();
    String unique = name;
    for (int number = 2; taken.contains(saveManager.sanitizeSaveName(unique)); number++) {
      unique = name + " " + number;
    }
    return unique;
  }

  /**
   * Saves the story under a name and closes the menu. A save with the same name is overwritten.
   *
   * @return the name actually used, or {@code null} if saving failed
   */
  public String saveNew(String name) {
    if (name == null || name.isBlank()) return null;
    if (currentVnScene == null || currentVnScene.getState() == null) {
      LOG.warn("Cannot save: no active VN scene or state");
      return null;
    }
    String slot = saveManager.sanitizeSaveName(name);
    try {
      saveManager.save(currentVnScene.getState(), slot);
      refresh();
      if (engine != null) engine.scenes().pop();
      return slot;
    } catch (Exception e) {
      saveError = Localization.translateText("Save failed. Try another slot.");
      LOG.warn("Save failed for '{}': {}", name, e.toString());
      return null;
    }
  }

  /**
   * Replaces the selected save without asking and closes the menu.
   *
   * @return the name of the save, or {@code null} if none is selected or saving failed
   */
  public String saveOverwriteSelected() {
    String name = getSelectedName();
    if (name == null) return null;
    if (currentVnScene == null || currentVnScene.getState() == null) {
      LOG.warn("Cannot overwrite save: no active VN scene or state");
      return null;
    }
    String slot = saveManager.sanitizeSaveName(name);
    try {
      saveManager.save(currentVnScene.getState(), slot);
      refresh();
      if (engine != null) engine.scenes().pop();
      return slot;
    } catch (Exception e) {
      saveError = Localization.translateText("Could not replace this save. Use a new slot.");
      LOG.warn("Overwrite save failed for '{}': {}", name, e.toString());
      return null;
    }
  }

  /**
   * Deletes the selected save from disk without asking.
   *
   * @return whether it was deleted
   */
  public boolean deleteSelected() {
    String name = getSelectedName();
    if (name == null) return false;
    boolean ok = saveManager.deleteSave(name);
    refresh();
    if (!ok) saveError = Localization.translateText("Could not delete this save.");
    return ok;
  }

  /**
   * Renames the selected save.
   *
   * @return {@code false} if none is selected, the name is blank or taken, or the file can't be renamed
   */
  public boolean renameSelected(String newName) {
    String old = getSelectedName();
    if (old == null || newName == null || newName.isBlank()) return false;
    boolean ok = saveManager.renameSave(old, newName);
    refresh();
    return ok;
  }

  /** Returns the image of the story's current background as a preview for a new save, or {@code null}. */
  public String getCurrentBackgroundPreviewPath() {
    try {
      var state = currentVnScene.getState();
      String bgId = state.getCurrentBackgroundId();
      if (bgId == null) return null;
      VnBackground bg = state.getScenario().getBackground(bgId);
      return bg != null ? bg.getImagePath() : null;
    } catch (Exception ignored) {
      // reason: background preview is display-only; unreadable scene state yields null
      return null;
    }
  }

  /**
   * Returns when the selected save was made, or {@code null} if none is selected. The time is from the last
   * {@link #refresh()}.
   */
  public Long getSelectedTimestamp() {
    String name = getSelectedName();
    return name == null ? null : timestamps.get(name);
  }

  /** Returns a line about the party in the current story, or {@code null} if there is none. */
  public String getCurrentRpgSummary() {
    try {
      Object rpg = currentVnScene.getState().getRpgState();
      return summarizeRpgState(rpg);
    } catch (Exception e) { return null; }
  }

  @Override public void onEnter() { }

  /**
   * Reads the saves again after a menu that was opened from here closes, because the load menu can delete and rename
   * them. The same save stays selected if it still exists.
   */
  @Override public void onResume() {
    String name = getSelectedName();
    refresh();
    int index = name == null ? -1 : saves.indexOf(name);
    if (index >= 0) setSelected(index + 1);
  }

  @Override public void update(long deltaMs) { }
  @Override public void onExit() { }

  /** Returns the audio of the story, or {@code null} if there is none. */
  private com.jvn.core.audio.AudioFacade currentAudio() {
    return currentVnScene != null ? currentVnScene.getAudioFacade() : null;
  }

  /**
   * Returns the label of the first item with one of these ids that has one, in the player's language, or
   * {@code null}. Case doesn't matter.
   */
  private String labelForItemId(String... ids) {
    if (ids == null || ids.length == 0) return null;
    for (String id : ids) {
      if (id == null || id.isBlank()) continue;
      for (MenuItemSpec item : menuScreen.items()) {
        if (item != null && id.equalsIgnoreCase(item.id())) {
          String label = resolveDisplayText(item.label());
          if (label != null && !label.isBlank()) return label;
        }
      }
    }
    return null;
  }

  /**
   * Returns whether a save belongs to a story. It is enough if either the script or the scenario id is the
   * same.
   *
   * @param scriptName script of the story in the form of {@link #normalizeScriptName}; may be {@code null}
   * @param scenarioId scenario id of the story; may be {@code null}
   */
  private boolean matchesCurrentScope(com.jvn.core.vn.save.VnSaveData data, String scriptName, String scenarioId) {
    if (data == null) return false;
    String saveScriptName = normalizeScriptName(data.getScriptName());
    String saveScenarioId = TextValues.trimOr(data.getScenarioId(), null);
    boolean scriptMatch = saveScriptName != null && scriptName != null && saveScriptName.equals(scriptName);
    boolean scenarioMatch = saveScenarioId != null && scenarioId != null && saveScenarioId.equals(scenarioId);
    return scriptMatch || scenarioMatch;
  }

  /** Returns the script of the running story for comparing or, if it isn't known, the default script. */
  private String resolveActiveScriptName() {
    if (currentVnScene != null && currentVnScene.getState() != null) {
      String script = normalizeScriptName(currentVnScene.getState().getSourceScriptName());
      if (script != null) return script;
    }
    return normalizeScriptName(defaultScriptName);
  }

  /** Returns the scenario id of the running story, or {@code null} if there is none. */
  private String resolveActiveScenarioId() {
    if (currentVnScene == null || currentVnScene.getState() == null || currentVnScene.getState().getScenario() == null) {
      return null;
    }
    return TextValues.trimOr(currentVnScene.getState().getScenario().getId(), null);
  }

  /**
   * Returns the form of a script name that is used for comparing, see
   * {@link VnEntryScriptResolver#normalizeScriptKey}.
   */
  private static String normalizeScriptName(String scriptName) {
    return VnEntryScriptResolver.normalizeScriptKey(scriptName);
  }
}
