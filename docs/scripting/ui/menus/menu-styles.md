# Menu Styles

A `.style` file sets the colors, fonts, images and background of a menu. Positions belong to
[menu layouts](../layout/structure/menu-layouts.md).

```properties
# config/menu/styles/default.style
itemColor=#DCE6F8
itemSelectedColor=#FFE8A3
itemFontFamily=assets/fonts/Lora-Regular.ttf
itemFontSize=28
titleColor=#F2F7FF
titleFontSize=56
backgroundAsset=assets/backgrounds/title.png
```

A menu uses the style named by `defaultItemStyle` for its title, hints, background and items. A single item can have
another one:

```properties
# In the .menu file
item.quit.style=danger
```

The ID is the file name without its extension. [Menu Registry](../layout/structure/menu-registry.md#file-search-paths)
lists the folders that are searched.

> [!IMPORTANT]
> Menu colors are `#RRGGBB`, `#AARRGGBB`, `rgb(r,g,b)` or `rgba(r,g,b,a)`. In eight digits, the **opacity comes first**,
> unlike in `dialogue.layout`: half-transparent black is `#80000000`. The short form `#RGB` and color names such as
> `white` aren't accepted.

## Items

| Property | Built-in `default` | Description |
|----------|---|-------------|
| `itemColor` | `#C8D6EC` | Text color |
| `itemSelectedColor` | `#FFDFA0` | Text color of the selected item |
| `itemDisabledColor` | `#5C6B84` | Text color of items that can't be selected, including headings and text |
| `itemHoverColor` | `#E4EEFF` | Accepted, but currently has no effect, because an item under the mouse is selected |
| `itemFontFamily` | `SansSerif` | Name of an installed font, or path of a font file |
| `itemFontWeight` | `SEMI_BOLD` | `THIN`, `EXTRA_LIGHT`, `LIGHT`, `NORMAL`, `MEDIUM`, `SEMI_BOLD`, `BOLD`, `EXTRA_BOLD` or `BLACK` |
| `itemFontSize` | 26 | Font size. The player's text size setting scales it. |
| `itemOpacity` | 1 | Opacity of the text (0–1) |
| `itemShadowColor` | invisible | Color of the text's shadow |
| `itemShadowOffsetX`, `itemShadowOffsetY` | 1.5 | Distance of the shadow in pixels |

### Item Prefixes

A prefix is text in front of a label, such as an arrow at the selected item.

| Property | Built-in `default` | For |
|----------|---|-------------|
| `itemPrefix` | none | Normal items |
| `itemSelectedPrefix` | `▸` | The selected item |
| `itemDisabledPrefix` | `itemPrefix` | Items that can't be selected |

Spaces at the start and end are removed. Write a space that should stay as `\u00a0`:

```properties
itemSelectedPrefix=▸\u00a0
```

An empty value doesn't remove a prefix. The engine then uses that of the main menu or `>`. To show none, for example
because your images already mark the selected item, use a space:

```properties
itemSelectedPrefix=\u00a0
```

## Button Images

| Property | Description |
|----------|-------------|
| `buttonAsset` | Image behind an item, stretched to its size |
| `buttonSelectedAsset` | Image behind the selected item |
| `buttonHoverAsset` | Used for the selected item if there is no `buttonSelectedAsset` |
| `buttonDisabledAsset` | Image behind items that can't be selected; `buttonAsset` if it is missing |
| `buttonTextPaddingX` | Distance between the label and the side of the button in pixels (built-in: 24) |
| `buttonTextPaddingY` | Moves the label down in pixels, or up if negative (built-in: 2) |

Without an image, the engine draws a rounded box. Single items can have their own images, see
[Menu Screens](menu-screens.md#item-images).

## Title and Hints

| Property | Built-in `default` | Description |
|----------|---|-------------|
| `titleColor` | `#EEF4FF` | Color of the title |
| `titleFontFamily` | `SansSerif` | Font of the title and subtitle |
| `titleFontWeight` | `BOLD` | Font weight |
| `titleFontSize` | 48 | Font size |
| `titleShadowColor` | invisible | Color of the title's shadow, which is 2 pixels away |
| `hintsColor` | `#8898B8` | Color of the hints and the subtitle |
| `hintsFontFamily` | `SansSerif` | Font of the hints |
| `hintsFontWeight` | `NORMAL` | Font weight |
| `hintsFontSize` | 15 | Font size |

The size of the subtitle follows from the other two.

## Background

| Property | Built-in `default` | Description |
|----------|---|-------------|
| `backgroundAsset` | - | Image, stretched to the screen |
| `backgroundColor` | `#060D1A` | Color if there is no image |
| `backgroundOpacity` | 1 | Opacity of the image or color (0–1) |

The first of these that exists is used:

1. `backgroundAsset` of the menu, over the style's `backgroundColor`
2. `backgroundAsset` of the style
3. `backgroundColor` of the style, which always has a value

Set the title picture in the style or the menu. `backgroundImage` in
[`menu.theme`](../../../project-setup/content/title-screen.md) shows in the title menu only together with a
`backgroundImageOpacity` below 1 or a `backgroundBlurRadius`.

Two cases are different:

- **The styles `submenu`, `slot` and `settings`** look like frosted glass. Their `backgroundAsset` is blurred and tinted.
  Without one, the background of `menu.theme` takes its place, and `backgroundColor` is ignored. For a plain background,
  use a style with another ID, for example one that contains `extends=submenu`.
- **Menus over a running story**, such as pause and history, show the story behind them. Style `menu.theme` with the
  `gameplay…` keys instead.

## Built-in Styles

| Style | Used by | Item font | Title size |
|---|---|---|---|
| `default` | `main`, `pause` | 26, `SEMI_BOLD` | 48 |
| `submenu` | `extras`, `credits`, `confirm_exit`, `help` | 22, `NORMAL` | 36 |
| `slot` | `save`, `load` | 20, `SEMI_BOLD` | 36 |
| `settings` | `settings` | 20, `SEMI_BOLD` | 40 |
| `history` | `history` | 18, `NORMAL` | 34 |

A file with one of these names changes only the values it contains. A new style starts with the values of the built-in
`default`, unless it uses `extends`.

## Inheritance

```properties
# config/menu/styles/neon_soft.style
extends=neon
itemSelectedColor=#8CFF66
```

See [Menu Inheritance](../layout/structure/menu-inheritance.md).

## Complete Example

```properties
# config/menu/styles/neon.style

itemColor=#00CCFF
itemSelectedColor=#FF00FF
itemDisabledColor=#336666
itemSelectedPrefix=»\u00a0
itemFontFamily=Courier New
itemFontWeight=BOLD
itemFontSize=20
itemShadowColor=#44FF00FF
itemShadowOffsetX=0
itemShadowOffsetY=2

titleColor=#00FFCC
titleFontFamily=Courier New
titleFontSize=42
titleShadowColor=#4400FFCC

hintsColor=#339999
hintsFontFamily=Courier New
hintsFontSize=13

backgroundColor=#000000
```

## Related Docs

- [Menu Profiles Overview](menu-profiles.md)
- [Menu Screens](menu-screens.md)
- [Colors and Theming](../layout/styling/colors-theming.md)
- [Fonts and Typography](../layout/styling/fonts-typography.md)
- [Assets and Backgrounds](../layout/styling/assets-backgrounds.md)
