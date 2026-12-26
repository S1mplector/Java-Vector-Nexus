package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene2d.SpriteSheet;
import com.jvn.core.scene2d.TileMap2D;
import com.jvn.scripting.jes.JesLoader;
import org.junit.jupiter.api.Test;

class JesFleeAiTest {
  private static JesScene2D scene(double heroX, double heroY) throws Exception {
    JesScene2D scene = JesLoader.load("""
        scene "Flee" {
          entity "hero" { component Panel2D { x: 0 y: 0 w: 10 h: 10 } }
          entity "rabbit" {
            component Panel2D { x: 0 y: 0 w: 10 h: 10 }
            component Ai2D { type: "flee" target: "hero" attackRange: 1 fleeDistance: 100 moveSpeed: 50 }
          }
        }
        """);
    scene.setGridSize(10, 10);
    // Ten by ten free tiles; everything outside the map is blocked.
    scene.addCollisionTilemap(new TileMap2D(new SpriteSheet("tiles.png", 10, 10, 1), 10, 10, 10, 10));
    scene.find("hero").setPosition(heroX, heroY);
    scene.find("rabbit").setPosition(95, 50);
    return scene;
  }

  @Test
  void anAnimalWithItsBackToAWallDoesNotRunTowardsWhatItFleesFrom() throws Exception {
    JesScene2D scene = scene(35, 50);

    for (int i = 0; i < 60; i++) scene.update(16);

    assertTrue(scene.find("rabbit").getX() >= 95, "x was " + scene.find("rabbit").getX());
    assertEquals(50, scene.find("rabbit").getY(), 1e-9);
  }

  @Test
  void anAnimalSlidesAlongTheWallToGetAway() throws Exception {
    JesScene2D scene = scene(65, 20);

    for (int i = 0; i < 60; i++) scene.update(16);

    assertTrue(scene.find("rabbit").getY() > 60, "y was " + scene.find("rabbit").getY());
    assertTrue(scene.find("rabbit").getX() >= 95, "x was " + scene.find("rabbit").getX());
  }
}
