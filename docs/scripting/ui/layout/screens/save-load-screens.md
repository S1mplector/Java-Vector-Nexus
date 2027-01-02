# Save & Load Screen Configuration

The save and load menus list the player's saves. You decide how a row looks; the engine fills in the saves.

```properties
# config/menu/menus/save.menu
titleText=Save Game
hintsText=Enter: Save    Del: Delete    R: Rename    Esc: Back
layout=slots
defaultItemStyle=slot

items=new_slot,save_slot
item.new_slot.label=New Save
item.new_slot.action=save_menu
item.save_slot.action=save_menu
```

```properties
# config/menu/menus/load.menu
titleText=Load Game
hintsText=Enter: Load    Del: Delete    R: Rename    Esc: Back
layout=slots
defaultItemStyle=slot

items=save_slot
item.save_slot.action=load_menu
```

Without these files, built-in versions are used.

## How Rows Are Made

| Item ID | Describes |
|---|---|
| `save_slot` (or `slot`, `entry`) | Every existing save |
| `new_slot` (or `new_save`, `new`) | The first row of the save menu, which makes a new save |

- Saves are listed newest first. The row shows the name of the save; a `label` for `save_slot` has no effect.
- Other items, such as a Back button, aren't shown in these menus. Players go back with Esc.
- The two menus are opened with the actions `save_menu` and `load_menu`. One menu for both isn't possible.

> [!IMPORTANT]
> Keep `action=save_menu` in the save menu and `action=load_menu` in the load menu. With `noop`, picking a save does
> nothing.

In the save menu, Enter on an existing save replaces it without asking, and the menu closes after saving.

## Pictures

There are two ways to show the picture of a save, and by default both are on.

### In the Row

| Property | Default | Description |
|----------|------|-------------|
| `slotPreviewEnabled` | `true` for the IDs above | Whether the row shows a picture |
| `slotPreviewX`, `slotPreviewY` | right end of the row | Position within the row |
| `slotPreviewWidth`, `slotPreviewHeight` | fits the row | Size |
| `slotPreviewFit` | `cover` | `cover` fills the area and cuts off what is too much; `contain` shows the whole picture |
| `slotPreviewPlaceholderAsset` | - | Image for a save without a picture |
| `slotPreviewFallbackText` | "No preview" | Text if there is no such image either |
| `slotPreviewFrameAsset` | - | Image on top of the picture, such as a frame |

Positions and sizes are fractions of the row up to 1, and pixels above. Set all four or none. The picture is kept within
the row, so give the layout a large enough `lineHeight`.

```properties
item.save_slot.slotPreviewX=0.02
item.save_slot.slotPreviewY=0.08
item.save_slot.slotPreviewWidth=0.22
item.save_slot.slotPreviewHeight=0.84
item.save_slot.slotPreviewFrameAsset=assets/ui/slot_frame.png
```

The label doesn't make room for a picture on the left. Move it with `textX`, for example `item.save_slot.textX=0.27`.

The row for a new save shows the current background. Switch it off with `item.new_slot.slotPreviewEnabled=false`.

### Beside the List

A larger picture of the selected save, with its date, takes up the right 40% of the screen. The list then has only the left
60%, which also applies to positions in the layout. To use the whole width:

```properties
item.save_slot.showSidePreview=false
item.new_slot.showSidePreview=false
```

It is also off if a row has its own [bounds](../../menus/menu-screens.md#item-bounds).

## Pages in the Load Menu

Set `maxVisibleItems` in the layout to divide the saves into pages. Left and Right change the page.

```properties
# config/menu/layouts/load_pages.layout
extends=slots
lineHeight=96
maxVisibleItems=5
```

Without it, all saves are in one list, and those that don't fit are below the edge of the screen. The save menu always
shows one list.

| Property of `save_slot` | Description |
|---|---|
| `visibleSlotCount` | Shows empty rows, so that a page always has this many |
| `fillVisibleSlots` | `false` shows no empty rows in spite of `visibleSlotCount` |
| `emptySlotCount` | Empty rows while there are no saves |

Empty rows have the disabled look, including `bgDisabledAsset`.

### Page and Favorite Controls

The load menu also has controls for the mouse: arrows and a track for the pages, a star on each row to mark favorites, and
a button that shows only favorites. They are drawn with these images, which your project has to provide:

| Control | Images in `assets/ui/load/controls/` | Properties for other images |
|---|---|---|
| Previous page | `page_turn_left_active.png`, `page_turn_left_inactive.png` | `cycleLeftActiveAsset`, `cycleLeftInactiveAsset` |
| Next page | `page_turn_right_active.png`, `page_turn_right_inactive.png` | `cycleRightActiveAsset`, `cycleRightInactiveAsset` |
| Page track | `page_track.png`, `page_selector.png` | `pageTrackAsset`, `pageSelectorAsset` |
| Only favorites | `favorites_button_active.png`, `favorites_button_inactive.png` | `favoritesButtonActiveAsset`, `favoritesButtonInactiveAsset` |
| Star on a row | `slot_favorite_icon.png` | `slotFavoriteAsset` |

Move them with `cycleLeftX`, `cycleLeftY`, `cycleLeftWidth` and `cycleLeftHeight`, and likewise with `cycleRight…`,
`pageTrack…`, `favoritesButton…` and `slotFavorite…`. Stars are placed within the row and the others on the screen.
`pageSelectorWidth` and `pageSelectorHeight` are relative to the track.

> [!WARNING]
> Controls without an image are invisible but still react to clicks. If you don't use them, switch them off with
> `item.save_slot.controlsVisible=false`.

## Cards in a Grid

To arrange saves freely, describe each place on a page as an item of its own. Use IDs other than `save_slot`, `slot` and
`entry`; the items are then repeated on every page.

```properties
# config/menu/menus/load.menu
titleText=Load Game
layout=load_cards
defaultItemStyle=slot
items=card_1,card_2

item.card_1.boundsX=0.08
item.card_1.boundsY=0.25
item.card_1.boundsWidth=0.40
item.card_1.boundsHeight=0.45
item.card_1.slotPreviewEnabled=true
item.card_1.slotPreviewX=0.03
item.card_1.slotPreviewY=0.05
item.card_1.slotPreviewWidth=0.94
item.card_1.slotPreviewHeight=0.75
item.card_1.textBaselineY=0.93
item.card_1.controlsVisible=false

item.card_2.boundsX=0.52
item.card_2.boundsY=0.25
item.card_2.boundsWidth=0.40
item.card_2.boundsHeight=0.45
item.card_2.slotPreviewEnabled=true
item.card_2.slotPreviewX=0.03
item.card_2.slotPreviewY=0.05
item.card_2.slotPreviewWidth=0.94
item.card_2.slotPreviewHeight=0.75
item.card_2.textBaselineY=0.93
item.card_2.controlsVisible=false
```

```properties
# config/menu/layouts/load_cards.layout
extends=slots
maxVisibleItems=2
```

`maxVisibleItems` must be the number of cards. This works only in the load menu.

## Testing

- with no saves, one save, and more than one page
- a save with a long name
- saving, replacing, renaming and deleting, and returning from both menus to the story

## Related Docs

- [Menu Screens](../../menus/menu-screens.md)
- [Menu Layouts](../structure/menu-layouts.md)
- [Menu Styles](../../menus/menu-styles.md)
- [VNS Save System](../../../vns/runtime/vns-save-system.md)
