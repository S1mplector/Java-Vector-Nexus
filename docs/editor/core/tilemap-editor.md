# Tilemap Editor

Visual tile-painting tool for editing JES tilemap layers. Lets you select maps and layers from a parsed `.jes` scene file, paint tiles on a grid canvas, and pick tiles from a tileset palette.

Source: `modules/editor/src/main/java/com/jvn/editor/ui/TilemapEditorView.java`

> [!NOTE]
> The current editor has no command that opens this view. The class remains in the source, and this page describes
> how it behaves when code embeds it. To change a map, edit the CSV file of its layer.

---

## Overview

The view reads the first scene of a `.jes` file, lists its maps and layers, and shows the chosen layer as a grid that you can paint on.

---

## UI Layout

### Toolbar

| Control | Description |
|---------|-------------|
| **Map selector** | ComboBox listing all `map` declarations in the scene |
| **Layer selector** | ComboBox listing the layers of the selected map that have a `data` file |
| **Tile index spinner** | Numeric spinner to select the active tile index for painting |
| **Grid-** / **Grid+**, **Tileset-** / **Tileset+** | Change the size of the grid and of the palette |
| **Reload** | Reads the scene and its layers again, and drops painting that was not saved |
| **Save Layer** | Writes the tiles to the layer's CSV file |
| **Status label** | Shows whether the layer was loaded or created, and whether it is saved |

### Main Canvas

- Displays the active tile layer as a colored grid
- **Left-click** to paint the selected tile index at the cursor position
- **Right-click** to erase the tile
- Grid lines separate each cell
- Tiles that are not empty are filled with a computed color based on tile index
- Cell size defaults to 24px, scaled by `gridScale`

### Tileset Palette

- Renders the tileset image associated with the current map's `tileset` declaration
- Displays a grid overlay dividing the tileset into individual tiles
- **Click** a tile in the palette to select it as the active painting index
- Selected tile is highlighted with a colored border
- Scale defaults to 2× for visibility

---

## Workflow

1. Open a `.jes` file containing map declarations
2. Select a map from the **Map** dropdown
3. Select a layer from the **Layer** dropdown
4. Click tiles in the **tileset palette** to choose a tile
5. **Left-click** on the grid canvas to paint
6. **Right-click** to erase
7. Click **Save Layer** to write the layer to its CSV file

Painting that was not saved is kept while you look at other layers, maps and scenes, until the editor closes. Save each layer that you painted.

---

## Data Model

The editor reads these JES AST nodes:

| AST Node | Purpose |
|----------|---------|
| `MapDecl` | Map declaration with its `width` and `height` in tiles |
| `MapLayerDecl` | Layer within a map — `data` names the CSV file with its tiles |
| `TilesetDecl` | Tileset reference — image path, tile width/height, columns |

Tiles are kept in an `int[][]` array (`tiles[row][col]`), where `-1` is an empty cell and `0` is the first tile of the tileset. The grid has at least the size of the map, and more if the CSV file is larger.

---

## Save Format

Each layer is a CSV file with one line per row. Empty tiles are left blank, so `7,,` is a row of three tiles of which only the first is filled. The `.jes` file is not changed.

---

## Related Docs

- [Tilemaps & Maps](../../scripting/jes/systems/jes-tilemaps.md) — tileset format, tile layers, collision layers, trigger layers
- [JES Scenes & Entities](../../scripting/jes/scene/jes-scenes-entities.md) — scene structure and map declarations
- [Editor Guide](editor.md) — editing modes overview
