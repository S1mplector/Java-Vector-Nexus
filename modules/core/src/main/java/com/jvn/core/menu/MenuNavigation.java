package com.jvn.core.menu;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;
import com.jvn.core.input.ActionBindingProfile;
import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioLoader;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.save.VnSaveManager;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where a menu leads: other menus, a new story or the game's own actions. All menus share these rules, and each
 * keeps only what is special about it.
 *
 * <p>Without an engine nothing can be opened, so every method then does nothing.
 */
final class MenuNavigation {
  private static final Logger LOG = LoggerFactory.getLogger(MenuNavigation.class);
  private static final String CONFIRM_EXIT = "confirm_exit";

  private final Engine engine;
  private final String menuId;
  private final MenuProfile profile;
  private final VnSettings settings;
  private final VnSaveManager saveManager;
  private final String defaultScriptName;
  private final Supplier<AudioFacade> audio;

  /**
   * Creates the navigation of one menu.
   *
   * @param engine may be {@code null}
   * @param menuId the menu that this belongs to
   * @param settings the player's settings, which opened menus change and new stories copy
   * @param defaultScriptName script to use when an action names none
   * @param audio returns the audio at the time of an action, or {@code null} if there is none
   */
  MenuNavigation(Engine engine, String menuId, MenuProfile profile, VnSettings settings,
                 VnSaveManager saveManager, String defaultScriptName, Supplier<AudioFacade> audio) {
    this.engine = engine;
    this.menuId = menuId;
    this.profile = profile;
    this.settings = settings;
    this.saveManager = saveManager;
    this.defaultScriptName = defaultScriptName;
    this.audio = audio;
  }

  /**
   * Opens a menu made of configured items.
   *
   * @return the opened menu, or {@code null} if the game has no such menu
   */
  MainMenuScene openMenu(String target) {
    String requested = TextValues.trimToNull(target);
    if (requested == null || engine == null) return null;
    if (!profile.hasScreen(requested)) {
      LOG.debug("Configured menu '{}' not found in profile", requested);
      return null;
    }
    MainMenuScene menu =
        new MainMenuScene(engine, settings, saveManager, defaultScriptName, audio.get(), requested);
    engine.scenes().push(menu);
    return menu;
  }

  /**
   * Opens the menu that asks before quitting.
   *
   * @param target the menu to ask with; blank means {@code confirm_exit}
   * @return the opened menu, or {@code null} if the game can quit at once: it has no such menu, or it is this one
   */
  MainMenuScene openQuitConfirmation(String target) {
    String requested = TextValues.trimOr(target, CONFIRM_EXIT);
    return requested.equalsIgnoreCase(menuId) ? null : openMenu(requested);
  }

  /** Opens a settings page. A blank target means the main one. */
  void openSettings(String target) {
    if (engine == null) return;
    engine.scenes().push(new SettingsScene(engine, saveManager, defaultScriptName, settings, audio.get(),
        ActionBindingProfile.deserialize(settings.getInputProfileSerialized()), profile,
        TextValues.trimOr(target, "settings")));
  }

  /** Opens the menu for loading saves of a script. A blank name means the default script. */
  void openLoadMenu(String scriptName) {
    if (engine == null) return;
    engine.scenes().push(new LoadMenuScene(engine, saveManager, TextValues.trimOr(scriptName, defaultScriptName),
        settings, audio.get(), profile));
  }

  /**
   * Opens the menu for saving the story that is played below the open menus.
   *
   * @return whether there is such a story
   */
  boolean openSaveMenu() {
    VnScene story = engine == null ? null : engine.scenes().findTopmost(VnScene.class);
    if (story == null) return false;
    engine.scenes().push(new SaveMenuScene(engine, saveManager, story, defaultScriptName, profile));
    return true;
  }

  /** Starts a story from its beginning. A blank name means the default script. */
  void startStory(String scriptName) {
    startStory(scriptName, "");
  }

  /**
   * Starts a story with the player's settings. If it can't be loaded, the opened scene shows the error.
   *
   * @param scriptName blank means the default script
   * @param entryLabel the label to start at; blank means the beginning
   */
  void startStory(String scriptName, String entryLabel) {
    if (engine == null) return;
    String script = TextValues.trimOr(scriptName, defaultScriptName);
    VnScene story;
    int startIndex = 0;
    try {
      VnScenario scenario = new VnScenarioLoader().load(script);
      if (entryLabel != null && !entryLabel.isBlank()) {
        Integer index = scenario.getLabelIndex(entryLabel);
        if (index == null) throw new IllegalArgumentException("Unknown entry label @" + entryLabel);
        startIndex = index;
      }
      story = new VnScene(scenario);
    } catch (Exception e) {
      LOG.warn("Failed to load script '{}': {}", script, e.toString());
      story = MenuScenarioFallbacks.scriptLoadErrorScene(script, e);
    }
    story.getState().setSourceScriptName(script);
    connect(story);
    story.getState().getSettings().copyFrom(settings);
    applyVolumes(story);
    engine.setFixedUpdateStepMs(settings.getPhysicsFixedStepMs(), settings.getPhysicsMaxSubSteps());
    MenuAudioLifecycle.beginGameplay(engine, audio.get());
    if (startIndex > 0) {
      story.preflightState(startIndex);
      story.getState().setCurrentNodeIndex(startIndex);
    }
    engine.scenes().push(story);
  }

  /** Gives a story the audio and the commands of the game. */
  void connect(VnScene story) {
    if (audio.get() != null) story.setAudioFacade(audio.get());
    if (engine != null && engine.getVnInteropFactory() != null) {
      story.setInterop(engine.getVnInteropFactory().create(engine));
    }
  }

  /** Sets the volumes of the audio to those in the settings of a story. */
  void applyVolumes(VnScene story) {
    AudioFacade current = audio.get();
    if (current == null) return;
    VnSettings chosen = story.getState().getSettings();
    current.setBgmVolume(chosen.getBgmVolume());
    current.setSfxVolume(chosen.getSfxVolume());
    current.setVoiceVolume(chosen.getVoiceVolume());
  }

  /**
   * Lets the game's own handler run a custom action.
   *
   * @param item the id of the chosen item; may be {@code null}
   * @param onFailure runs if the handler throws an exception, which is also logged
   * @return whether the handler dealt with the action; if not, the menu should run it
   */
  boolean runCustomAction(MenuActionSpec action, String item, Runnable onFailure) {
    if (action == null || !action.isCustomAction() || engine == null) return false;
    MenuActionHandler handler = engine.getMenuActionHandler();
    if (handler == null) return false;
    try {
      return handler.handle(
          new MenuActionContext(engine, menuId, TextValues.trimOr(item, ""), defaultScriptName, action));
    } catch (Exception ex) {
      LOG.warn("Custom menu action '{}' failed in menu '{}'", action.actionKey(), menuId, ex);
      onFailure.run();
      return false;
    }
  }

  /** Lets the game's own handler run a custom action, like {@link #runCustomAction(MenuActionSpec, String, Runnable)}. */
  boolean runCustomAction(MenuActionSpec action, String item) {
    return runCustomAction(action, item, () -> { });
  }
}
