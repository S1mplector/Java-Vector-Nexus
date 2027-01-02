# Menu Layouts

A `.layout` file sets where a menu's title, items and hints are. Colors and fonts belong to
[menu styles](../../menus/menu-styles.md). A menu chooses its layout with `layout=<id>`.

```properties
# config/menu/layouts/sidebar.layout
titleX=0.18
titleY=0.10
listXCenter=0.18
listYStart=0.30
listWidthFactor=0.30
lineHeight=58
textAlign=left
hintsX=0.18
```

The ID is the file name without its extension. [Menu Registry](menu-registry.md#file-search-paths) lists the folders that
are searched.

## Properties

Vertical positions of 1 or less are fractions of the screen's height; larger values are pixels. Horizontal positions are
always fractions of its width.

| Property | Default | Range | Description |
|----------|---------|-------|-------------|
| `listYStart` | 0.38 | ≥ 0 | Position of the first item. Its button begins 70% of `lineHeight` above this point. |
| `lineHeight` | 62 | > 0 | Distance from one item to the next in pixels. The button itself is 92% as high. |
| `listWidthFactor` | 0.36 | 0.1–1 | Width of the items (fraction) |
| `listXCenter` | - | 0–1 | Horizontal center of the items. Without it, `textAlign` also decides where the list is. |
| `textAlign` | `center` | `left`, `center`, `right` | Alignment of the labels within the items. Without `listXCenter`, `left` and `right` put the list at that edge of the screen. |
| `maxVisibleItems` | - | > 0 | Saves on a page of the load menu, or lines on a page of the history. Other menus ignore it. |
| `titleY` | 0.16 | ≥ 0 | Baseline of the title |
| `titleX` | - | 0–1 | Horizontal center of the title. Overrides `titleAlign`. |
| `titleAlign` | `center` | `left`, `center`, `right` | Alignment of the title on the screen |
| `subtitleGap` | 12 | ≥ 0 | Extra distance between title and subtitle in pixels |
| `hintsBottomMargin` | 32 | ≥ 0 | Distance from the bottom edge to the hints' baseline in pixels |
| `hintsX` | - | 0–1 | Horizontal center of the hints. Overrides `hintsAlign`. |
| `hintsAlign` | `center` | `left`, `center`, `right` | Alignment of the hints on the screen |

`listWidth` is an old name of `listWidthFactor` and still works, with a warning.

Invalid values are reported and replaced with those of the parent layout. A `listWidthFactor` out of range is limited
instead.

> [!NOTE]
> Menus don't scroll. If a menu has more items than fit, the last ones are below the edge of the screen. Use a smaller
> `lineHeight`, or divide the menu into several.

An item with its own [bounds](../../menus/menu-screens.md#item-bounds) ignores the list position, but still takes up its
row, so the items after it stay where they are.

## Built-in Layouts

| Layout | `listYStart` | `lineHeight` | `listWidthFactor` | `textAlign` | `hintsBottomMargin` | `titleY` | Other |
|---|---|---|---|---|---|---|---|
| `default` | 0.38 | 62 | 0.36 | `center` | 32 | 0.16 | |
| `submenu` | 0.26 | 56 | 0.52 | `left` | 28 | 0.13 | |
| `settings` | 0.24 | 56 | 0.6 | `left` | 22 | 0.12 | `listXCenter=0.5`, `titleX=0.5` |
| `slots` | 0.22 | 68 | 0.54 | `left` | 28 | 0.12 | |
| `history` | 0.16 | 34 | 0.88 | `left` | 18 | 0.1 | `listXCenter=0.5`, `titleX=0.5` |

Title and hints are centered in all of them. A file with one of these names changes only the values it contains.

## Inheritance

`extends` takes the values of another layout as the starting point:

```properties
# config/menu/layouts/compact.layout
extends=default
lineHeight=36
```

Without `extends`, a new layout starts with the values of the built-in `default` in the table above, even if your project
has its own `default.layout`. See [Menu Inheritance](menu-inheritance.md).

## Examples

### Column Beside Artwork

```properties
# config/menu/layouts/right_column.layout
listXCenter=0.78
listYStart=0.40
listWidthFactor=0.32
lineHeight=52
textAlign=left
titleX=0.78
hintsX=0.78
```

### Tall Rows for Save Slots

```properties
# config/menu/layouts/slots.layout
listYStart=0.24
lineHeight=110
listWidthFactor=0.8
maxVisibleItems=5
```

The load menu then shows five saves per page, and Left and Right change the page. See
[Save & Load Screens](../screens/save-load-screens.md).

## Related Docs

- [Menu Profiles Overview](../../menus/menu-profiles.md)
- [Menu Screens](../../menus/menu-screens.md)
- [Menu Styles](../../menus/menu-styles.md)
- [Validation and Diagnostics](../tooling/validation-diagnostics.md)
