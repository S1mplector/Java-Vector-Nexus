package com.jvn.core.menu;

import static com.jvn.core.menu.MenuSceneText.titleize;

import static com.jvn.core.menu.MenuSceneText.resolveDisplayText;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;
import com.jvn.core.input.ActionBindingProfile;
import com.jvn.core.localization.Localization;
import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuLayoutSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import com.jvn.core.scene.Scene;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnEntryScriptResolver;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.save.VnSaveManager;

/**
 * The menu that opens over a running story. The story below stays as it is and continues once the menu closes.
 *
 * <p>The items come from the menu {@code pause}. Menus that are opened from here change the settings of this
 * story, not those of the title screen.
 */
public class PauseMenuScene implements Scene {
  private static final Logger LOG = LoggerFactory.getLogger(PauseMenuScene.class);

  private final Engine engine;
  private final VnScene vnScene;
  private final VnSaveManager saveManager;
  private final String defaultScriptName;
  private final AudioFacade audio;
  private final MenuProfile menuProfile;
  private final MenuScreenSpec menuScreen;
  private final MenuLayoutSpec menuLayout;
  private final MenuNavigation navigation;
  private int selected = 0;

  /**
   * Creates the menu with the game's own menus.
   *
   * @param vnScene the paused story; without one, saving isn't possible
   * @param saveManager where saves are; {@code null} means the default folder
   * @param audio may be {@code null}
   */
  public PauseMenuScene(Engine engine, VnScene vnScene, VnSaveManager saveManager,
                        String defaultScriptName, AudioFacade audio) {
    this(engine, vnScene, saveManager, defaultScriptName, audio, null);
  }

  /**
   * Creates the menu.
   *
   * @param vnScene the paused story; without one, saving isn't possible
   * @param saveManager where saves are; {@code null} means the default folder
   * @param defaultScriptName script that a new game starts with; a default is found if it is blank
   * @param audio may be {@code null}
   * @param profile the game's menus; {@code null} loads them from the assets
   */
  public PauseMenuScene(Engine engine, VnScene vnScene, VnSaveManager saveManager,
                        String defaultScriptName, AudioFacade audio, MenuProfile profile) {
    this.engine = engine;
    this.vnScene = vnScene;
    this.saveManager = saveManager == null ? new VnSaveManager() : saveManager;
    String resolvedDefault = VnEntryScriptResolver.resolveEntryScript(defaultScriptName, null);
    this.defaultScriptName = resolvedDefault == null ? "story/prologue.vns" : resolvedDefault;
    this.audio = audio;
    this.menuProfile = MenuProfileLoader.loadIfNull(profile);
    this.menuScreen = menuProfile.screen("pause");
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
    this.navigation = new MenuNavigation(
        engine, "pause", menuProfile, vnScene != null ? vnScene.getState().getSettings() : new VnSettings(),
        this.saveManager, this.defaultScriptName, () -> audio);
    this.selected = firstSelectableIndex(0);
  }

  /** Returns the paused story, or {@code null} if there is none. */
  public VnScene getVnScene() { return vnScene; }
  /** Returns where the saves are. */
  public VnSaveManager getSaveManager() { return saveManager; }
  /** Returns the script that a new game starts with. */
  public String getDefaultScriptName() { return defaultScriptName; }
  /** Returns the audio, or {@code null} if there is none. */
  public AudioFacade getAudioFacade() { return audio; }
  /** Returns all menus of the game. */
  public MenuProfile getMenuProfile() { return menuProfile; }
  /** Returns the menu as it is configured. */
  public MenuScreenSpec getMenuScreen() { return menuScreen; }
  /** Returns the layout of the menu. */
  public MenuLayoutSpec getMenuLayout() { return menuLayout; }
  /** Returns the default style of the menu's items. */
  public MenuStyleSpec getDefaultMenuStyle() { return menuProfile.style(menuScreen.defaultStyleId()); }
  /** Returns the number of items. */
  public int getItemCount() { return menuScreen.items().size(); }
  /** Returns the index of the selected item. */
  public int getSelected() { return selected; }

  /** Returns whether an item can be selected; {@code false} for an invalid index. */
  public boolean isItemEnabled(int idx) {
    MenuItemSpec item = getItem(idx);
    return item != null && item.enabled();
  }

  /** Returns an item, or {@code null} for an invalid index. */
  public MenuItemSpec getItem(int idx) {
    if (idx < 0 || idx >= getItemCount()) return null;
    return menuScreen.items().get(idx);
  }

  /** Returns an item as it is configured, or {@code null} for an invalid index. */
  public MenuItemSpec getMenuItemSpec(int idx) {
    return getItem(idx);
  }

  /** Returns the style of an item, which is the menu's default style if it has none of its own. */
  public MenuStyleSpec getStyleForIndex(int idx) {
    MenuItemSpec item = getItem(idx);
    String styleId = item != null ? TextValues.trimOr(item.styleId(), menuScreen.defaultStyleId()) : menuScreen.defaultStyleId();
    return menuProfile.style(styleId);
  }

  /** Returns the title in the player's language, or {@code null} if there is none. */
  public String getDisplayTitle() {
    return resolveDisplayText(menuScreen.titleText());
  }

  /** Returns the subtitle in the player's language, or {@code null} if there is none. */
  public String getDisplaySubtitle() {
    return resolveDisplayText(menuScreen.subtitleText());
  }

  /** Returns the key hints in the player's language, or {@code null} if there are none. */
  public String getDisplayHints() {
    return resolveDisplayText(menuScreen.hintsText());
  }

  /** Returns the labels of all items in the player's language. */
  public String[] getDisplayItems() {
    List<MenuItemSpec> items = menuScreen.items();
    String[] labels = new String[items.size()];
    for (int i = 0; i < items.size(); i++) {
      labels[i] = displayLabel(items.get(i));
    }
    return labels;
  }

  /** Moves the selection by a number of enabled items, skipping disabled ones. */
  public void moveSelection(int delta) {
    int count = getItemCount();
    if (count <= 0 || delta == 0) return;
    int steps = Math.abs(delta);
    int dir = delta > 0 ? 1 : -1;
    int next = selected;
    for (int i = 0; i < steps; i++) {
      next = nextSelectable(next, dir);
    }
    selected = next;
  }

  /** Selects an item or, if it is disabled, another enabled one. The index is limited to the list. */
  public void setSelected(int idx) {
    int count = getItemCount();
    if (count <= 0) { selected = 0; return; }
    int clamped = Math.max(0, Math.min(idx, count - 1));
    if (isItemEnabled(clamped)) { selected = clamped; return; }
    selected = firstSelectableIndex(clamped);
  }

  /**
   * Runs the selected item's action, giving the game's own menu action handler the first chance for custom
   * ones. Does nothing if the item is disabled.
   *
   * <p>Going to the main menu closes this menu and the story below it without asking and without saving.
   */
  public void activateSelected() {
    MenuItemSpec item = getItem(selected);
    if (item == null || !item.enabled()) return;
    MenuActionSpec action = item.action();
    if (handleCustomMenuAction(action, item.id())) return;
    switch (action.type()) {
      case BACK -> {
        // Resume: just pop the pause menu
        if (engine != null) engine.scenes().pop();
      }
      case SAVE_MENU -> {
        if (engine != null && vnScene != null) {
          engine.scenes().push(new SaveMenuScene(engine, saveManager, vnScene, defaultScriptName, menuProfile));
        }
      }
      case LOAD_MENU -> {
        if (engine != null) {
          VnSettings s = vnScene != null ? vnScene.getState().getSettings() : new VnSettings();
          engine.scenes().push(
              new LoadMenuScene(engine, saveManager, defaultScriptName, s, audio, menuProfile)
                  .withGameplayVnScene(vnScene));
        }
      }
      case SETTINGS_MENU -> {
        if (engine != null) {
          VnSettings s = vnScene != null ? vnScene.getState().getSettings() : new VnSettings();
          ActionBindingProfile profile = ActionBindingProfile.deserialize(s.getInputProfileSerialized());
          String targetMenu = TextValues.trimOr(action.target(), "settings");
          engine.scenes().push(new SettingsScene(
              engine,
              saveManager,
              defaultScriptName,
              s,
              audio,
              profile,
              menuProfile,
              targetMenu
          ).withGameplayVnScene(vnScene));
        }
      }
      case HISTORY_MENU -> {
        if (engine != null && vnScene != null) {
          vnScene.getState().clearHistoryScroll();
          engine.scenes().push(new HistoryMenuScene(engine, vnScene, menuProfile));
        }
      }
      case TOGGLE_SKIP -> {
        if (vnScene != null) vnScene.toggleSkipMode();
        if (engine != null) engine.scenes().pop();
      }
      case TOGGLE_AUTO -> {
        if (vnScene != null) vnScene.toggleAutoPlayMode();
        if (engine != null) engine.scenes().pop();
      }
      case OPEN_MENU -> openConfiguredMenu(action.target());
      case MAIN_MENU -> {
        if (engine != null) {
          // Pop pause menu + VN scene, then push main menu
          engine.scenes().pop(); // pop pause
          engine.scenes().pop(); // pop VN scene
          VnSettings s = vnScene != null ? vnScene.getState().getSettings() : new VnSettings();
          MainMenuScene main = new MainMenuScene(engine, s, saveManager, defaultScriptName, audio);
          engine.scenes().push(main);
        }
      }
      case QUIT -> {
        if (navigation.openQuitConfirmation(action.target()) == null && engine != null) {
          engine.stop();
        }
      }
      case NOOP -> { }
      default -> LOG.debug("Unhandled pause menu action: {}", action.type());
    }
  }

  /**
   * Runs an action that isn't built in. The names {@code history}, {@code skip} and {@code auto} and their
   * longer forms are handled here, and everything else goes to the game's own handler.
   *
   * @return whether the action was handled
   */
  private boolean handleCustomMenuAction(MenuActionSpec action, String itemId) {
    if (action == null || !action.isCustomAction() || engine == null) return false;
    String key = TextValues.trimOr(action.actionKey(), "").toLowerCase(java.util.Locale.ROOT).replace('-', '_');
    switch (key) {
      case "history", "toggle_history" -> {
        if (vnScene != null) {
          vnScene.getState().clearHistoryScroll();
          engine.scenes().push(new HistoryMenuScene(engine, vnScene, menuProfile));
        }
        return true;
      }
      case "skip", "toggle_skip" -> {
        if (vnScene != null) vnScene.toggleSkipMode();
        engine.scenes().pop();
        return true;
      }
      case "auto", "toggle_auto" -> {
        if (vnScene != null) vnScene.toggleAutoPlayMode();
        engine.scenes().pop();
        return true;
      }
      default -> { }
    }
    return navigation.runCustomAction(action, itemId);
  }

  /**
   * Opens another menu of the profile as a settings page, because these pages can show the story behind them.
   * Does nothing if there is no such menu.
   */
  private void openConfiguredMenu(String targetMenu) {
    String target = TextValues.trimOr(targetMenu, null);
    if (target == null || !menuProfile.screens().containsKey(target) || engine == null) return;
    VnSettings settings = vnScene != null ? vnScene.getState().getSettings() : new VnSettings();
    ActionBindingProfile bindings =
        ActionBindingProfile.deserialize(settings.getInputProfileSerialized());
    engine.scenes().push(new SettingsScene(
        engine,
        saveManager,
        defaultScriptName,
        settings,
        audio,
        bindings,
        menuProfile,
        target
    ).withGameplayVnScene(vnScene));
  }

  @Override
  public void update(long deltaMs) { }

  @Override
  public void onEnter() { }

  @Override
  public void onExit() { }

  /** Returns the enabled item at or after an index, continuing at the start of the list. */
  private int firstSelectableIndex(int fallback) {
    return MenuItemLookup.firstSelectableIndex(getItemCount(), fallback, this::isItemEnabled);
  }

  /**
   * Returns the next enabled item in a direction, or the same index if there is none.
   *
   * @param dir 1 for down and -1 for up
   */
  private int nextSelectable(int from, int dir) {
    return MenuItemLookup.nextSelectableIndex(getItemCount(), from, dir, menuScreen.wrapSelection(), this::isItemEnabled);
  }

  /**
   * Returns the label of an item in the player's language. An item without a label gets one that suits its
   * action, or one made from its id.
   */
  private String displayLabel(MenuItemSpec item) {
    if (item == null) return "";
    String explicit = resolveDisplayText(item.label());
    if (explicit != null) return explicit;
    return switch (item.action().type()) {
      case BACK -> Localization.t("common.back");
      case SAVE_MENU -> Localization.t("save.title");
      case LOAD_MENU -> Localization.t("menu.load");
      case SETTINGS_MENU -> Localization.t("menu.settings");
      case MAIN_MENU -> Localization.t("app.title");
      case QUIT -> Localization.t("menu.quit");
      default -> titleize(item.id());
    };
  }
}
