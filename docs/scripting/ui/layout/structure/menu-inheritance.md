# Menu Inheritance & Composition

Menus, layouts and styles can build on each other, so that a variant contains only its differences. Write
`extends=<id>`, with the ID of another file of the same kind:

```properties
# config/menu/styles/danger.style
extends=default
itemColor=#FF4444
itemSelectedColor=#FF0000
```

A parent can extend another one in turn. It doesn't have to be in the registry, as long as its file is in one of the
[folders that are searched](menu-registry.md#file-search-paths).

## Where the Values Come From

Each file starts with a complete set of values and replaces those that it contains:

| The file | starts with |
|---|---|
| has `extends` | the values of the parent |
| has the ID of a built-in definition, such as `main.menu` or `slots.layout` | the built-in values |
| is a new layout or style | the values of the built-in `default` |
| is a new menu | layout and style `default`, and no items |

The last two rows mean the engine's own `default`, not your project's `default.layout` or `default.style`. Write
`extends=default` to build on those.

## Items

`items` decides which items a menu has:

| The child contains | Result |
|---|---|
| neither `items` nor `item.*` | All items of the parent |
| `items=…` | Exactly these items, in this order |
| `item.*` without `items` | **Only** the items mentioned, in no particular order |
| `itemsMode=explicit` and an empty `items=` | No items |

An item that the parent has too starts with the parent's values, so it needs only what changes.

> [!IMPORTANT]
> To change one item, repeat the whole `items` list. With only `item.quit.label=…`, the menu would consist of nothing but
> Quit.

```properties
# config/menu/menus/hard_mode.menu
extends=main
items=new_game,load,settings,quit

item.new_game.label=New Game (Hard)
item.new_game.action=run_script:scripts/hard_mode.vns

item.load.enabled=false
```

To add an item, put it in the list as well:

```properties
extends=main
items=new_game,load,settings,bonus,quit

item.bonus.label=Bonus Chapter
item.bonus.action=run_script:scripts/bonus.vns
```

`defaultItemStyle` in the child applies to new items and to those that never had a style. An item for which the parent
file already decided the style keeps it; set `item.<id>.style` to change that.

### Files That Replace a Built-In Menu

A file such as `extras.menu` or `settings.menu` starts with the engine's version of that menu. If you use an item ID that
exists there, the item keeps everything you don't set, including `enabled=false`:

| Built-in menu | Items |
|---|---|
| `main` | `new_game`, `load`, `settings`, `extras`, `quit` |
| `extras` | `music_room` and `cg_gallery` (both disabled), `credits`, `back` |
| `credits` | `line_engine`, `line_author`, `line_music`, `line_thanks` (all disabled), `back` |
| `confirm_exit` | `prompt` (disabled), `quit_yes`, `quit_no` |
| `pause` | `resume`, `save`, `load`, `settings`, `main_menu` |
| `load` | `save_slot` |
| `save` | `new_slot`, `save_slot` |
| `settings` | the [settings](../screens/settings-screen.md#built-in-settings), `back` |
| `help` | `controls_header`, `controls_body`, `save_header`, `save_body`, `editor_header`, `editor_body` (all disabled), `back` |
| `history` | `history_entry` (disabled) |

To switch on the gallery in your own `extras.menu`, for example, both lines are needed:

```properties
# config/menu/menus/extras.menu
items=cg_gallery,credits,back
item.cg_gallery.action=gallery
item.cg_gallery.enabled=true
```

Items in the built-in submenus also name their style, such as `submenu` or `settings`. To give them another look, change
that [style](../../menus/menu-styles.md), or set `item.<id>.style`.

## Removing an Inherited Value

| Value | How |
|---|---|
| `titleText`, `subtitleText`, `hintsText`, `label` | Write the key with nothing after it: `hintsText=`. An empty `titleText` shows "JVN", so write `titleText=\u00a0` (a space) instead. |
| Prefixes in styles | See [Item Prefixes](../../menus/menu-styles.md#item-prefixes) |
| Everything else | Not possible; an empty value means the inherited one. Start from a parent that doesn't have it. |

## Example: A Family of Styles

```properties
# config/menu/styles/dark.style
extends=default
itemColor=#B8C4D8
itemSelectedColor=#FF6B6B
backgroundColor=#0A0A0F
titleColor=#FF4444
```

```properties
# config/menu/styles/dark_neon.style
extends=dark
itemColor=#00CCFF
itemSelectedColor=#FF00FF
titleColor=#00FFCC
```

`dark_neon` has the background of `dark`, its own colors for text, and everything else from `default`.

Use `extends` for variants. If a file replaces most values anyway, leave it out. Menus that only share a look need no
inheritance at all: let them use the same `layout` and `defaultItemStyle`.

## Mistakes

| Mistake | Result |
|---|---|
| Two files extend each other | `Circular style inheritance detected at 'a'`, and the chain is cut at that point |
| The parent of a menu doesn't exist | `Menu screen 'x' extends missing menu 'y'` |
| The parent of a layout or style doesn't exist | The built-in `default` is used **without a message**. Check the spelling if a variant looks like the default. |
| A `.menu` file extends a layout or style | Only files of the same kind can be extended |

## Related Docs

- [Menu Registry & File Discovery](menu-registry.md)
- [Menu Screens](../../menus/menu-screens.md)
- [Menu Layouts](menu-layouts.md)
- [Menu Styles](../../menus/menu-styles.md)
