package com.jvn.core.menu;

import com.jvn.core.engine.Engine;
import com.jvn.core.menu.config.MenuActionSpec;

/**
 * What a {@link MenuActionHandler} needs to know to run a custom action.
 *
 * @param engine the running engine, for example to open a scene
 * @param sourceMenuId the menu that the action was chosen in
 * @param sourceItemId id of the chosen item; empty if it isn't known
 * @param defaultScriptName script that a new game starts with
 * @param action the action as written in the menu's file, with its target
 */
public record MenuActionContext(
    Engine engine,
    String sourceMenuId,
    String sourceItemId,
    String defaultScriptName,
    MenuActionSpec action
) {
}
