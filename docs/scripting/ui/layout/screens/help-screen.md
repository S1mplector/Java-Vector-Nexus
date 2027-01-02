# Help Screen Configuration

A help page is an ordinary [menu](../../menus/menu-screens.md) whose items are headings and paragraphs instead of buttons.
The engine has a built-in one with the ID `help`. To change it, write `config/menu/menus/help.menu`; to open it, add an
item to another menu:

```properties
item.help.label=Help
item.help.action=open_menu:help
```

## Example Help Screen

```properties
titleText=Help
hintsText=Esc: Back
layout=submenu
defaultItemStyle=submenu
wrapSelection=true

items=controls_header,controls_body,save_header,save_body,tip,back

item.controls_header.label=Controls
item.controls_header.enabled=false
item.controls_header.renderAs=section
item.controls_header.fontWeight=BOLD
item.controls_header.fontSize=18

item.controls_body.label=Click or press Enter to advance dialogue. Ctrl or Cmd toggles skip, A toggles auto mode, and H hides the interface.
item.controls_body.enabled=false
item.controls_body.renderAs=body
item.controls_body.rowSpan=3
item.controls_body.fontSize=16

item.save_header.label=Saving and Loading
item.save_header.enabled=false
item.save_header.renderAs=section
item.save_header.fontWeight=BOLD
item.save_header.fontSize=18

item.save_body.label=F5 opens the save menu and F9 the load menu during the story. Both are also in the pause menu.
item.save_body.enabled=false
item.save_body.renderAs=body
item.save_body.rowSpan=3
item.save_body.fontSize=16

item.tip.label=Hold on to more than one save before an important choice.
item.tip.enabled=false
item.tip.renderAs=note
item.tip.rowSpan=2
item.tip.fontSize=16

item.back.label=Back
item.back.action=back
```

## Notes

- `renderAs` and the properties for paragraphs are described in
  [Static Text Blocks](../../menus/menu-screens.md#static-text-blocks).
- Text is cut off if it needs more height than `rowSpan` gives it. Check the page with the largest text size in the
  settings, which doesn't change the height of the rows.
- The page doesn't scroll. Divide a long one into several menus, or reduce `lineHeight` in the
  [layout](../structure/menu-layouts.md).
- Text has the style's `itemDisabledColor`. Give the page its own style if that is too faint to read comfortably.
- List only keys that your game really uses. Players can change key bindings.
