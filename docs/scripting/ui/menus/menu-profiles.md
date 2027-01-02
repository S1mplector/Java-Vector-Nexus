# Menu Profiles

A menu profile is the set of text files that define a game's menus: title menu, pause, save, load, settings, and your own.
You need no Java code to change them, and every game starts with built-in versions of all of them.

## The Files

| To change | Edit | Reference |
|---|---|---|
| Title, items, and what they do | `config/menu/menus/<id>.menu` | [Menu Screens](menu-screens.md), [Menu Actions](../layout/structure/menu-actions.md) |
| Positions and spacing | `config/menu/layouts/<id>.layout` | [Menu Layouts](../layout/structure/menu-layouts.md) |
| Colors, fonts, images, background | `config/menu/styles/<id>.style` | [Menu Styles](menu-styles.md) |
| Title logo, music, sounds, look of menus over the story | `config/menu/theme/menu.theme` | [Title Screen & Menu Presentation](../../../project-setup/content/title-screen.md) |
| Which files are used (optional) | `config/menu/registry/menu.registry` | [Menu Registry](../layout/structure/menu-registry.md) |

These are separate systems with their own files:

| To change | Edit | Reference |
|---|---|---|
| Textbox, choices, NVL and bubbles | `config/ui/dialogue.layout` | [Dialogue Layout & Style](../layout/components/dialogue-layout.md) |
| A window during the story that shows variables | `config/screens/<id>.screen` | [Reactive Overlay Screens](reactive-screens.md) |
| The same with a free arrangement of parts | `config/facets/<id>.facet` | [JVN Facets](../facets.md) |

A menu names its layout and style, so several menus can share them:

```text
main.menu
  layout=default             -> layouts/default.layout
  defaultItemStyle=default   -> styles/default.style
  item.extras.action=open_menu:extras
                             -> menus/extras.menu
```

## Quick Start

Three small files change the title menu. Everything you don't write keeps its built-in value.

```properties
# config/menu/menus/main.menu
titleText=My Game
hintsText=Up/Down: Select    Enter: Confirm
items=new_game,load,settings,quit

item.new_game.label=New Game
item.new_game.action=new_game

item.load.label=Load Game
item.load.action=load_menu

item.settings.label=Settings
item.settings.action=settings_menu

item.quit.label=Quit
item.quit.action=quit
```

```properties
# config/menu/layouts/default.layout
listYStart=0.34
lineHeight=68
listWidthFactor=0.44
titleY=0.14
```

```properties
# config/menu/styles/default.style
itemColor=#DCE6F8
itemSelectedColor=#FFE8A3
itemDisabledColor=#7D8CA8
itemFontSize=28
titleColor=#F2F7FF
titleFontSize=56
backgroundAsset=assets/backgrounds/title.png
```

Run the project to see the result. The pause menu changes along with it, because it uses the same layout and style.

## File Format

- One `key=value` per line. If a key is repeated, the last one counts.
- Comments start with `#` and need a line of their own. After a value, they become part of it.
- Files are UTF-8, so labels can contain any language.
- Spaces around a value are removed. Write one that should stay as `\u00a0`.
- Paths use forward slashes and start at the project folder.
- Booleans are `true`/`false`, `yes`/`no`, `on`/`off` or `1`/`0`.

## Checking a Profile

Problems such as unknown keys, invalid numbers and links to missing menus are reported when the game loads the files, and
in the editor. See [Validation and Diagnostics](../layout/tooling/validation-diagnostics.md).

Java code can load a profile with its messages:

```java
MenuProfileLoader.LoadResult result = MenuProfileLoader.loadWithDiagnostics();
MenuProfile profile = result.profile();
List<String> messages = result.diagnostics();
```

## Where to Go Next

- [Complete Menu Tutorial](../layout/workflow/complete-menu-tutorial.md) builds a set of menus step by step.
- [Text-First Layout Workflow](../layout/workflow/text-first-layout-workflow.md) shows how to work in Layout Studio.
- [Menu Inheritance](../layout/structure/menu-inheritance.md) explains variants, and what a file takes over from the
  built-in menus.
- [Common Recipes](../layout/reference/common-recipes.md) has short solutions to copy.
