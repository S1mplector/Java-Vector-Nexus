package com.jvn.core.menu;

/**
 * Lets a game react to menu actions that the engine doesn't know. It is set on the {@code Engine} and called on
 * the game's thread when the player chooses such an item.
 */
@FunctionalInterface
public interface MenuActionHandler {
  /**
   * Runs an action.
   *
   * @return whether the action was handled; if not, the menu treats the item as one that does nothing
   */
  boolean handle(MenuActionContext context);
}
