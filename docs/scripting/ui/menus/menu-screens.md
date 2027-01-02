# Menu Screens

A `.menu` file defines one menu: its title, its items, and what each item does.

```properties
# config/menu/menus/main.menu
titleText=My Game
hintsText=Up/Down: Select    Enter: Confirm
layout=default
defaultItemStyle=default

items=new_game,load,settings,quit

item.new_game.label=New Game
item.new_game.action=new_game

item.load.label=Continue
item.load.action=load_menu

item.settings.label=Settings
item.settings.action=settings_menu

item.quit.label=Quit
item.quit.action=quit
```

The ID is the file name without its extension. Some IDs have a fixed purpose: `main` is the title menu, `pause` opens with
Esc during the story, and `load`, `save`, `settings`, `history` and `confirm_exit` are opened by the matching actions.
Files with these names [change the built-in menu](../layout/structure/menu-inheritance.md#files-that-replace-a-built-in-menu).

## Screen Properties

| Property | Default | Description |
|----------|---------|-------------|
| `items` | - | IDs of the items in their order, separated by commas |
| `titleText` | depends on the menu | Title. To hide it, write a space as `titleText=\u00a0`. |
| `subtitleText` | none | Line below the title |
| `hintsText` | depends on the menu | Key hints at the bottom. Empty hides them. |
| `layout` | `default` | ID of the [layout](../layout/structure/menu-layouts.md) |
| `defaultItemStyle` | `default` | ID of the [style](menu-styles.md) for the title, hints, background and items |
| `wrapSelection` | `true` | Whether moving past the last item selects the first |
| `backgroundAsset` | the style's | Background image of this menu, see [Background](menu-styles.md#background) |
| `extends` | - | Another menu to start from, see [Menu Inheritance](../layout/structure/menu-inheritance.md) |
| `itemsMode` | - | `explicit` keeps an empty `items` empty instead of using the parent's items |

`layoutId` is an old name of `layout` and still works, with a warning.

If a logo is set in [`menu.theme`](../../../project-setup/content/title-screen.md), the title menu and its submenus show
it instead of the title.

Texts can be [localization](../../vns/runtime/vns-localization.md) keys, such as `i18n:menu.settings`.

## Item Properties

Write each as `item.<id>.<property>`.

| Property | Default | Description |
|----------|---------|-------------|
| `label` | made from the action or ID | Text |
| `action`, `target` | `noop` | What the item does, see [Menu Actions](../layout/structure/menu-actions.md) |
| `enabled` | `true` | `false` shows the item in the disabled style; it can't be selected |
| `style` | `defaultItemStyle` | Style of this item |
| `fontFamily`, `fontWeight`, `fontSize` | the style's | Font of this item |
| `icon` | - | Image in front of the label, 12–36 pixels high. SVG files work here. |

Without `items`, the IDs are taken from the `item.…` keys, but their order isn't defined. Always write `items`.

> [!NOTE]
> Keys that the engine doesn't know have no effect. The loader reports them only if they look like a misspelled known
> key. Java code can read them with `MenuItemSpec.extras()`.

### Item Images

| Property | Description |
|----------|-------------|
| `bgAsset` | Image behind the item |
| `bgSelectedAsset` | Image while the item is selected |
| `bgDisabledAsset` | Image while `enabled=false` |

They take precedence over the style's [button images](menu-styles.md#button-images), with one exception: a selected item
without `bgSelectedAsset` uses the style's selected image before its own `bgAsset`.

### Label Position

| Property | Description |
|----------|-------------|
| `textAlign` | `left`, `center` or `right`; the layout's `textAlign` by default |
| `textPaddingX`, `textPaddingY` | Replace the style's `buttonTextPaddingX` and `buttonTextPaddingY` |
| `textX` | Left edge of the label within the item. Overrides the alignment. |
| `textBaselineY` | Baseline of the label within the item |

`textX` and `textBaselineY` are fractions of the item's size up to 1, and pixels above.

### Item Bounds

By default, items are listed below each other as the layout says. Give an item its own rectangle to place it anywhere:

```properties
item.start.boundsX=0.18
item.start.boundsY=0.40
item.start.boundsWidth=0.52
item.start.boundsHeight=0.10
```

- Values up to 1 are fractions of the screen, and larger ones are pixels.
- All four must be set. Otherwise they are ignored, with a message.
- The rectangle is kept on the screen.
- The item still takes up its row in the list, which matters if you place only some of them yourself.

If the clickable area isn't a rectangle, describe it with at least three points, as fractions of the item:

```properties
item.start.boundsPoints=0,0.3;0.08,0;0.92,0;1,0.3;1,1;0,1
```

This limits only where the item can be clicked. Images are still drawn in the whole rectangle, so give them transparent
corners.

### Static Text Blocks

Headings and paragraphs are items with `renderAs`:

| `renderAs` | Also | Effect |
|-------|---|--------|
| `section` | `header` | Heading with a line |
| `body` | `paragraph`, `text` | Paragraph that wraps |
| `note` | `card` | Paragraph that wraps, in a box |

```properties
items=controls_header,controls_body,back

item.controls_header.label=Controls
item.controls_header.enabled=false
item.controls_header.renderAs=section
item.controls_header.fontWeight=BOLD

item.controls_body.label=Click or press Enter to advance. Esc opens the pause menu.
item.controls_body.enabled=false
item.controls_body.renderAs=body
item.controls_body.rowSpan=3
item.controls_body.fontSize=16

item.back.label=Back
item.back.action=back
```

Set `enabled=false`, or the keyboard stops at the text. Disabled text has the style's `itemDisabledColor`.

| Property | Default | Description |
|-------|---|-------------|
| `rowSpan` (or `rows`) | 1 | Height in rows of the list (1–32). Lines that don't fit are left out. |
| `bodyAlign` | the layout's `textAlign` | `left`, `center` or `right` |
| `bodyPaddingX`, `bodyPaddingY` | the style's button text padding | Inner margins in pixels |
| `bodyLineHeight` | 1.35 × font size | Distance between lines in pixels |

Write `\n` in the label to start a new paragraph. See [Help Screen](../layout/screens/help-screen.md) for a whole page.

### Properties for Certain Menus

- Save and load menus have properties for pictures, pages and favorites. See
  [Save & Load Screens](../layout/screens/save-load-screens.md).
- Settings have properties for sliders and toggles. See [Settings Screen](../layout/screens/settings-screen.md).

## How Selection Works

The mouse and the keyboard share one selection: moving the mouse over an item selects it. That is why there is no separate
look for hovering. The title menu starts without a selection, and every other menu with its first enabled item.

## Example: A Title Menu With Its Own Buttons

```properties
# config/menu/menus/main.menu
titleText=Echoes of Time
hintsText=
backgroundAsset=assets/backgrounds/title_screen.png

items=new_game,continue,extras,settings,quit

item.new_game.label=New Game
item.new_game.action=new_game
item.new_game.icon=assets/ui/icons/new.svg
item.new_game.bgAsset=assets/ui/menu/btn_primary.png
item.new_game.bgSelectedAsset=assets/ui/menu/btn_primary_sel.png

item.continue.label=Continue
item.continue.action=load_menu

item.extras.label=Extras
item.extras.action=open_menu:extras

item.settings.label=Settings
item.settings.action=settings_menu

item.quit.label=Quit
item.quit.action=quit
item.quit.style=danger
```

## Related Docs

- [Menu Profiles Overview](menu-profiles.md)
- [Menu Actions & Navigation](../layout/structure/menu-actions.md)
- [Menu Layouts](../layout/structure/menu-layouts.md)
- [Menu Styles](menu-styles.md)
- [Validation and Diagnostics](../layout/tooling/validation-diagnostics.md)
