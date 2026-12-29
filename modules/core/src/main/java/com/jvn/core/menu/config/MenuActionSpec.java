package com.jvn.core.menu.config;

import com.jvn.core.text.TextValues;
import java.util.Locale;

/**
 * What a menu item does. An action name that isn't built in is kept in {@code rawAction}, so that a game can
 * handle it itself.
 *
 * @param type the built-in action, or {@code NOOP} for a custom one
 * @param target what the action applies to, such as a menu id or script name; may be {@code null}
 * @param rawAction the action as written in the config file; may be {@code null}
 */
public record MenuActionSpec(MenuActionType type, String target, String rawAction) {
  /** Trims the texts. Blank ones become {@code null}, and a {@code null} type becomes {@code NOOP}. */
  public MenuActionSpec {
    type = type == null ? MenuActionType.NOOP : type;
    target = TextValues.trimToNull(target);
    rawAction = TextValues.trimToNull(rawAction);
  }

  /** Creates a built-in action, written with its usual name. */
  public MenuActionSpec(MenuActionType type, String target) {
    this(type, target, canonicalActionName(type));
  }

  /** Returns the action that does nothing. */
  public static MenuActionSpec noop() {
    return new MenuActionSpec(MenuActionType.NOOP, null, "noop");
  }

  /**
   * Reads an action from a config file. The target can also follow the action name after a colon, as in
   * {@code open_menu:extras}, if {@code rawTarget} is blank.
   *
   * @param rawAction the action; {@code null} gives one that does nothing
   * @param rawTarget what the action applies to; may be {@code null}
   */
  public static MenuActionSpec parse(String rawAction, String rawTarget) {
    String action = rawAction == null ? "" : rawAction.trim();
    String target = TextValues.trimToNull(rawTarget);
    if (!action.isEmpty() && target == null) {
      int colon = action.indexOf(':');
      if (colon > 0 && colon < action.length() - 1) {
        target = TextValues.trimToNull(action.substring(colon + 1));
        action = action.substring(0, colon);
      }
    }
    MenuActionType parsedType = MenuActionType.parse(action);
    return new MenuActionSpec(parsedType, target, action);
  }

  /** Returns the action as it was written or, if that is missing, the built-in action's name. */
  public String actionKey() {
    return rawAction != null ? rawAction : canonicalActionName(type);
  }

  /**
   * Returns whether the action's name isn't built in, so that only the game's own menu action handler can run
   * it.
   */
  public boolean isCustomAction() {
    if (rawAction == null || rawAction.isBlank()) return false;
    if (type != MenuActionType.NOOP) return false;
    String v = rawAction.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    return !("noop".equals(v) || "no_op".equals(v) || "none".equals(v));
  }

  /** Returns the name under which an action is written in config files. {@code null} gives {@code noop}. */
  private static String canonicalActionName(MenuActionType type) {
    if (type == null) return "noop";
    return switch (type) {
      case NEW_GAME -> "new_game";
      case LOAD_MENU -> "load_menu";
      case SAVE_MENU -> "save_menu";
      case SETTINGS_MENU -> "settings_menu";
      case HISTORY_MENU -> "history";
      case TOGGLE_SKIP -> "toggle_skip";
      case TOGGLE_AUTO -> "toggle_auto";
      case MAIN_MENU -> "main_menu";
      case OPEN_MENU -> "open_menu";
      case RUN_SCRIPT -> "run_script";
      case BACK -> "back";
      case QUIT -> "quit";
      case GALLERY -> "gallery";
      case MUSIC_ROOM -> "music_room";
      case NOOP -> "noop";
    };
  }
}
