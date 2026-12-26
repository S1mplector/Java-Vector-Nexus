package com.jvn.core.menu;

import static com.jvn.core.menu.MenuSceneText.resolveDisplayText;
import static com.jvn.core.menu.MenuSceneText.titleize;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;
import com.jvn.core.input.ActionBindingProfile;
import com.jvn.core.input.ActionBindingProfileStore;
import com.jvn.core.localization.Localization;
import com.jvn.core.math.Scalars;
import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuLayoutSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import com.jvn.core.scene.Scene;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioLoader;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnEntryScriptResolver;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnSettingsStore;
import com.jvn.core.vn.save.VnSaveManager;

/**
 * The settings menu. Its rows come from the menu profile; changes apply to the {@link VnSettings} at once,
 * and volume changes can be heard immediately.
 *
 * <p>The renderer reads the rows by index: a slider has a position from 0 to 1, a toggle is on or off.
 * Requests to close the menu or open another one are collected with the {@code consume...} methods.
 */
public class SettingsScene implements Scene {
  private static final Logger LOG = LoggerFactory.getLogger(SettingsScene.class);
  private static final String KEY_TEXT_SPEED = "text_speed";
  private static final String KEY_BGM_VOLUME = "bgm_volume";
  private static final String KEY_SFX_VOLUME = "sfx_volume";
  private static final String KEY_VOICE_VOLUME = "voice_volume";
  private static final String KEY_AUTO_PLAY_DELAY = "auto_play_delay";
  private static final String KEY_SKIP_UNREAD = "skip_unread";
  private static final String KEY_SKIP_AFTER_CHOICES = "skip_after_choices";
  private static final String KEY_CLICK_REVEAL_BEFORE_ADVANCE = "click_reveal_before_advance";
  private static final String KEY_PHYSICS_FIXED_STEP = "physics_fixed_step";
  private static final String KEY_PHYSICS_MAX_SUBSTEPS = "physics_max_substeps";
  private static final String KEY_PHYSICS_DEFAULT_FRICTION = "physics_default_friction";
  private static final String KEY_INPUT_PROFILE = "input_profile";
  private static final String KEY_DISPLAY_WIDTH = "display_width";
  private static final String KEY_DISPLAY_HEIGHT = "display_height";
  private static final String KEY_AUTO_FIT_RESOLUTION = "auto_fit_resolution";
  private static final String KEY_ACCESSIBILITY_THEME = "accessibility_theme";
  private static final String KEY_TEXT_TO_SPEECH = "text_to_speech";
  private static final String KEY_UI_FONT_SCALE = "ui_font_scale";
  private static final String KEY_BACK = "back";

  private final VnSettings settings;
  private final AudioFacade audio; // optional, to apply volumes live
  private final Engine engine;
  private final VnSaveManager saveManager;
  private final String defaultScriptName;
  private final String menuId;
  private final MenuProfile menuProfile;
  private final MenuScreenSpec menuScreen;
  private final MenuLayoutSpec menuLayout;
  private final VnScenarioLoader scenarioLoader = new VnScenarioLoader();
  private final List<Row> rows;

  private int selected = 0;
  private ActionBindingProfile bindings;
  private String bindingStatus = "";
  private boolean closeRequested = false;
  private String requestedMenuId = null;
  private String requestedSelectionKey = null;
  private String lastPrimarySelectionKey = null;
  private VnScene gameplayVnScene;

  private record Row(
      String id,
      String key,
      String label,
      boolean enabled,
      MenuStyleSpec style,
      MenuActionSpec action,
      MenuItemSpec itemSpec
  ) {}

  /** Returns the story that is shown behind the menu, or {@code null} if there is none. */
  public VnScene getGameplayVnScene() { return gameplayVnScene; }
  /** Sets the story that is shown behind the menu, and returns this menu. */
  public SettingsScene withGameplayVnScene(VnScene scene) {
    this.gameplayVnScene = scene;
    return this;
  }

  /** Creates a menu that only changes settings, without an engine or audio. */
  public SettingsScene(VnSettings settings) {
    this(null, null, null, settings, null, null, null, "settings");
  }

  /** Creates a menu without an engine that applies volumes to the audio. */
  public SettingsScene(VnSettings settings, AudioFacade audio) {
    this(null, null, null, settings, audio, null, null, "settings");
  }

  /** Creates a settings page from a set of menus, without an engine. */
  public SettingsScene(VnSettings settings, AudioFacade audio, MenuProfile profile, String menuId) {
    this(null, null, null, settings, audio, null, profile, menuId);
  }

  /** Creates a menu without an engine that also shows key bindings. */
  public SettingsScene(VnSettings settings, AudioFacade audio, ActionBindingProfile bindings) {
    this(null, null, null, settings, audio, bindings, null, "settings");
  }

  /** Creates the game's settings menu with the key bindings from the settings. */
  public SettingsScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      VnSettings settings,
      AudioFacade audio
  ) {
    this(engine, saveManager, defaultScriptName, settings, audio, null, null, "settings");
  }

  /** Creates the game's settings menu with the given key bindings. */
  public SettingsScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      VnSettings settings,
      AudioFacade audio,
      ActionBindingProfile bindings
  ) {
    this(engine, saveManager, defaultScriptName, settings, audio, bindings, null, "settings");
  }

  SettingsScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      VnSettings settings,
      AudioFacade audio,
      ActionBindingProfile bindings,
      MenuProfile profile
  ) {
    this(engine, saveManager, defaultScriptName, settings, audio, bindings, profile, "settings");
  }

  /** Creates one of the game's settings pages with the given key bindings. */
  public SettingsScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      VnSettings settings,
      AudioFacade audio,
      ActionBindingProfile bindings,
      String menuId
  ) {
    this(engine, saveManager, defaultScriptName, settings, audio, bindings, null, menuId);
  }

  /**
   * Creates the menu.
   *
   * @param saveManager where saves are; {@code null} means the default folder
   * @param defaultScriptName script that a new game starts with; a default is found if it is blank
   * @param settings the settings to change; {@code null} means new defaults
   * @param audio volumes are applied to it; may be {@code null}
   * @param bindings the key bindings; {@code null} takes them from the settings
   * @param profile the game's menus; {@code null} loads them from the assets
   * @param menuId the settings page to show; an unknown one gives {@code settings}
   */
  public SettingsScene(
      Engine engine,
      VnSaveManager saveManager,
      String defaultScriptName,
      VnSettings settings,
      AudioFacade audio,
      ActionBindingProfile bindings,
      MenuProfile profile,
      String menuId
  ) {
    this.engine = engine;
    this.saveManager = saveManager == null ? new VnSaveManager() : saveManager;
    String resolvedDefault = VnEntryScriptResolver.resolveEntryScript(defaultScriptName, null);
    this.defaultScriptName = TextValues.trimOr(resolvedDefault, "story/prologue.vns");
    this.settings = settings == null ? new VnSettings() : settings;
    this.audio = audio;
    if (bindings != null) {
      this.bindings = bindings;
    } else if (this.settings.getInputProfileSerialized() != null && !this.settings.getInputProfileSerialized().isBlank()) {
      this.bindings = ActionBindingProfile.deserialize(this.settings.getInputProfileSerialized());
    } else {
      this.bindings = new ActionBindingProfile();
    }
    if (profile == null) {
      MenuProfileLoader.LoadResult menuLoad = MenuProfileLoader.loadWithDiagnostics();
      this.menuProfile = menuLoad.profile();
      for (String warning : menuLoad.diagnostics()) {
        LOG.warn("Menu profile: {}", warning);
      }
    } else {
      this.menuProfile = profile;
    }
    String requestedMenu = TextValues.trimOr(menuId, "settings");
    if (!this.menuProfile.hasScreen(requestedMenu)) {
      LOG.warn("Settings menu '{}' is not defined in menu profile; using 'settings'", requestedMenu);
      requestedMenu = "settings";
    }
    this.menuId = requestedMenu;
    this.menuScreen = menuProfile.screen(this.menuId);
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
    this.rows = buildRows();
    this.selected = resolvePreferredSelectionIndex(null);
    rememberPrimarySelection(this.selected);
  }

  /** Returns the settings that the menu changes. */
  public VnSettings model() { return settings; }
  /** Returns the id of the settings page. */
  public String getMenuId() { return menuId; }
  /** Returns where the saves are. */
  public VnSaveManager getSaveManager() { return saveManager; }
  /** Returns the script that a new game starts with. */
  public String getDefaultScriptName() { return defaultScriptName; }
  /** Returns the audio to which volumes are applied, or {@code null} if there is none. */
  public AudioFacade getAudioFacade() { return audio; }
  /** Returns the number of rows. */
  public int itemCount() { return rows.size(); }
  /** Returns the index of the selected row. */
  public int getSelected() { return selected; }
  /** Returns the setting of the selected row, or {@code null} if there are no rows. */
  public String getSelectedKey() {
    Row row = rowAt(selected);
    return row == null ? null : row.key();
  }
  /** Returns the layout of the menu. */
  public MenuLayoutSpec getMenuLayout() { return menuLayout; }
  /** Returns the menu as it is configured. */
  public MenuScreenSpec getMenuScreen() { return menuScreen; }
  /** Returns the default style of the menu's items. */
  public MenuStyleSpec getDefaultMenuStyle() { return menuProfile.style(menuScreen.defaultStyleId()); }
  /**
   * Returns the menu that the player asked to open and forgets the request.
   *
   * @return the menu id, or {@code null} if there was no request
   */
  public String consumeRequestedMenuId() {
    String requested = requestedMenuId;
    requestedMenuId = null;
    return requested;
  }

  /** Returns the setting to select in the menu that opens next and forgets it, or returns {@code null}. */
  public String consumeRequestedSelectionKey() {
    String requested = requestedSelectionKey;
    requestedSelectionKey = null;
    return requested;
  }

  /** Selects the row of a setting if there is one; otherwise a suitable default is selected. */
  public void preferSelectionKey(String preferredKey) {
    selected = resolvePreferredSelectionIndex(preferredKey);
    rememberPrimarySelection(selected);
  }

  /** Returns the style of a row, or the menu's default style. */
  public MenuStyleSpec getStyleForIndex(int idx) {
    Row r = rowAt(idx);
    if (r == null || r.style() == null) return menuProfile.style(menuScreen.defaultStyleId());
    return r.style();
  }

  /** Returns the menu item behind a row, or {@code null}. */
  public MenuItemSpec getMenuItemSpec(int idx) {
    Row row = rowAt(idx);
    if (row == null) return null;
    if (row.itemSpec() != null) return row.itemSpec();
    for (MenuItemSpec item : menuScreen.items()) {
      if (item != null && item.id().equalsIgnoreCase(row.id())) {
        return item;
      }
    }
    return null;
  }

  /** Returns whether a row can be selected; {@code false} for an invalid index. */
  public boolean isItemEnabled(int idx) {
    Row r = rowAt(idx);
    return r != null && r.enabled();
  }

  /** Returns the title in the player's language. */
  public String getDisplayTitle() {
    String t = resolveDisplayText(menuScreen.titleText());
    return t != null ? t : Localization.t("settings.title");
  }

  /** Returns the subtitle in the player's language, or {@code null} if there is none. */
  public String getDisplaySubtitle() {
    return resolveDisplayText(menuScreen.subtitleText());
  }

  /** Returns the key hints in the player's language. */
  public String getDisplayHints() {
    String t = resolveDisplayText(menuScreen.hintsText());
    if (t == null) {
      return "Up/Down, Left/Right, Enter • " + Localization.t("common.back") + ": Esc";
    }
    return t;
  }

  /** Returns the texts of all rows with their current values filled in. */
  public String[] getDisplayItems() {
    String[] out = new String[rows.size()];
    for (int i = 0; i < rows.size(); i++) {
      Row r = rows.get(i);
      // Preserve explicit blank labels for decorative rows in menu profiles.
      // Only synthesize fallback labels when label is truly unspecified.
      String label = (r.label() != null) ? r.label() : defaultLabelForKey(r.key());
      String value = shouldShowValue(r) ? valueTextForKey(r.key()) : null;
      String text = applyValueTemplate(label, value);
      if (KEY_INPUT_PROFILE.equals(r.key())
          && shouldShowBindingStatus(r)
          && bindingStatus != null
          && !bindingStatus.isBlank()) {
        text += " • " + bindingStatus;
      }
      out[i] = text;
    }
    return out;
  }

  /** Returns whether a row is a setting with a range of values. */
  public boolean hasSliderAt(int idx) {
    Row r = rowAt(idx);
    if (r == null) return false;
    return switch (r.key()) {
      case KEY_TEXT_SPEED,
           KEY_BGM_VOLUME,
           KEY_SFX_VOLUME,
           KEY_VOICE_VOLUME,
           KEY_AUTO_PLAY_DELAY,
           KEY_PHYSICS_FIXED_STEP,
           KEY_PHYSICS_MAX_SUBSTEPS,
           KEY_PHYSICS_DEFAULT_FRICTION,
           KEY_DISPLAY_WIDTH,
           KEY_DISPLAY_HEIGHT,
           KEY_UI_FONT_SCALE -> true;
      default -> false;
    };
  }

  /** Returns whether a row is a setting that is on or off. */
  public boolean hasToggleAt(int idx) {
    Row r = rowAt(idx);
    if (r == null) return false;
    return switch (r.key()) {
      case KEY_SKIP_UNREAD,
           KEY_SKIP_AFTER_CHOICES,
           KEY_CLICK_REVEAL_BEFORE_ADVANCE,
           KEY_AUTO_FIT_RESOLUTION,
           KEY_TEXT_TO_SPEECH -> true;
      default -> false;
    };
  }

  /** Returns a row's value as a slider position from 0 to 1; 0 if the row has no slider. */
  public double sliderValue01At(int idx) {
    Row r = rowAt(idx);
    if (r == null) return 0;
    return switch (r.key()) {
      case KEY_TEXT_SPEED -> Scalars.clampFinite((settings.getTextSpeed() - 10.0) / (120.0 - 10.0), 0.0, 1.0);
      case KEY_BGM_VOLUME -> Scalars.clampFinite(settings.getBgmVolume(), 0.0, 1.0);
      case KEY_SFX_VOLUME -> Scalars.clampFinite(settings.getSfxVolume(), 0.0, 1.0);
      case KEY_VOICE_VOLUME -> Scalars.clampFinite(settings.getVoiceVolume(), 0.0, 1.0);
      case KEY_AUTO_PLAY_DELAY -> Scalars.clampFinite((settings.getAutoPlayDelay() - 500.0) / (5000.0 - 500.0), 0.0, 1.0);
      case KEY_PHYSICS_FIXED_STEP -> Scalars.clampFinite(settings.getPhysicsFixedStepMs() / 50.0, 0.0, 1.0);
      case KEY_PHYSICS_MAX_SUBSTEPS -> Scalars.clampFinite((settings.getPhysicsMaxSubSteps() - 1) / 7.0, 0.0, 1.0);
      case KEY_PHYSICS_DEFAULT_FRICTION -> Scalars.clampFinite(settings.getPhysicsDefaultFriction(), 0.0, 1.0);
      case KEY_DISPLAY_WIDTH -> Scalars.clampFinite((settings.getDisplayWidth() - 320.0) / (7680.0 - 320.0), 0.0, 1.0);
      case KEY_DISPLAY_HEIGHT -> Scalars.clampFinite((settings.getDisplayHeight() - 180.0) / (4320.0 - 180.0), 0.0, 1.0);
      case KEY_UI_FONT_SCALE -> Scalars.clampFinite((settings.getUiFontScale() - 0.75) / (2.0 - 0.75), 0.0, 1.0);
      default -> 0.0;
    };
  }

  /** Returns whether a row's setting is on; {@code false} if it isn't a toggle. */
  public boolean toggleValueAt(int idx) {
    Row r = rowAt(idx);
    if (r == null) return false;
    return switch (r.key()) {
      case KEY_SKIP_UNREAD -> settings.isSkipUnreadText();
      case KEY_SKIP_AFTER_CHOICES -> settings.isSkipAfterChoices();
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.isClickRevealBeforeAdvance();
      case KEY_AUTO_FIT_RESOLUTION -> settings.isAutoFitResolution();
      case KEY_TEXT_TO_SPEECH -> settings.isTextToSpeechEnabled();
      default -> false;
    };
  }

  /** Returns the player's factor for the size of interface text. */
  public double getUiFontScale() {
    return settings.getUiFontScale();
  }

  /** Moves the selection by a number of enabled rows, skipping disabled ones. */
  public void moveSelection(int delta) {
    int count = itemCount();
    if (count <= 0 || delta == 0) return;
    int steps = Math.abs(delta);
    int dir = delta > 0 ? 1 : -1;
    int next = selected;
    for (int i = 0; i < steps; i++) {
      next = nextSelectable(next, dir);
    }
    selected = next;
    rememberPrimarySelection(selected);
  }

  /** Selects a row or, if it is disabled, another enabled one. The index is limited to the list. */
  public void setSelected(int idx) {
    int count = itemCount();
    if (count <= 0) {
      selected = 0;
      return;
    }
    int clamped = Math.max(0, Math.min(idx, count - 1));
    if (isItemEnabled(clamped)) {
      selected = clamped;
      rememberPrimarySelection(selected);
      return;
    }
    selected = firstSelectableIndex(clamped);
    rememberPrimarySelection(selected);
  }

  /**
   * Changes the selected setting by a number of steps, as with the left and right keys. A toggle switches
   * whatever the number is.
   */
  public void adjustCurrent(int delta) {
    Row row = rowAt(selected);
    if (row == null || !row.enabled()) return;
    if (handleAction(row, delta, false)) {
      applyLiveVolumes();
      return;
    }

    switch (row.key()) {
      case KEY_TEXT_SPEED -> settings.setTextSpeed(settings.getTextSpeed() + delta);
      case KEY_BGM_VOLUME -> settings.setBgmVolume(settings.getBgmVolume() + delta * 0.05f);
      case KEY_SFX_VOLUME -> settings.setSfxVolume(settings.getSfxVolume() + delta * 0.05f);
      case KEY_VOICE_VOLUME -> settings.setVoiceVolume(settings.getVoiceVolume() + delta * 0.05f);
      case KEY_AUTO_PLAY_DELAY -> settings.setAutoPlayDelay(settings.getAutoPlayDelay() + delta * 100L);
      case KEY_SKIP_UNREAD -> settings.setSkipUnreadText(!settings.isSkipUnreadText());
      case KEY_SKIP_AFTER_CHOICES -> settings.setSkipAfterChoices(!settings.isSkipAfterChoices());
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.setClickRevealBeforeAdvance(!settings.isClickRevealBeforeAdvance());
      case KEY_PHYSICS_FIXED_STEP -> settings.setPhysicsFixedStepMs(Math.max(0, settings.getPhysicsFixedStepMs() + delta * 5));
      case KEY_PHYSICS_MAX_SUBSTEPS -> settings.setPhysicsMaxSubSteps(Math.max(1, settings.getPhysicsMaxSubSteps() + delta));
      case KEY_PHYSICS_DEFAULT_FRICTION -> settings.setPhysicsDefaultFriction(settings.getPhysicsDefaultFriction() + delta * 0.05);
      case KEY_DISPLAY_WIDTH -> settings.setDisplayWidth(settings.getDisplayWidth() + delta * 64);
      case KEY_DISPLAY_HEIGHT -> settings.setDisplayHeight(settings.getDisplayHeight() + delta * 36);
      case KEY_AUTO_FIT_RESOLUTION -> settings.setAutoFitResolution(!settings.isAutoFitResolution());
      case KEY_ACCESSIBILITY_THEME -> settings.setAccessibilityTheme(cycleAccessibilityTheme(settings.getAccessibilityTheme(), delta));
      case KEY_TEXT_TO_SPEECH -> settings.setTextToSpeechEnabled(!settings.isTextToSpeechEnabled());
      case KEY_UI_FONT_SCALE -> settings.setUiFontScale(settings.getUiFontScale() + delta * 0.05);
      case KEY_INPUT_PROFILE -> {
        if (delta > 0) saveBindingsToDisk();
        else loadBindingsFromDisk();
      }
      case KEY_BACK -> closeRequested = true;
      default -> {
      }
    }
    applyLiveVolumes();
  }

  /** Switches or activates the selected row, as with the Enter key. Sliders aren't changed. */
  public void toggleCurrent() {
    Row row = rowAt(selected);
    if (row == null || !row.enabled()) return;
    if (handleAction(row, 0, true)) {
      applyLiveVolumes();
      return;
    }

    switch (row.key()) {
      case KEY_SKIP_UNREAD -> settings.setSkipUnreadText(!settings.isSkipUnreadText());
      case KEY_SKIP_AFTER_CHOICES -> settings.setSkipAfterChoices(!settings.isSkipAfterChoices());
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.setClickRevealBeforeAdvance(!settings.isClickRevealBeforeAdvance());
      case KEY_AUTO_FIT_RESOLUTION -> settings.setAutoFitResolution(!settings.isAutoFitResolution());
      case KEY_ACCESSIBILITY_THEME -> settings.setAccessibilityTheme(cycleAccessibilityTheme(settings.getAccessibilityTheme(), 1));
      case KEY_TEXT_TO_SPEECH -> settings.setTextToSpeechEnabled(!settings.isTextToSpeechEnabled());
      case KEY_INPUT_PROFILE -> loadBindingsFromDisk();
      case KEY_BACK -> closeRequested = true;
      default -> {
      }
    }
    applyLiveVolumes();
  }

  /**
   * Sets a row's value from a slider position, as when dragging with the mouse.
   *
   * @param value01 position from 0 to 1; a toggle is on from 0.5
   */
  public void setValueByIndex(int idx, double value01) {
    Row row = rowAt(idx);
    if (row == null || !row.enabled()) return;

    if (handleAction(row, value01 > 0.5 ? 1 : -1, false)) {
      applyLiveVolumes();
      return;
    }

    double v = Scalars.clampFinite(value01, 0.0, 1.0);
    switch (row.key()) {
      case KEY_TEXT_SPEED -> {
        int min = 10, max = 120;
        int val = (int) Math.round(min + v * (max - min));
        settings.setTextSpeed(val);
      }
      case KEY_BGM_VOLUME -> settings.setBgmVolume((float) v);
      case KEY_SFX_VOLUME -> settings.setSfxVolume((float) v);
      case KEY_VOICE_VOLUME -> settings.setVoiceVolume((float) v);
      case KEY_AUTO_PLAY_DELAY -> {
        long min = 500, max = 5000;
        long val = Math.round(min + v * (max - min));
        settings.setAutoPlayDelay(val);
      }
      case KEY_SKIP_UNREAD -> settings.setSkipUnreadText(v >= 0.5);
      case KEY_SKIP_AFTER_CHOICES -> settings.setSkipAfterChoices(v >= 0.5);
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.setClickRevealBeforeAdvance(v >= 0.5);
      case KEY_PHYSICS_FIXED_STEP -> settings.setPhysicsFixedStepMs(Math.round(v * 50));
      case KEY_PHYSICS_MAX_SUBSTEPS -> settings.setPhysicsMaxSubSteps(1 + (int) Math.round(v * 7));
      case KEY_PHYSICS_DEFAULT_FRICTION -> settings.setPhysicsDefaultFriction(v);
      case KEY_DISPLAY_WIDTH -> {
        int min = 320, max = 7680;
        int val = (int) Math.round(min + v * (max - min));
        settings.setDisplayWidth(val);
      }
      case KEY_DISPLAY_HEIGHT -> {
        int min = 180, max = 4320;
        int val = (int) Math.round(min + v * (max - min));
        settings.setDisplayHeight(val);
      }
      case KEY_AUTO_FIT_RESOLUTION -> settings.setAutoFitResolution(v >= 0.5);
      case KEY_TEXT_TO_SPEECH -> settings.setTextToSpeechEnabled(v >= 0.5);
      case KEY_UI_FONT_SCALE -> settings.setUiFontScale(0.75 + v * (2.0 - 0.75));
      case KEY_INPUT_PROFILE -> {
        if (v > 0.5) saveBindingsToDisk(); else loadBindingsFromDisk();
      }
      case KEY_BACK -> {
        if (v > 0.5) closeRequested = true;
      }
      default -> {
      }
    }
    applyLiveVolumes();
  }

  /** Puts one setting back to its default. Rows that aren't settings are ignored. */
  public void resetValueByIndex(int idx) {
    Row row = rowAt(idx);
    if (row == null || !row.enabled()) return;

    VnSettings defaults = new VnSettings();
    switch (row.key()) {
      case KEY_TEXT_SPEED -> settings.setTextSpeed(defaults.getTextSpeed());
      case KEY_BGM_VOLUME -> settings.setBgmVolume(defaults.getBgmVolume());
      case KEY_SFX_VOLUME -> settings.setSfxVolume(defaults.getSfxVolume());
      case KEY_VOICE_VOLUME -> settings.setVoiceVolume(defaults.getVoiceVolume());
      case KEY_AUTO_PLAY_DELAY -> settings.setAutoPlayDelay(defaults.getAutoPlayDelay());
      case KEY_SKIP_UNREAD -> settings.setSkipUnreadText(defaults.isSkipUnreadText());
      case KEY_SKIP_AFTER_CHOICES -> settings.setSkipAfterChoices(defaults.isSkipAfterChoices());
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.setClickRevealBeforeAdvance(defaults.isClickRevealBeforeAdvance());
      case KEY_PHYSICS_FIXED_STEP -> settings.setPhysicsFixedStepMs(defaults.getPhysicsFixedStepMs());
      case KEY_PHYSICS_MAX_SUBSTEPS -> settings.setPhysicsMaxSubSteps(defaults.getPhysicsMaxSubSteps());
      case KEY_PHYSICS_DEFAULT_FRICTION -> settings.setPhysicsDefaultFriction(defaults.getPhysicsDefaultFriction());
      case KEY_DISPLAY_WIDTH -> settings.setDisplayWidth(defaults.getDisplayWidth());
      case KEY_DISPLAY_HEIGHT -> settings.setDisplayHeight(defaults.getDisplayHeight());
      case KEY_AUTO_FIT_RESOLUTION -> settings.setAutoFitResolution(defaults.isAutoFitResolution());
      case KEY_ACCESSIBILITY_THEME -> settings.setAccessibilityTheme(defaults.getAccessibilityTheme());
      case KEY_TEXT_TO_SPEECH -> settings.setTextToSpeechEnabled(defaults.isTextToSpeechEnabled());
      case KEY_UI_FONT_SCALE -> settings.setUiFontScale(defaults.getUiFontScale());
      default -> {
      }
    }
    applyLiveVolumes();
  }

  /** Returns whether the player asked to close the menu and forgets the request. */
  public boolean consumeCloseRequested() {
    boolean out = closeRequested;
    closeRequested = false;
    return out;
  }

  @Override
  public void update(long deltaMs) { }

  @Override
  public void onExit() {
    new VnSettingsStore().save(settings);
  }

  /** Returns a message about the last action, such as loading key bindings, or an empty string. */
  public String getBindingStatus() { return bindingStatus; }

  /** Replaces the key bindings with those in the player's profile file and shows a status message. */
  public void loadBindingsFromDisk() {
    ActionBindingProfileStore store = new ActionBindingProfileStore(settings.getInputProfilePath());
    bindings = store.load();
    settings.setInputProfileSerialized(bindings.serialize());
    bindingStatus = "Loaded from " + store.getPath();
  }

  /** Returns the key bindings. */
  public ActionBindingProfile getBindings() { return bindings; }

  private void saveBindingsToDisk() {
    ActionBindingProfileStore store = new ActionBindingProfileStore(settings.getInputProfilePath());
    try {
      store.save(bindings);
      settings.setInputProfileSerialized(bindings.serialize());
      bindingStatus = "Saved to " + store.getPath();
    } catch (Exception e) {
      bindingStatus = "Save failed";
    }
  }

  private List<Row> buildRows() {
    List<Row> out = new ArrayList<>();
    if (!menuScreen.items().isEmpty()) {
      for (MenuItemSpec item : menuScreen.items()) {
        if (item == null) continue;
        String id = TextValues.trimOr(item.id(), "item");
        MenuActionSpec action = item.action() == null ? MenuActionSpec.noop() : item.action();
        String key = canonicalKey(action.target() != null ? action.target() : id);
        MenuStyleSpec style = menuProfile.style(TextValues.trimOr(item.styleId(), menuScreen.defaultStyleId()));
        String label = resolveItemLabelText(item.label());
        out.add(new Row(id, key, label, item.enabled(), style, action, item));
      }
    }
    if (!out.isEmpty()) {
      return out;
    }

    MenuStyleSpec style = menuProfile.style(menuScreen.defaultStyleId());
    // Text & reading
    out.add(defaultRow(KEY_TEXT_SPEED, style));
    out.add(defaultRow(KEY_AUTO_PLAY_DELAY, style));
    out.add(defaultRow(KEY_CLICK_REVEAL_BEFORE_ADVANCE, style));
    out.add(defaultRow(KEY_SKIP_UNREAD, style));
    out.add(defaultRow(KEY_SKIP_AFTER_CHOICES, style));
    // Audio
    out.add(defaultRow(KEY_BGM_VOLUME, style));
    out.add(defaultRow(KEY_SFX_VOLUME, style));
    out.add(defaultRow(KEY_VOICE_VOLUME, style));
    // Display
    out.add(defaultRow(KEY_DISPLAY_WIDTH, style));
    out.add(defaultRow(KEY_DISPLAY_HEIGHT, style));
    out.add(defaultRow(KEY_AUTO_FIT_RESOLUTION, style));
    // Accessibility
    out.add(defaultRow(KEY_ACCESSIBILITY_THEME, style));
    out.add(defaultRow(KEY_TEXT_TO_SPEECH, style));
    out.add(defaultRow(KEY_UI_FONT_SCALE, style));
    // Navigation
    out.add(defaultRow(KEY_BACK, style));
    return out;
  }

  private Row defaultRow(String key, MenuStyleSpec style) {
    return new Row(key, key, null, true, style, MenuActionSpec.noop(), null);
  }

  private void ensureBuiltInSettingVisible(List<Row> rows, String key, MenuStyleSpec style) {
    for (Row row : rows) {
      if (row != null && key.equals(row.key())) return;
    }
    for (int i = 0; i < rows.size(); i++) {
      Row row = rows.get(i);
      if (row != null && KEY_BACK.equals(row.key())) {
        rows.add(i, defaultRow(key, style));
        return;
      }
    }
    rows.add(defaultRow(key, style));
  }

  private boolean handleAction(Row row, int delta, boolean confirm) {
    MenuActionSpec action = row.action();
    if (action == null) return false;
    if (handleCustomMenuAction(action, row.id(), confirm)) {
      return true;
    }
    return switch (action.type()) {
      case BACK -> {
        closeRequested = true;
        yield true;
      }
      case QUIT -> {
        if (engine != null) {
          if (!openQuitConfirmationMenu(action.target())) {
            engine.stop();
          }
        } else {
          closeRequested = true;
        }
        yield true;
      }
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
          engine.scenes().push(new LoadMenuScene(engine, saveManager, script, settings, audio, menuProfile));
        } else if (confirm) {
          bindingStatus = "Load menu unavailable in standalone settings";
        }
        yield true;
      }
      case SAVE_MENU -> {
        if (engine != null) {
          // This menu is on top; the story being played is below it.
          VnScene vnScene = engine.scenes().findTopmost(VnScene.class);
          if (vnScene != null) {
            engine.scenes().push(new SaveMenuScene(engine, saveManager, vnScene, defaultScriptName, menuProfile));
          } else if (confirm) {
            bindingStatus = "Save menu requires an active VN scene";
          }
        } else if (confirm) {
          bindingStatus = "Save menu unavailable in standalone settings";
        }
        yield true;
      }
      case OPEN_MENU -> {
        boolean opened = openConfiguredMenu(action.target());
        if (!opened && confirm) {
          bindingStatus = "Menu not found: " + TextValues.trimOr(action.target(), "(empty)");
        }
        yield true;
      }
      case MAIN_MENU -> {
        boolean opened = openConfiguredMenu("main");
        if (!opened && confirm) bindingStatus = "Main menu not found";
        yield true;
      }
      case NOOP -> false;
      case SETTINGS_MENU -> {
        boolean opened = openSettingsMenu(action.target());
        if (!opened && confirm) {
          bindingStatus = "Settings menu not found: " + TextValues.trimOr(action.target(), "settings");
        }
        yield true;
      }
      default -> {
        if (confirm) {
          bindingStatus = "Unsupported settings action: " + action.type().name().toLowerCase(Locale.ROOT);
        }
        yield true;
      }
    };
  }

  private boolean handleCustomMenuAction(MenuActionSpec action, String itemId, boolean confirm) {
    if (action == null || !action.isCustomAction() || engine == null) return false;
    var handler = engine.getMenuActionHandler();
    if (handler == null) return false;
    try {
      return handler.handle(new MenuActionContext(
          engine,
          menuId,
          TextValues.trimOr(itemId, ""),
          defaultScriptName,
          action
      ));
    } catch (Exception ex) {
      LOG.warn("Custom menu action '{}' failed in settings menu", action.actionKey(), ex);
      if (confirm) {
        bindingStatus = "Custom action failed: " + action.actionKey();
      }
      return false;
    }
  }

  private boolean openConfiguredMenu(String targetMenu) {
    String requested = TextValues.trimOr(targetMenu, null);
    if (requested == null) return false;
    if (engine == null) {
      closeRequested = true;
      return true;
    }
    if (!menuProfile.screens().containsKey(requested)) {
      LOG.debug("Configured menu '{}' not found in profile", requested);
      return false;
    }
    MainMenuScene child = new MainMenuScene(engine, settings, saveManager, defaultScriptName, audio, requested);
    engine.scenes().push(child);
    return true;
  }

  private boolean openSettingsMenu(String targetMenu) {
    String requested = TextValues.trimOr(targetMenu, "settings");
    if (requested == null) return false;
    if (!menuProfile.hasScreen(requested)) {
      LOG.debug("Configured settings menu '{}' not found in profile", requested);
      return false;
    }
    if (requested.equalsIgnoreCase(menuId)) return true;
    String preferredSelectionKey = preferredSelectionKeyForSwitch();
    if (engine == null) {
      requestedMenuId = requested;
      requestedSelectionKey = preferredSelectionKey;
      return true;
    }
    SettingsScene child = new SettingsScene(
        engine,
        saveManager,
        defaultScriptName,
        settings,
        audio,
        bindings,
        menuProfile,
        requested
    );
    child.preferSelectionKey(preferredSelectionKey);
    engine.scenes().replace(child);
    return true;
  }

  private boolean openQuitConfirmationMenu(String targetMenu) {
    String requested = TextValues.trimOr(targetMenu, null);
    if (requested == null && menuProfile.screens().containsKey("confirm_exit")) {
      requested = "confirm_exit";
    }
    if (requested == null || requested.isBlank() || requested.equalsIgnoreCase(menuId)) return false;
    return openConfiguredMenu(requested);
  }

  private void startNewGame(String scriptName) {
    if (engine == null) return;
    String resolvedScript = TextValues.trimOr(scriptName, defaultScriptName);
    VnScene vnScene;
    try {
      VnScenario scenario = scenarioLoader.load(resolvedScript);
      vnScene = new VnScene(scenario);
    } catch (Exception e) {
      LOG.warn("Failed to load script '{}': {}", resolvedScript, e.toString());
      vnScene = MenuScenarioFallbacks.scriptLoadErrorScene(resolvedScript, e);
    }
    vnScene.getState().setSourceScriptName(resolvedScript);
    if (audio != null) vnScene.setAudioFacade(audio);
    if (engine.getVnInteropFactory() != null) {
      vnScene.setInterop(engine.getVnInteropFactory().create(engine));
    }
    VnSettings s = vnScene.getState().getSettings();
    s.copyFrom(settings);
    if (audio != null) {
      audio.setBgmVolume(s.getBgmVolume());
      audio.setSfxVolume(s.getSfxVolume());
      audio.setVoiceVolume(s.getVoiceVolume());
    }
    engine.setFixedUpdateStepMs(settings.getPhysicsFixedStepMs(), settings.getPhysicsMaxSubSteps());
    MenuAudioLifecycle.beginGameplay(engine, audio);
    engine.scenes().push(vnScene);
  }

  private int firstSelectableIndex(int fallback) {
    return MenuItemLookup.firstSelectableIndex(itemCount(), fallback, this::isItemEnabled);
  }

  private int resolvePreferredSelectionIndex(String preferredKey) {
    int count = itemCount();
    if (count <= 0) return 0;
    String requestedKey = TextValues.trimOr(preferredKey, null);
    if (requestedKey != null) {
      int match = indexForPrimaryKey(requestedKey);
      if (match >= 0) return match;
    }
    int primary = firstPrimarySelectionIndex();
    if (primary >= 0) return primary;
    return firstSelectableIndex(0);
  }

  private int firstPrimarySelectionIndex() {
    for (int i = 0; i < rows.size(); i++) {
      Row row = rows.get(i);
      if (row != null && row.enabled() && isPrimarySelectionKey(row.key())) return i;
    }
    return -1;
  }

  private int indexForPrimaryKey(String key) {
    if (key == null || key.isBlank()) return -1;
    for (int i = 0; i < rows.size(); i++) {
      Row row = rows.get(i);
      if (row != null && row.enabled() && key.equals(row.key()) && isPrimarySelectionKey(row.key())) return i;
    }
    return -1;
  }

  private String preferredSelectionKeyForSwitch() {
    String remembered = TextValues.trimOr(lastPrimarySelectionKey, null);
    if (remembered != null) return remembered;
    Row current = rowAt(selected);
    if (current != null && current.enabled() && isPrimarySelectionKey(current.key())) {
      return current.key();
    }
    return null;
  }

  private int nextSelectable(int from, int dir) {
    int count = itemCount();
    if (count <= 0) return 0;
    int start = Math.max(0, Math.min(from, count - 1));
    if (!menuScreen.wrapSelection()) {
      int idx = start;
      while (true) {
        idx += dir;
        if (idx < 0 || idx >= count) return from;
        if (isItemEnabled(idx)) return idx;
      }
    }
    int idx = start;
    for (int i = 0; i < count; i++) {
      idx = (idx + dir + count) % count;
      if (isItemEnabled(idx)) return idx;
    }
    return from;
  }

  private void rememberPrimarySelection(int idx) {
    Row row = rowAt(idx);
    if (row == null || !row.enabled() || !isPrimarySelectionKey(row.key())) return;
    lastPrimarySelectionKey = row.key();
  }

  private Row rowAt(int idx) {
    if (idx < 0 || idx >= rows.size()) return null;
    return rows.get(idx);
  }

  private void applyLiveVolumes() {
    if (audio != null) {
      audio.setBgmVolume(settings.getBgmVolume());
      audio.setSfxVolume(settings.getSfxVolume());
      audio.setVoiceVolume(settings.getVoiceVolume());
    }
  }

  private String defaultLabelForKey(String key) {
    return switch (key) {
      case KEY_TEXT_SPEED -> fallbackLocalized("settings.text_speed", "Text Speed");
      case KEY_BGM_VOLUME -> fallbackLocalized("settings.bgm_volume", "Music");
      case KEY_SFX_VOLUME -> fallbackLocalized("settings.sfx_volume", "Sound Effects");
      case KEY_VOICE_VOLUME -> fallbackLocalized("settings.voice_volume", "Voices");
      case KEY_AUTO_PLAY_DELAY -> fallbackLocalized("settings.auto_play_delay", "Auto-Advance");
      case KEY_SKIP_UNREAD -> fallbackLocalized("settings.skip_unread", "Skip Unread");
      case KEY_SKIP_AFTER_CHOICES -> fallbackLocalized("settings.skip_after_choices", "Skip After Choices");
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> fallbackLocalized("settings.click_reveal_before_advance", "Click to Reveal");
      case KEY_PHYSICS_FIXED_STEP -> "Physics: Fixed Step";
      case KEY_PHYSICS_MAX_SUBSTEPS -> "Physics: Max Substeps";
      case KEY_PHYSICS_DEFAULT_FRICTION -> "Physics: Friction";
      case KEY_DISPLAY_WIDTH -> fallbackLocalized("settings.display_width", "Screen Width");
      case KEY_DISPLAY_HEIGHT -> fallbackLocalized("settings.display_height", "Screen Height");
      case KEY_AUTO_FIT_RESOLUTION -> fallbackLocalized("settings.auto_fit_resolution", "Auto-Fit Resolution");
      case KEY_INPUT_PROFILE -> "Input Profile";
      case KEY_ACCESSIBILITY_THEME -> fallbackLocalized("settings.accessibility_theme", "Accessibility Theme");
      case KEY_TEXT_TO_SPEECH -> fallbackLocalized("settings.text_to_speech", "Self-Voicing");
      case KEY_UI_FONT_SCALE -> fallbackLocalized("settings.ui_font_scale", "Text Size");
      case KEY_BACK -> fallbackLocalized("common.back", "Back");
      default -> titleize(key);
    };
  }

  private static String fallbackLocalized(String i18nKey, String fallback) {
    String t = Localization.t(i18nKey);
    return (t == null || t.isBlank() || t.equals(i18nKey)) ? fallback : t;
  }

  private String valueTextForKey(String key) {
    return switch (key) {
      case KEY_TEXT_SPEED -> settings.getTextSpeed() + " ms";
      case KEY_BGM_VOLUME -> toPct(settings.getBgmVolume());
      case KEY_SFX_VOLUME -> toPct(settings.getSfxVolume());
      case KEY_VOICE_VOLUME -> toPct(settings.getVoiceVolume());
      case KEY_AUTO_PLAY_DELAY -> formatDelay(settings.getAutoPlayDelay());
      case KEY_SKIP_UNREAD -> settings.isSkipUnreadText() ? "On" : "Off";
      case KEY_SKIP_AFTER_CHOICES -> settings.isSkipAfterChoices() ? "On" : "Off";
      case KEY_CLICK_REVEAL_BEFORE_ADVANCE -> settings.isClickRevealBeforeAdvance() ? "On" : "Off";
      case KEY_PHYSICS_FIXED_STEP -> settings.getPhysicsFixedStepMs() + " ms";
      case KEY_PHYSICS_MAX_SUBSTEPS -> Integer.toString(settings.getPhysicsMaxSubSteps());
      case KEY_PHYSICS_DEFAULT_FRICTION -> toPct((float) settings.getPhysicsDefaultFriction());
      case KEY_DISPLAY_WIDTH -> settings.getDisplayWidth() + "px";
      case KEY_DISPLAY_HEIGHT -> settings.getDisplayHeight() + "px";
      case KEY_AUTO_FIT_RESOLUTION -> settings.isAutoFitResolution() ? "On" : "Off";
      case KEY_INPUT_PROFILE -> "Save/Load";
      case KEY_ACCESSIBILITY_THEME -> switch (settings.getAccessibilityTheme()) {
        case "highcontrast" -> "High Contrast";
        case "opendyslexic" -> "OpenDyslexic";
        default -> "None";
      };
      case KEY_TEXT_TO_SPEECH -> settings.isTextToSpeechEnabled() ? "On" : "Off";
      case KEY_UI_FONT_SCALE -> Math.round(settings.getUiFontScale() * 100.0) + "%";
      default -> null;
    };
  }

  private static String formatDelay(long delayMs) {
    if (delayMs < 1000) return delayMs + " ms";
    double seconds = delayMs / 1000.0;
    if (seconds == Math.floor(seconds)) return (int) seconds + " s";
    return String.format("%.1f s", seconds);
  }

  private String applyValueTemplate(String label, String value) {
    if (label == null) label = "";
    if (label.isBlank()) return "";
    if (value == null || value.isBlank()) return label;
    if (label.contains("{value}")) return label.replace("{value}", value);
    if (label.contains("%value%")) return label.replace("%value%", value);
    return label + ": " + value;
  }

  private boolean shouldShowValue(Row row) {
    return parseItemExtraBoolean(row, "showValue", true)
        && parseItemExtraBoolean(row, "valueVisible", true)
        && !parseItemExtraBoolean(row, "hideValue", false);
  }

  private boolean shouldShowBindingStatus(Row row) {
    return parseItemExtraBoolean(row, "showBindingStatus", true)
        && !parseItemExtraBoolean(row, "hideBindingStatus", false);
  }

  private boolean parseItemExtraBoolean(Row row, String key, boolean defaultValue) {
    if (row == null || row.itemSpec() == null || row.itemSpec().extras() == null || key == null) return defaultValue;
    String raw = row.itemSpec().extras().get(key);
    if (raw == null || raw.isBlank()) return defaultValue;
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "y", "on" -> true;
      case "false", "0", "no", "n", "off" -> false;
      default -> defaultValue;
    };
  }

  private String resolveItemLabelText(String raw) {
    if (raw == null) return null;
    if (raw.isBlank()) return "";
    return resolveDisplayText(raw);
  }

  private String canonicalKey(String raw) {
    if (raw == null || raw.isBlank()) return "";
    String v = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    return switch (v) {
      case "textspeed", "text_speed", "dialogue_speed" -> KEY_TEXT_SPEED;
      case "bgm", "music", "bgm_volume", "music_volume" -> KEY_BGM_VOLUME;
      case "sfx", "sfx_volume", "sound_volume" -> KEY_SFX_VOLUME;
      case "voice", "voice_volume" -> KEY_VOICE_VOLUME;
      case "autodelay", "auto_delay", "autoplay_delay", "auto_play_delay" -> KEY_AUTO_PLAY_DELAY;
      case "skipunread", "skip_unread" -> KEY_SKIP_UNREAD;
      case "skip_after_choices", "skipchoices", "skip_choices" -> KEY_SKIP_AFTER_CHOICES;
      case "click_reveal_before_advance", "click_reveal_first", "reveal_before_advance", "click_reveal" -> KEY_CLICK_REVEAL_BEFORE_ADVANCE;
      case "physics_fixed_step", "fixed_step", "fixed_step_ms" -> KEY_PHYSICS_FIXED_STEP;
      case "physics_max_substeps", "max_substeps", "max_steps" -> KEY_PHYSICS_MAX_SUBSTEPS;
      case "physics_default_friction", "physics_friction", "default_friction", "friction" -> KEY_PHYSICS_DEFAULT_FRICTION;
      case "display_width", "screen_width", "width", "resolution_width" -> KEY_DISPLAY_WIDTH;
      case "display_height", "screen_height", "height", "resolution_height" -> KEY_DISPLAY_HEIGHT;
      case "auto_fit_resolution", "autofit", "auto_fit", "fit_resolution" -> KEY_AUTO_FIT_RESOLUTION;
      case "input", "input_profile", "bindings", "input_bindings" -> KEY_INPUT_PROFILE;
      case "accessibility_theme", "a11y_theme", "accessibility", "theme" -> KEY_ACCESSIBILITY_THEME;
      case "text_to_speech", "tts", "self_voicing", "self_voicing_enabled" -> KEY_TEXT_TO_SPEECH;
      case "ui_font_scale", "font_scale", "text_scale", "text_size" -> KEY_UI_FONT_SCALE;
      case "back", "close", "return" -> KEY_BACK;
      default -> v;
    };
  }

  private boolean isPrimarySelectionKey(String key) {
    return switch (key) {
      case KEY_TEXT_SPEED,
           KEY_BGM_VOLUME,
           KEY_SFX_VOLUME,
           KEY_VOICE_VOLUME,
           KEY_AUTO_PLAY_DELAY,
           KEY_SKIP_UNREAD,
           KEY_SKIP_AFTER_CHOICES,
           KEY_CLICK_REVEAL_BEFORE_ADVANCE,
           KEY_PHYSICS_FIXED_STEP,
           KEY_PHYSICS_MAX_SUBSTEPS,
           KEY_PHYSICS_DEFAULT_FRICTION,
           KEY_DISPLAY_WIDTH,
           KEY_DISPLAY_HEIGHT,
           KEY_AUTO_FIT_RESOLUTION,
           KEY_ACCESSIBILITY_THEME,
           KEY_TEXT_TO_SPEECH,
           KEY_UI_FONT_SCALE,
           KEY_INPUT_PROFILE -> true;
      default -> false;
    };
  }

  private static String cycleAccessibilityTheme(String current, int delta) {
    String[] themes = {"none", "highcontrast", "opendyslexic"};
    int idx = 0;
    for (int i = 0; i < themes.length; i++) {
      if (themes[i].equalsIgnoreCase(current)) { idx = i; break; }
    }
    int next = ((idx + delta) % themes.length + themes.length) % themes.length;
    return themes[next];
  }

  private String toPct(float v) {
    int pct = Math.round(v * 100f);
    return pct + "%";
  }
}
