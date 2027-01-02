# Menu Button Layouts

> [!WARNING]
> The game doesn't read button layout files. The engine has a Java parser for this format, but neither the menus nor the
> editor use it, so a `.buttonlayout` or `config/menu/buttons/*.properties` file has no effect.

## Placing Buttons Yourself

To give menu buttons exact positions and their own images, set the bounds of the items in the
[`.menu` file](../../menus/menu-screens.md#item-bounds):

```properties
# config/menu/menus/main.menu
items=new_game,load,quit

item.new_game.label=New Game
item.new_game.action=new_game
item.new_game.boundsX=0.30
item.new_game.boundsY=0.35
item.new_game.boundsWidth=0.40
item.new_game.boundsHeight=0.10
item.new_game.bgAsset=assets/ui/title/btn_new.png
item.new_game.bgSelectedAsset=assets/ui/title/btn_new_hover.png

item.load.label=Continue
item.load.action=load_menu
item.load.boundsX=0.32
item.load.boundsY=0.48
item.load.boundsWidth=0.36
item.load.boundsHeight=0.07

item.quit.label=Quit
item.quit.action=quit
item.quit.boundsX=0.38
item.quit.boundsY=0.58
item.quit.boundsWidth=0.24
item.quit.boundsHeight=0.07
```

If you have a button layout file, its keys correspond to these:

| Button layout | `.menu` file |
|---|---|
| `menuId` | The file name of the menu |
| `button.ids` | `items` |
| `button.<id>.label` | `item.<id>.label` |
| `button.<id>.boundsX`, `boundsY` | `item.<id>.boundsX`, `boundsY` |
| `button.<id>.boundsW`, `boundsH` | `item.<id>.boundsWidth`, `boundsHeight` |
| `button.<id>.asset` | `item.<id>.bgAsset` |
| `button.<id>.hoverAsset` | `item.<id>.bgSelectedAsset` |
| `button.<id>.disabledAsset` | `item.<id>.bgDisabledAsset` |
| `resolution`, `menuType`, `button.<id>.tag` | - |

## For Java Code

A game with its own Java code can use the parser for its own purposes. `MenuButtonLayoutLoader` in
`com.jvn.core.menu.config` reads the format:

```java
MenuButtonLayoutLoader.ParseResult result = MenuButtonLayoutLoader.parseWithDiagnostics(props);
MenuButtonLayoutSpec spec = result.spec();
List<String> issues = result.diagnostics();
```

```properties
menuId=main
resolution=1920x1080
button.ids=new_game

button.new_game.label=New Game
button.new_game.tag=primary
button.new_game.boundsX=0.25
button.new_game.boundsY=0.30
button.new_game.boundsW=0.50
button.new_game.boundsH=0.08
button.new_game.asset=assets/ui/btn_main.png
```

- Bounds of 1 or less are meant as fractions of the viewport and larger ones as pixels. All four must be set; otherwise
  they are dropped with a message.
- Without `button.ids`, the IDs are taken from the keys, in no particular order.
- Unknown keys are kept as extras, both for the file and for each button.
- `serialize` and `toProperties` write a layout back.

## Related Docs

- [Menu Screens](../../menus/menu-screens.md)
- [Menu Layouts](menu-layouts.md)
- [Assets and Backgrounds](../styling/assets-backgrounds.md)
