package com.jvn.core.scene2d;

/**
 * A grid of tiles from a {@link SpriteSheet}. A cell holds the number of a tile, or -1 if it is empty. Column 0
 * of row 0 is at the position of the entity, and rows go down.
 *
 * <p>{@link #buildStaticColliders} makes the tiles solid in a physics world.
 */
public class TileMap2D extends Entity2D {

  /** Sprite sheet providing tile artwork. */
  private final SpriteSheet sheet;

  /** Number of tile columns in the grid. */
  private final int cols;

  /** Number of tile rows in the grid. */
  private final int rows;

  /** 2D array of tile indices. {@code -1} = empty cell. Indexed as {@code tiles[row][col]}. */
  private final int[][] tiles;

  /** Display width of each tile in logical pixels. */
  private final double tileW;

  /** Display height of each tile in logical pixels. */
  private final double tileH;

  /**
   * Creates a map without any tiles.
   *
   * @param sheet the tiles
   * @param cols number of columns, which must be at least 1
   * @param rows number of rows, which must be at least 1
   * @param drawTileW width of a tile in logical pixels
   * @param drawTileH height of a tile in logical pixels
   */
  public TileMap2D(SpriteSheet sheet, int cols, int rows, double drawTileW, double drawTileH) {
    this.sheet = sheet;
    this.cols = Math.max(1, cols);
    this.rows = Math.max(1, rows);
    this.tileW = drawTileW;
    this.tileH = drawTileH;
    this.tiles = new int[rows][cols];
    for (int y = 0; y < rows; y++) {
      for (int x = 0; x < cols; x++) tiles[y][x] = -1;
    }
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Tile access
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Set the tile index at the given grid position.
   * Out-of-bounds coordinates are silently ignored.
   *
   * @param x     column index
   * @param y     row index
   * @param index tile index in the sprite sheet (≥ 0), or -1 to clear
   */
  public void setTile(int x, int y, int index) {
    if (x < 0 || y < 0 || x >= cols || y >= rows) return;
    tiles[y][x] = index;
  }

  /**
   * Get the tile index at the given grid position.
   *
   * @param x column index
   * @param y row index
   * @return tile index, or {@code -1} if out of bounds or empty
   */
  public int getTile(int x, int y) {
    if (x < 0 || y < 0 || x >= cols || y >= rows) return -1;
    return tiles[y][x];
  }

  /** @return number of tile columns */
  public int getCols() { return cols; }

  /** @return number of tile rows */
  public int getRows() { return rows; }

  /** @return display width of each tile */
  public double getTileW() { return tileW; }

  /** @return display height of each tile */
  public double getTileH() { return tileH; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Rendering
  // ──────────────────────────────────────────────────────────────────────────

  /** Render all non-empty tiles in row-major order. */
  @Override
  public void render(Blitter2D b) {
    for (int y = 0; y < rows; y++) {
      for (int x = 0; x < cols; x++) {
        int idx = tiles[y][x];
        if (idx < 0) continue;
        double dx = x * tileW;
        double dy = y * tileH;
        b.push();
        b.translate(dx, dy);
        sheet.drawTile(b, idx, 0, 0, tileW, tileH);
        b.pop();
      }
    }
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Physics integration
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Adds a solid rectangle to a physics world for each cell that isn't empty. The position, rotation and scale
   * of this entity aren't taken into account, and later changes to the tiles don't change the rectangles.
   *
   * @param world the physics world; {@code null} does nothing
   */
  public void buildStaticColliders(com.jvn.core.physics.PhysicsWorld2D world) {
    if (world == null) return;
    for (int y = 0; y < rows; y++) {
      for (int x = 0; x < cols; x++) {
        if (tiles[y][x] >= 0) {
          world.addStaticRect(new com.jvn.core.math.Rect(x * tileW, y * tileH, tileW, tileH));
        }
      }
    }
  }
}
