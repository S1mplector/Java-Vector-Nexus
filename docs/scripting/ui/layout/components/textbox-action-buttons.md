# Textbox Action Buttons

Add clickable controls such as Auto, Skip, Log and Save to the dialogue textbox. The buttons are declared in
[`dialogue.layout`](dialogue-layout.md#file-location), next to the textbox they belong to.

```properties
textBoxButton.ids=auto,skip,log

textBoxButton.auto.label=AUTO
textBoxButton.auto.action=toggle_auto
textBoxButton.auto.x=0.78
textBoxButton.auto.y=0.03
textBoxButton.auto.width=0.06
textBoxButton.auto.height=0.14

textBoxButton.skip.label=SKIP
textBoxButton.skip.action=toggle_skip
textBoxButton.skip.x=0.85
textBoxButton.skip.y=0.03
textBoxButton.skip.width=0.06
textBoxButton.skip.height=0.14

textBoxButton.log.label=LOG
textBoxButton.log.action=toggle_history
textBoxButton.log.x=0.92
textBoxButton.log.y=0.03
textBoxButton.log.width=0.06
textBoxButton.log.height=0.14
```

The buttons appear only with the standard textbox, not in NVL or bubble mode, and only while a line of dialogue is
shown. They disappear together with the interface when the player hides it.

## Button Properties

Write each property as `textBoxButton.<id>.<property>`. There is no shorter prefix: `button.<id>.…` is reported as an
unknown key and ignored.

| Property | Default | Description |
|---|---|---|
| `label` | the ID | Text on the button. Drawn only if the button has no image. |
| `action` | `noop` | What a click does, see [Actions](#actions) |
| `target` | - | What the action applies to. Can also be written after a colon: `action=open_menu:extras` |
| `enabled` | `true` | `false` draws the button dimmed and ignores clicks |
| `space` | `textbox` | What the position refers to: `textbox`, or `viewport` (also `screen`, `global`) |
| `x`, `y` | `0` | Upper-left corner as a fraction (0–1) of that space |
| `width` | `0.12` | Width as a fraction (0.01–1) |
| `height` | `0.25` | Height as a fraction (0.01–1) |
| `asset` | - | Image of the button |
| `hoverAsset` | `asset` | Image while the mouse is over it |
| `disabledAsset` | `asset` | Image while `enabled=false` |
| `boundsPoints` | - | Outline that isn't a rectangle, see [Custom Shapes](#custom-shapes) |

`textBoxButton.ids` sets which buttons exist and the order in which they are drawn; later ones are on top. If you leave
it out, all buttons with properties are used, but their order isn't defined.

A button that would reach past the right or bottom edge of its space is made smaller, and the loader reports the new
size. Buttons are never smaller than 8 × 8 pixels.

## Actions

Case doesn't matter, and `-` or a space counts as `_`.

| Action | Aliases | Effect |
|---|---|---|
| `advance` | - | Shows the whole line or goes to the next one, like a click on the scene |
| `rollback` | `back` | Goes back one step in the story |
| `toggle_auto` | `auto` | Switches automatic advancing on or off |
| `toggle_skip` | `skip` | Switches skipping on or off |
| `toggle_history` | `history` | Opens the dialogue history |
| `toggle_ui` | `ui` | Hides the interface, including this button. The player shows it again with H. |
| `quick_save` | `save_quick` | Saves to the quick-save slot |
| `quick_load` | `load_quick` | Loads the quick save |
| `save_menu` | `open_save_menu`, `menu_save`, `save_slots`, `open_save_slots` | Opens the save menu |
| `load_menu` | `open_load_menu`, `menu_load`, `load_slots`, `open_load_slots` | Opens the load menu |
| `settings_menu` | `open_settings_menu`, `menu_settings` | Opens the settings, or the settings page named by `target` |
| `open_menu` | `menu_open` | Opens the menu named by `target`, which is required |
| `main_menu` | `open_main_menu`, `menu_main` | Opens the main menu |
| `quit` | `quit_game`, `close_game`, `exit` | Opens the menu that asks before quitting: `target`, or `confirm_exit` |
| `noop` | `none` | Nothing |

These names are not the same as the [menu actions](../structure/menu-actions.md): a textbox button has no `new_game` or
`run_script`, for example. An unknown action is reported when the layout is loaded, and clicking the button shows
"Unknown button action".

> [!NOTE]
> A menu opened with `open_menu` behaves like a submenu of the title screen, where `save_menu`, `history`, `toggle_skip`
> and `toggle_auto` do nothing. For an in-game page with a Save entry, open it with `settings_menu` and the page's ID as
> `target`.

## Examples

### Image Buttons

```properties
textBoxButton.ids=auto,save

textBoxButton.auto.action=toggle_auto
textBoxButton.auto.asset=assets/ui/btn_auto.png
textBoxButton.auto.hoverAsset=assets/ui/btn_auto_hover.png
textBoxButton.auto.x=0.84
textBoxButton.auto.y=0.04
textBoxButton.auto.width=0.05
textBoxButton.auto.height=0.16

textBoxButton.save.action=quick_save
textBoxButton.save.asset=assets/ui/btn_save.png
textBoxButton.save.hoverAsset=assets/ui/btn_save_hover.png
textBoxButton.save.x=0.90
textBoxButton.save.y=0.04
textBoxButton.save.width=0.05
textBoxButton.save.height=0.16
```

Images are stretched to the button's rectangle. If an image can't be loaded, the button is drawn with its label instead.

### A Row Below the Text

Full-width textboxes have room for a row along the bottom edge. Raise `dialogueTextBottomPadding` so that long lines
don't run into it.

```properties
dialogueTextBottomPadding=48

textBoxButton.ids=save,load,settings

textBoxButton.save.label=Save
textBoxButton.save.action=save_menu
textBoxButton.save.x=0.70
textBoxButton.save.y=0.82
textBoxButton.save.width=0.08
textBoxButton.save.height=0.14

textBoxButton.load.label=Load
textBoxButton.load.action=load_menu
textBoxButton.load.x=0.79
textBoxButton.load.y=0.82
textBoxButton.load.width=0.08
textBoxButton.load.height=0.14

textBoxButton.settings.label=Settings
textBoxButton.settings.action=settings_menu
textBoxButton.settings.x=0.88
textBoxButton.settings.y=0.82
textBoxButton.settings.width=0.10
textBoxButton.settings.height=0.14
```

### A Button in the Corner of the Screen

With `space=viewport`, the position and size are fractions of the whole screen:

```properties
textBoxButton.ids=menu
textBoxButton.menu.label=MENU
textBoxButton.menu.action=settings_menu
textBoxButton.menu.space=viewport
textBoxButton.menu.x=0.92
textBoxButton.menu.y=0.02
textBoxButton.menu.width=0.06
textBoxButton.menu.height=0.05
```

## Custom Shapes

`boundsPoints` gives a button an outline that isn't rectangular. It limits both what is drawn and where the button can be
clicked.

```properties
textBoxButton.auto.boundsPoints=0.1,0;0.9,0;1,0.5;0.9,1;0.1,1;0,0.5
```

Points are `x,y` pairs separated by semicolons, as fractions of the button's rectangle. At least three are needed.

## Hiding the Buttons in a Scene

A script can switch the buttons off and on again:

```vns
[set ui.textBoxButtons off]
[set ui.textBoxButtons on]
```

See [VNS Interop](../../../vns/integration/vns-interop.md) for the other variables that change the dialogue interface.

## Troubleshooting

| Problem | Cause |
|---|---|
| "Unknown button action: mode" | Older examples used `mode`/`auto` or `save`/`quick`. Write `toggle_auto`, `toggle_skip` or `quick_save`. |
| A button shows its ID | `label` is missing or empty, and the button has no image |
| Dialogue runs under the buttons | Increase `dialogueTextRightPadding` or `dialogueTextBottomPadding` |
| Accented or non-Latin labels look garbled | `dialogue.layout` is read as Latin-1. Write other characters as `\uXXXX`, such as `\u2026` for an ellipsis. |

## Related Docs

- [Dialogue Layout & Style](dialogue-layout.md)
- [Choice Buttons](choice-buttons.md)
- [Validation and Diagnostics](../tooling/validation-diagnostics.md)
- [VNS Settings & Modes](../../../vns/runtime/vns-settings-modes.md)
