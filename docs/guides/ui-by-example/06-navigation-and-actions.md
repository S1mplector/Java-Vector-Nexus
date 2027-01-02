# UI By Example (Navigation, Scripts, and Custom Actions)

Build a nested menu flow with back-stack navigation, direct VNS launches, built-in destinations, and one application-defined action.

**Difficulty:** Intermediate
**Time:** 25 minutes
**Concepts:** `open_menu`, `back`, `run_script`, history, Auto/Skip, custom action handlers

---

## Build an Extras Hub

```properties
# config/menu/menus/extras.menu
titleText=Extras
hintsText=Enter: Select    Esc: Back
layout=submenu
defaultItemStyle=submenu
items=bonus,gallery,music,website,back

item.bonus.label=Bonus Scene
item.bonus.action=run_script
item.bonus.target=scripts/story/bonus.vns

item.gallery.label=Gallery
item.gallery.action=gallery

item.music.label=Music Room
item.music.action=music_room

item.website.label=Project Website
item.website.action=open_website
item.website.target=https://example.com

item.back.label=Back
item.back.action=back
```

If you use a registry, add `extras` to `menus=`. Include `extras` in the main menu’s `items=` and keep these properties from the last lesson.

```properties
item.extras.label=Extras
item.extras.action=open_menu
item.extras.target=extras
```

`back` returns to the previous menu on the stack. From Extras, `main_menu` opens another copy of the main menu. Use `back` to close Extras.

---

## Split and Shorthand Syntax

These declarations are equivalent:

```properties
item.extras.action=open_menu
item.extras.target=extras
```

```properties
item.extras.action=open_menu:extras
```

Use split syntax when a target is long or frequently edited. Shorthand is useful in small navigation files.

---

## Built-In Actions

| Action | Result |
|---|---|
| `new_game` | Starts the default new-game flow |
| `run_script:<path>` | Launches a specific VNS script |
| `load_menu` / `save_menu` | Opens the load screen / opens the save screen during a story |
| `settings_menu` | Opens settings |
| `history` | Opens dialogue history from the pause menu |
| `toggle_auto` / `toggle_skip` | Changes VN playback mode from the pause menu |
| `open_menu:<id>` | Pushes a named menu screen |
| `back` | Pops the current menu |
| `main_menu` | Returns to the main menu |
| `gallery` / `music_room` | Opens the built-in extras surfaces |
| `quit` | Opens the exit confirmation. Choosing Quit there exits the game. |
| `noop` | Intentionally performs no action |

Put History, Auto, Skip and Save in `pause.menu`. They do nothing in the title menu and its Extras submenu. See [where each action works](../../scripting/ui/layout/structure/menu-actions.md#where-each-action-works).

---

## Register a Custom Action

Unknown action names are preserved so the engine host can handle them:

```java
engine.setMenuActionHandler(context -> {
    var action = context.action();
    if ("open_website".equals(action.actionKey()) && "https://example.com".equals(action.target())) {
        openExternalUrl(action.target());
        return true;
    }
    return false;
});
```

Supply `openExternalUrl` in your host. Without a handler, remove `website` from the list or set `item.website.enabled=false`. Return `true` only when the action was handled. Custom actions are application code: validate untrusted targets and document which module or plugin owns the action.

---

## Navigation Patterns

### Hub and spoke

```text
main -> extras -> gallery
              -> music room
              -> bonus script
```

The built-in Gallery and Music Room return to Extras when closed. Starting the bonus script launches a story.

### Confirmation flow

```properties
item.quit.action=quit
```

The built-in confirmation screen contains `quit` and `back`. This prevents accidental destructive actions without inventing a separate dialog runtime.

---

## Test the Graph

- Follow every visible destination.
- Confirm every submenu has a reachable escape.
- Verify `back` returns to the actual caller.
- Test direct script paths on a case-sensitive filesystem.
- Confirm unknown custom actions are handled and logged appropriately.
- Test keyboard, pointer, and controller navigation where supported.

---

## Key Takeaways

1. Use `open_menu` and `back` for nested navigation.
2. Use `run_script` when a menu item launches a specific story file.
3. Gallery, music room, history, Auto, and Skip have built-in actions.
4. Custom names survive parsing and can be handled by the engine host.
5. Audit the menu graph as behavior, not only as valid properties files.

---

## Next

Reduce duplication and create custom compositions in [Layouts, Inheritance, and Bespoke Buttons](07-layouts-inheritance-and-buttons.md).

[Back to UI By Example](../ui-by-example.md)
