# UI By Example (A Complete Menu Profile)

Build the four files that define JVN's main menu: registry, screen, geometry, and presentation.

**Difficulty:** Intermediate
**Time:** 25 minutes
**Concepts:** menu registry, `.menu`, `.layout`, `.style`, discovery, separation of responsibilities

---

## Project Structure

```text
config/menu/
├── registry/menu.registry
├── menus/main.menu
├── layouts/default.layout
└── styles/default.style
```

### 1. Register the sources

```properties
# config/menu/registry/menu.registry
defaultMenu=main
menus=main
layouts=default
styles=default
```

The registry is optional in these standard directories. The game opens `main.menu` first. Keep `defaultMenu=main` so the first menu also gets the title presentation.

### 2. Define content and behavior

```properties
# config/menu/menus/main.menu
titleText=Signal at Platform Nine
subtitleText=A Java Vector Nexus story
hintsText=Arrows: Navigate    Enter: Select
layout=default
defaultItemStyle=default
wrapSelection=true

items=start,load,settings,extras,quit

item.start.label=Begin
item.start.action=run_script
item.start.target=scripts/story/prologue.vns

item.load.label=Continue
item.load.action=load_menu

item.settings.label=Settings
item.settings.action=settings_menu

item.extras.label=Extras
item.extras.action=open_menu
item.extras.target=extras

item.quit.label=Quit
item.quit.action=quit
```

`items=` controls order. Each ID is stable and may be referenced by styles, tooling, or custom runtime behavior.

### 3. Define geometry

```properties
# config/menu/layouts/default.layout
listYStart=0.38
lineHeight=62
listWidthFactor=0.36
listXCenter=0.78
textAlign=left
titleY=0.14
titleAlign=left
hintsAlign=left
hintsBottomMargin=34
```

### 4. Define presentation

```properties
# config/menu/styles/default.style
itemColor=#E2E8F0
itemSelectedColor=#FCD34D
itemDisabledColor=#64748B
itemSelectedPrefix=▶
itemFontFamily=SansSerif
itemFontSize=25

titleColor=#F8FAFC
titleFontFamily=SansSerif
titleFontSize=50
hintsColor=#94A3B8
hintsFontSize=15

backgroundColor=#020617
backgroundAsset=assets/ui/menu/title-background.png
```

---

## Resolution Flow

```text
menu.registry
  -> main.menu
       -> layout=default          -> default.layout
       -> defaultItemStyle=default -> default.style
       -> item actions            -> runtime navigation
```

Check file names on disk. A listed layout or style without a file can silently fall back to built-in values. A menu ID alone does not create a screen. See [missing files](../../scripting/ui/layout/structure/menu-registry.md#when-something-is-missing).

---

## Add the Referenced Screens

The example points to `extras`, plus built-in load and settings destinations. Create `extras.menu` in the next lesson. Until then the Extras action points to an unknown screen. If you keep a registry, update it too.

```properties
# revised menu.registry
defaultMenu=main
menus=main,load,save,settings,extras
layouts=default,submenu,slots
styles=default,submenu,slot
```

JVN also auto-discovers supported files, but explicit registry entries make project intent easier to validate and review.

---

## Key Takeaways

1. Keep the title screen in `main.menu`.
2. `.menu` owns content and actions.
3. `.layout` owns list and title geometry.
4. `.style` owns typography, colors, backgrounds, and skins.
5. Prefer reusable layout and style IDs over copying values into every screen.

---

## Next

Connect several screens in [Navigation, Scripts, and Custom Actions](06-navigation-and-actions.md).

[Back to UI By Example](../ui-by-example.md)
