package com.jvn.core.menu.config;

import java.util.Locale;
import java.util.Set;

/**
 * The built-in menu actions. {@link MenuActionSpec} adds the target that some of them need. What an action does
 * is up to the menu it is used in: the title screen, for example, ignores those that need a running story.
 */
public enum MenuActionType {
  /** Starts the game's default script. */
  NEW_GAME,
  /** Opens the load menu. In the load menu itself, it loads the selected save. */
  LOAD_MENU,
  /** Opens the save menu. In the save menu itself, it saves. */
  SAVE_MENU,
  /** Opens the settings, or another settings page named by the target. */
  SETTINGS_MENU,
  /** Opens the history of the dialogue. */
  HISTORY_MENU,
  /** Switches skipping of the running story on or off. */
  TOGGLE_SKIP,
  /** Switches automatic advancing of the running story on or off. */
  TOGGLE_AUTO,
  /** Goes to the main menu. */
  MAIN_MENU,
  /** Opens the menu named by the target. */
  OPEN_MENU,
  /** Starts the script named by the target. */
  RUN_SCRIPT,
  /** Closes the menu. */
  BACK,
  /** Quits the game, after asking if the game has a menu for that. */
  QUIT,
  /** Opens the gallery with unlocked images. */
  GALLERY,
  /** Opens the music room with unlocked tracks. */
  MUSIC_ROOM,
  /** Does nothing. Also stands for actions that aren't built in. */
  NOOP;

  /** All names that {@link #parse} knows. The two lists must be changed together. */
  private static final Set<String> ACCEPTED_TOKENS = Set.of(
      "new", "new_game", "start", "start_game",
      "load", "load_menu", "continue",
      "save", "save_menu",
      "settings", "settings_menu", "options",
      "history", "history_menu", "backlog", "toggle_history",
      "skip", "toggle_skip",
      "auto", "toggle_auto", "auto_play",
      "main", "main_menu", "title", "title_menu",
      "open_menu", "submenu", "menu",
      "run_script", "script", "start_script", "play_script",
      "back", "return", "quit", "exit",
      "gallery", "cg", "cg_gallery",
      "music", "music_room", "sound_room", "jukebox",
      "noop", "no_op", "none");

  /** Every canonical token and alias accepted by {@link #parse(String)}. */
  public static Set<String> acceptedTokens() {
    return ACCEPTED_TOKENS;
  }

  /**
   * Reads an action name or alias. Case doesn't matter, and hyphens count as underscores. Blank and unknown
   * names mean {@link #NOOP}.
   */
  public static MenuActionType parse(String raw) {
    if (raw == null || raw.isBlank()) return NOOP;
    String v = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    return switch (v) {
      case "new", "new_game", "start", "start_game" -> NEW_GAME;
      case "load", "load_menu", "continue" -> LOAD_MENU;
      case "save", "save_menu" -> SAVE_MENU;
      case "settings", "settings_menu", "options" -> SETTINGS_MENU;
      case "history", "history_menu", "backlog", "toggle_history" -> HISTORY_MENU;
      case "skip", "toggle_skip" -> TOGGLE_SKIP;
      case "auto", "toggle_auto", "auto_play" -> TOGGLE_AUTO;
      case "main", "main_menu", "title", "title_menu" -> MAIN_MENU;
      case "open_menu", "submenu", "menu" -> OPEN_MENU;
      case "run_script", "script", "start_script", "play_script" -> RUN_SCRIPT;
      case "back", "return" -> BACK;
      case "quit", "exit" -> QUIT;
      case "gallery", "cg", "cg_gallery" -> GALLERY;
      case "music", "music_room", "sound_room", "jukebox" -> MUSIC_ROOM;
      default -> NOOP;
    };
  }
}
