# Menu Registry & File Discovery

How the engine finds your menus, layouts and styles, and what the optional `menu.registry` file is for.

Most projects don't need a registry: files in the [usual folders](#file-search-paths) are found by themselves. New
projects contain one as an overview:

```properties
# config/menu/registry/menu.registry
defaultMenu=main
menus=main,load,save,settings
layouts=default,slots
styles=default,slot
```

## The Registry File

The first of these files is used:

1. `config/menu/registry/menu.registry` (recommended)
2. `config/menu/menu.registry`
3. `config/menu/registry.properties`
4. `menu.registry`

| Key | Description |
|-----|-------------|
| `defaultMenu` (or `defaultScreen`) | ID of the menu that counts as the title menu. Leave it at `main`, see [Starting With Another Menu](#starting-with-another-menu). |
| `menus` | IDs of menus, separated by commas |
| `layouts` | IDs of layouts |
| `styles` | IDs of styles |

List an ID only if its file is outside the folders that are searched automatically, such as `gallery.menu` directly in
the project folder. Listing other IDs does no harm and can serve as an overview.

## What Gets Loaded

These three sources are combined:

1. **Built-in definitions**
   - Menus: `main`, `extras`, `credits`, `confirm_exit`, `load`, `save`, `settings`, `help`, `pause`, `history`
   - Layouts: `default`, `submenu`, `settings`, `slots`, `history`
   - Styles: `default`, `submenu`, `settings`, `slot`, `history`
2. **IDs in the registry**
3. **Files in the menu folders.** The file name without its extension is the ID: `config/menu/styles/neon.style` is the
   style `neon`.

Built-in definitions always exist, so a menu can't be removed by leaving it out of the registry. To get rid of the
built-in `extras`, for example, don't link to it. A file with the name of a built-in definition
[changes that definition](menu-inheritance.md#files-that-replace-a-built-in-menu).

## File Search Paths

For each ID, the first file found is used:

| Menu `xyz` | Layout `xyz` | Style `xyz` |
|---|---|---|
| `config/menu/menus/xyz.menu` | `config/menu/layouts/xyz.layout` | `config/menu/styles/xyz.style` |
| `config/menu/menus/xyz.properties` | `config/menu/layouts/xyz.properties` | `config/menu/styles/xyz.properties` |
| `config/menu/xyz.menu` | `config/menu/xyz.layout` | `config/menu/xyz.style` |
| `config/menu/xyz.properties` | | |
| `xyz.menu` | `xyz.layout` | `xyz.style` |

Use the first row. In particular, don't put `.properties` files directly into `config/menu/`: each one counts as a menu,
a layout and a style at the same time. Menu files are read as UTF-8.

## Adding a Menu

1. Create the file:

   ```properties
   # config/menu/menus/bonus.menu
   titleText=Bonus
   hintsText=Enter: Select    Esc: Back
   layout=submenu
   defaultItemStyle=submenu
   items=gallery,music,back

   item.gallery.label=Gallery
   item.gallery.action=gallery

   item.music.label=Music Room
   item.music.action=music_room

   item.back.label=Back
   item.back.action=back
   ```

2. Link to it from another menu. Include the new ID in that menu's `items`:

   ```properties
   # config/menu/menus/main.menu
   items=new_game,load,settings,bonus,quit
   item.bonus.label=Bonus
   item.bonus.action=open_menu:bonus
   ```

3. Run the project and open the menu.

## Starting With Another Menu

The game always starts with the menu `main`, whatever `defaultMenu` says. To show something else first, such as a title
card, put that into `main.menu` and move the actual menu to another ID:

```properties
# config/menu/menus/main.menu
titleText=My Game
hintsText=Press Enter
items=start

item.start.label=Start
item.start.action=open_menu:chapters
```

`defaultMenu` only says which menu is the title menu. That one starts without a selection, can't be closed with Esc, and
gets the title presentation from `menu.theme`. With a value other than `main`, the first menu would lose all of this.

## When Something Is Missing

| Situation | Result | Reported |
|----------|----------|---|
| No registry file | Built-in definitions and the files found are used | no |
| `defaultMenu` doesn't exist | `main` is used | yes |
| An ID in `menus` has no file | The menu doesn't exist | only if an item links to it |
| An ID in `layouts` or `styles` has no file | It has the values of the built-in `default` | no |
| A menu uses a layout or style that doesn't exist | `default` is used | yes |

Messages are logged when the menus are loaded, and the editor's project checks show them. See
[Validation and Diagnostics](../tooling/validation-diagnostics.md).

## Related Docs

- [Menu Profiles Overview](../../menus/menu-profiles.md)
- [Menu Screens](../../menus/menu-screens.md)
- [Menu Inheritance & Composition](menu-inheritance.md)
