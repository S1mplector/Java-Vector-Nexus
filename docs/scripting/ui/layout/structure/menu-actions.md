# Menu Actions & Navigation

What a menu item does when the player picks it. Set it in the [`.menu` file](../../menus/menu-screens.md) with `action`
and, for some actions, `target`:

```properties
item.extras.action=open_menu
item.extras.target=extras
```

The target can also follow the action after a colon, which means the same:

```properties
item.extras.action=open_menu:extras
```

If both are written, the `target` property counts. Case doesn't matter in action names, and `-` counts as `_`.

## All Actions

| Action | Aliases | Effect |
|---|---|---|
| `new_game` | `new`, `start`, `start_game` | Starts the project's entry script |
| `run_script` | `script`, `start_script`, `play_script` | Starts the VNS script named by the target |
| `load_menu` | `load`, `continue` | Opens the load menu. It doesn't load the newest save by itself. |
| `save_menu` | `save` | Opens the save menu |
| `settings_menu` | `settings`, `options` | Opens the menu `settings`, or the settings page named by the target |
| `open_menu` | `submenu`, `menu` | Opens the menu named by the target |
| `back` | `return` | Closes the menu and returns to what was open before |
| `main_menu` | `main`, `title`, `title_menu` | Opens the menu `main`. From the pause menu, it ends the story first, without asking or saving. |
| `quit` | `exit` | Asks before quitting, see [Quitting](#quitting) |
| `history` | `history_menu`, `backlog`, `toggle_history` | Opens the dialogue history |
| `toggle_skip` | `skip` | Switches skipping on or off and closes the pause menu |
| `toggle_auto` | `auto`, `auto_play` | Switches automatic advancing on or off and closes the pause menu |
| `gallery` | `cg`, `cg_gallery` | Opens the built-in gallery of unlocked images, listed in `config/gallery/gallery.properties` |
| `music_room` | `music`, `sound_room`, `jukebox` | Opens the built-in music room with the tracks in `config/gallery/music-room.properties` |
| `noop` | `no_op`, `none` | Nothing. Use it for headings and text. |

Any other name is a [custom action](#custom-actions).

## Where Each Action Works

An action does nothing in a menu where it makes no sense. Which ones work depends on how the menu was opened:

| Action | Title menu and its submenus | Pause menu | Settings pages |
|---|---|---|---|
| `new_game`, `run_script` | yes | no | yes |
| `load_menu`, `settings_menu`, `open_menu`, `main_menu`, `back`, `quit` | yes | yes | yes |
| `save_menu` | no | yes | yes, while a story is open |
| `history`, `toggle_skip`, `toggle_auto` | no | yes | no |
| `gallery`, `music_room` | yes | no | no |

A menu that the pause menu opens with `open_menu` counts as a settings page. Put History, Skip and Auto directly into the
`pause` menu for this reason.

## Moving Between Menus

Menus are stacked. `open_menu` puts a menu on top, and `back` or Esc removes it, so that the previous one appears again.

```properties
# main.menu
item.extras.action=open_menu:extras

# extras.menu
item.credits.action=open_menu:credits
item.back.action=back

# credits.menu
item.back.action=back
```

Use `back` to leave a submenu. `main_menu` also shows the title menu, but opens it once more on top of the others.

`settings_menu` inside a settings page replaces the page instead of stacking it. This suits tabs, such as Audio and Text:
Back then leaves the settings from any of them.

```properties
# settings.menu
item.audio_tab.label=Audio
item.audio_tab.action=settings_menu:settings_audio
```

## Quitting

`quit` opens the menu `confirm_exit`, which every game has. In that menu, `quit` closes the game. To change the
question, write your own `confirm_exit.menu`:

```properties
# config/menu/menus/confirm_exit.menu
titleText=Exit Game
hintsText=Enter: Confirm    Esc: Cancel
layout=submenu
defaultItemStyle=submenu

items=prompt,quit_yes,quit_no

item.prompt.label=Leave this session?
item.prompt.action=noop
item.prompt.enabled=false

item.quit_yes.label=Quit
item.quit_yes.action=quit

item.quit_no.label=Cancel
item.quit_no.action=back
```

To ask with a different menu, name it as the target of `quit`, both where the player chooses Quit and on the item in that
menu that confirms it. If the named screen is missing, the game exits immediately. Try both Cancel and Quit before shipping.

## Custom Actions

A game with its own Java code can add actions. Write any name that isn't in the list above:

```properties
item.website.label=Visit Website
item.website.action=open_url
item.website.target=https://example.com
```

Handle it with a `MenuActionHandler`:

```java
engine.setMenuActionHandler(context -> {
  MenuActionSpec action = context.action();
  if ("open_url".equals(action.actionKey())) {
    openInBrowser(action.target());
    return true;
  }
  return false;
});
```

The `MenuActionContext` also has the engine, the IDs of the menu and the item, and the default script. Return `true` if
the action was handled. Otherwise the item does nothing. Built-in actions never reach the handler.

The loader reports a custom action as `Unknown menu action 'open_url' …; falling back to noop`. That message is expected
for a custom handler. In Java, `action.type()` is `NOOP` for a custom action, but `action.isCustomAction()` is true and `action.actionKey()` retains the supplied name. Check the spelling if your handler never runs.

## Test a Menu Route

1. Follow each `open_menu` from the title screen. Make sure the target file exists and has a way back. A registry entry alone cannot create a screen.
2. Visit a shared submenu from two different menus. Select Back, then repeat with Esc. Each path should return to its own caller.
3. Test again from Pause if you reuse the menu during play. Check the [action table](#where-each-action-works) if a visible item does nothing.
4. Launch each `run_script` once from a packaged game. Match the path and letter case to the packaged file.

## Troubleshooting

| Problem | Cause |
|---|---|
| `OPEN_MENU action requires a target` | Add `target` or use `open_menu:<id>` |
| `targets unknown menu '…'` | No menu has this ID. Compare it with the file name. |
| `Target for action '…' is ignored` | Use targets for `open_menu`, `run_script`, `settings_menu`, `quit` and custom actions. Avoid a target on `load_menu`. Despite the warning the title and settings menus pass it as the script for loading saves, while Pause ignores it. |
| `Unknown menu action 'new game'` | Names have underscores: `new_game` |
| The item can't be selected | It has `enabled=false`, possibly [inherited](menu-inheritance.md#files-that-replace-a-built-in-menu) from a built-in menu |
| The item does nothing | The action doesn't work in this kind of menu, see [the table](#where-each-action-works) |

## Related Docs

- [Menu Screens](../../menus/menu-screens.md)
- [Menu Registry & File Discovery](menu-registry.md)
- [Textbox Action Buttons](../components/textbox-action-buttons.md), which have their own list of actions
