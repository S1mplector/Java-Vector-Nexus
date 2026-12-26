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
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioLoader;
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
 * Save menu for creating/overwriting/deleting/renaming save slots.
 * Requires an active VnScene to save state.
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
  private final VnScenarioLoader scenarioLoader = new VnScenarioLoader();
  private int selected = 0;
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
    if (profile == null) {
      MenuProfileLoader.LoadResult menuLoad = MenuProfileLoader.loadWithDiagnostics();
      this.menuProfile = menuLoad.profile();
      for (String warning : menuLoad.diagnostics()) {
        LOG.warn("Menu profile: {}", warning);
      }
    } else {
      this.menuProfile = profile;
    }
    this.menuScreen = menuProfile.screen("save");
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
    refresh();
  }

  /**
   * Reads the list of saves again, newest first. If several games share the folder, only saves of the current
   * story are listed. This accesses the disk.
   */
  public void refresh() {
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
    if (handleCustomMenuAction(action)) {
      return true;
    }
    return switch (action.type()) {
      case NEW_GAME -> {
        startNewGame(defaultScriptName);
        yield true;
      }
      case RUN_SCRIPT -> {
        startNewGame(TextValues.trimOr(action.target(), defaultScriptName));
        yield true;
      }
      case LOAD_MENU -> {
        if (engine != null) {
          String script = TextValues.trimOr(action.target(), defaultScriptName);
          engine.scenes().push(new LoadMenuScene(engine, saveManager, script, settingsModel, currentAudio(), menuProfile));
        }
        yield true;
      }
      case SETTINGS_MENU -> {
        if (engine != null) {
          com.jvn.core.input.ActionBindingProfile profile =
              com.jvn.core.input.ActionBindingProfile.deserialize(settingsModel.getInputProfileSerialized());
          String targetMenu = TextValues.trimOr(action.target(), "settings");
          engine.scenes().push(new SettingsScene(
              engine,
              saveManager,
              defaultScriptName,
              settingsModel,
              currentAudio(),
              profile,
              menuProfile,
              targetMenu
          ));
        }
        yield true;
      }
      case OPEN_MENU -> {
        openConfiguredMenu(action.target());
        yield true;
      }
      case MAIN_MENU -> {
        openConfiguredMenu("main");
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
        if (!openQuitConfirmationMenu(action.target()) && engine != null) {
          engine.stop();
        }
        yield true;
      }
      case NOOP -> true;
      default -> true;
    };
  }

  private boolean handleCustomMenuAction(MenuActionSpec action) {
    if (action == null || !action.isCustomAction() || engine == null) return false;
    var handler = engine.getMenuActionHandler();
    if (handler == null) return false;

    MenuItemSpec selectedItem = getMenuItemSpec(selected);
    String sourceItemId = selectedItem != null ? TextValues.trimOr(selectedItem.id(), "") : "";
    try {
      return handler.handle(new MenuActionContext(
          engine,
          "save",
          sourceItemId,
          defaultScriptName,
          action
      ));
    } catch (Exception ex) {
      LOG.warn("Custom menu action '{}' failed in save menu", action.actionKey(), ex);
      return false;
    }
  }

  /** Moves the selection. Whether it continues at the other end depends on the menu. */
  public void moveSelection(int delta) {
    int count = getEntriesCount();
    if (menuScreen.wrapSelection()) {
      selected = (selected + delta + count) % count;
    } else {
      selected = Math.max(0, Math.min(selected + delta, count - 1));
    }
  }
  /** Selects a row, limited to the list. Row 0 is the entry for a new save. */
  public void setSelected(int idx) {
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

  private void openConfiguredMenu(String targetMenu) {
    String requested = TextValues.trimOr(targetMenu, null);
    if (requested == null || engine == null) return;
    if (!menuProfile.screens().containsKey(requested)) {
      LOG.debug("Configured menu '{}' not found in profile", requested);
      return;
    }
    MainMenuScene child = new MainMenuScene(engine, settingsModel, saveManager, defaultScriptName, currentAudio(), requested);
    engine.scenes().push(child);
  }

  private boolean openQuitConfirmationMenu(String targetMenu) {
    String requested = TextValues.trimOr(targetMenu, null);
    if (requested == null && menuProfile.screens().containsKey("confirm_exit")) {
      requested = "confirm_exit";
    }
    if (requested == null || requested.isBlank() || "save".equalsIgnoreCase(requested)) return false;
    if (!menuProfile.screens().containsKey(requested) || engine == null) return false;
    MainMenuScene child = new MainMenuScene(engine, settingsModel, saveManager, defaultScriptName, currentAudio(), requested);
    engine.scenes().push(child);
    return true;
  }

  private void startNewGame(String scriptName) {
    String resolvedScript = TextValues.trimOr(scriptName, defaultScriptName);
    VnScene scene;
    try {
      VnScenario scenario = scenarioLoader.load(resolvedScript);
      scene = new VnScene(scenario);
    } catch (Exception e) {
      LOG.warn("Failed to load script '{}': {}", resolvedScript, e.toString());
      scene = MenuScenarioFallbacks.scriptLoadErrorScene(resolvedScript, e);
    }
    scene.getState().setSourceScriptName(resolvedScript);
    if (currentAudio() != null) scene.setAudioFacade(currentAudio());
    if (engine != null && engine.getVnInteropFactory() != null) {
      scene.setInterop(engine.getVnInteropFactory().create(engine));
    }
    VnSettings s = scene.getState().getSettings();
    s.copyFrom(settingsModel);
    if (currentAudio() != null) {
      currentAudio().setBgmVolume(s.getBgmVolume());
      currentAudio().setSfxVolume(s.getSfxVolume());
      currentAudio().setVoiceVolume(s.getVoiceVolume());
    }
    if (engine != null) {
      engine.setFixedUpdateStepMs(settingsModel.getPhysicsFixedStepMs(), settingsModel.getPhysicsMaxSubSteps());
      MenuAudioLifecycle.beginGameplay(engine, currentAudio());
      engine.scenes().push(scene);
    }
  }

  private com.jvn.core.audio.AudioFacade currentAudio() {
    return currentVnScene != null ? currentVnScene.getAudioFacade() : null;
  }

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

  private boolean matchesCurrentScope(com.jvn.core.vn.save.VnSaveData data, String scriptName, String scenarioId) {
    if (data == null) return false;
    String saveScriptName = normalizeScriptName(data.getScriptName());
    String saveScenarioId = TextValues.trimOr(data.getScenarioId(), null);
    boolean scriptMatch = saveScriptName != null && scriptName != null && saveScriptName.equals(scriptName);
    boolean scenarioMatch = saveScenarioId != null && scenarioId != null && saveScenarioId.equals(scenarioId);
    return scriptMatch || scenarioMatch;
  }

  private String resolveActiveScriptName() {
    if (currentVnScene != null && currentVnScene.getState() != null) {
      String script = normalizeScriptName(currentVnScene.getState().getSourceScriptName());
      if (script != null) return script;
    }
    return normalizeScriptName(defaultScriptName);
  }

  private String resolveActiveScenarioId() {
    if (currentVnScene == null || currentVnScene.getState() == null || currentVnScene.getState().getScenario() == null) {
      return null;
    }
    return TextValues.trimOr(currentVnScene.getState().getScenario().getId(), null);
  }

  private static String normalizeScriptName(String scriptName) {
    return VnEntryScriptResolver.normalizeScriptKey(scriptName);
  }
}
