package com.jvn.scripting.jes.runtime;

import com.jvn.core.scene2d.TileMap2D;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JesPathfindingTest {
  private static final int SIZE = 100;
  /** The limit used by chasing enemies. */
  private static final int AI_LIMIT = 512;

  @Test
  void findsTheWayAroundAWallWithinTheEnemyLimit() {
    TileMap2D map = emptyMap(SIZE);
    for (int y = 40; y <= 60; y++) map.setTile(45, y, 1);

    List<int[]> path = find(map, 40, 50, 55, 50, AI_LIMIT);

    // 15 tiles across, plus 11 up and 11 back. The start and goal are left out.
    assertEquals(36, path.size());
    assertValid(map, path, 40, 50, 55, 50);
  }

  @Test
  void findsShortestRoutesOnRandomMaps() {
    Random random = new Random(42);
    int found = 0;
    for (int round = 0; round < 300; round++) {
      TileMap2D map = emptyMap(20);
      for (int i = 0; i < 120; i++) map.setTile(random.nextInt(20), random.nextInt(20), 1);
      map.setTile(0, 0, -1);
      map.setTile(19, 19, -1);

      int steps = shortestSteps(map, 20);
      List<int[]> path = find(map, 0, 0, 19, 19, 400);

      if (steps < 0) {
        assertTrue(path.isEmpty());
      } else {
        found++;
        assertEquals(steps - 1, path.size());
        assertValid(map, path, 0, 0, 19, 19);
      }
    }
    assertTrue(found > 20 && found < 300, "The maps should include open and closed ones: " + found);
  }

  @Test
  void stopsAtTheLimit() {
    TileMap2D map = emptyMap(SIZE);
    assertTrue(find(map, 0, 0, 50, 0, 10).isEmpty());
    assertFalse(find(map, 0, 0, 5, 0, 10).isEmpty());
  }

  private static TileMap2D emptyMap(int size) {
    return new TileMap2D(null, size, size, 16, 16);
  }

  private static List<int[]> find(TileMap2D map, int sx, int sy, int gx, int gy, int limit) {
    JesScene2D scene = new JesScene2D();
    scene.setGridSize(16, 16);
    scene.addCollisionTilemap(map);
    return scene.findPathTiles(sx * 16 + 8, sy * 16 + 8, gx * 16 + 8, gy * 16 + 8, limit);
  }

  private static void assertValid(TileMap2D map, List<int[]> path, int sx, int sy, int gx, int gy) {
    int x = sx;
    int y = sy;
    for (int[] tile : path) {
      assertTrue(map.getTile(tile[0], tile[1]) < 0, "The route goes through a wall");
      assertEquals(1, Math.abs(tile[0] - x) + Math.abs(tile[1] - y), "The route skips a tile");
      x = tile[0];
      y = tile[1];
    }
    assertEquals(1, Math.abs(gx - x) + Math.abs(gy - y), "The route stops before the goal");
  }

  /** Counts the steps from corner to corner with a plain search, or returns -1 if there is no route. */
  private static int shortestSteps(TileMap2D map, int size) {
    int[][] steps = new int[size][size];
    ArrayDeque<int[]> queue = new ArrayDeque<>();
    queue.add(new int[] {0, 0});
    steps[0][0] = 1;
    while (!queue.isEmpty()) {
      int[] tile = queue.remove();
      for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
        int x = tile[0] + d[0];
        int y = tile[1] + d[1];
        if (x < 0 || y < 0 || x >= size || y >= size || steps[x][y] != 0 || map.getTile(x, y) >= 0) continue;
        steps[x][y] = steps[tile[0]][tile[1]] + 1;
        queue.add(new int[] {x, y});
      }
    }
    return steps[size - 1][size - 1] - 1;
  }
}
