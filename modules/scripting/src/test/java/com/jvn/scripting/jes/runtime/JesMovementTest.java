package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.input.Input;
import com.jvn.core.scene2d.CharacterEntity2D;
import com.jvn.core.scene2d.SpriteSheet;
import com.jvn.core.scene2d.TileMap2D;
import com.jvn.scripting.jes.JesLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JesMovementTest {
  @ParameterizedTest
  @CsvSource({"80,16", "80,33", "200,16", "40,16"})
  void theHeroReachesItsConfiguredSpeed(double speed, long frameMs) throws Exception {
    JesScene2D scene = hero(speed);
    scene.getInput().keyDown("D");
    run(scene, 2000, frameMs);

    double before = scene.find("hero").getX();
    long moved = run(scene, 1000, frameMs);

    assertEquals(speed, (scene.find("hero").getX() - before) * 1000 / moved, speed * 0.02);
  }

  @Test
  void theHeroStopsWhenTheKeyIsReleasedAndTurnsWithoutSliding() throws Exception {
    JesScene2D scene = hero(80);
    scene.getInput().keyDown("D");
    run(scene, 1000, 16);

    scene.getInput().keyUp("D");
    scene.getInput().keyDown("S");
    run(scene, 1000, 16);
    double x = scene.find("hero").getX();
    run(scene, 500, 16);
    assertEquals(x, scene.find("hero").getX(), 0.5);

    scene.getInput().keyUp("S");
    run(scene, 1000, 16);
    double y = scene.find("hero").getY();
    run(scene, 500, 16);
    assertEquals(y, scene.find("hero").getY(), 0.5);
  }

  @Test
  void resetReturnsPhysicsBodiesToWhereTheyStarted() throws Exception {
    JesScene2D scene = JesLoader.load("""
        scene "Table" {
          entity "ball" { component PhysicsBody2D { shape: "circle" x: 30 y: 40 r: 5 vx: 100 } }
          entity "crate" { component PhysicsBody2D { shape: "box" x: 70 y: 80 w: 10 h: 10 } }
        }
        """);
    PhysicsBodyEntity2D ball = (PhysicsBodyEntity2D) scene.find("ball");
    PhysicsBodyEntity2D crate = (PhysicsBodyEntity2D) scene.find("crate");
    ball.getBody().setPosition(55, 66);
    crate.getBody().setPosition(5, 6);

    scene.invokeCall("resetBalls", java.util.Map.of());

    assertEquals(30, ball.getBody().getX());
    assertEquals(40, ball.getBody().getY());
    assertEquals(0, ball.getBody().getVx());
    assertEquals(70, crate.getBody().getX());
    assertEquals(80, crate.getBody().getY());
    // The body is drawn at its own position, so moving the entity too would draw it twice as far away.
    assertEquals(0, ball.getX());
    assertTrue(ball.isVisible());
  }

  @Test
  void slidingAlongAWallStillReachesTriggers() {
    JesScene2D scene = hero(80);
    scene.setGridSize(16, 16);
    TileMap2D wall = new TileMap2D(null, 20, 2, 16, 16);
    TileMap2D door = new TileMap2D(null, 20, 2, 16, 16);
    for (int x = 0; x < 20; x++) {
      for (int y = 0; y < 2; y++) {
        wall.setTile(x, y, y == 0 ? 1 : -1);
        door.setTile(x, y, x == 3 && y == 1 ? 1 : -1);
      }
    }
    scene.addCollisionTilemap(wall);
    scene.addTriggerLayer(door, "enterDoor", java.util.Map.of());
    java.util.List<Object> doors = new java.util.ArrayList<>();
    scene.registerCall("enterDoor", props -> doors.add(props.get("tileX")));
    scene.find("hero").setPosition(8, 20);
    scene.getInput().keyDown("D");
    scene.getInput().keyDown("W");

    run(scene, 3000, 16);

    assertTrue(scene.find("hero").getX() > 64);
    assertTrue(doors.contains(3.0));
    assertEquals("right", scene.getPlayerFacing());
  }

  private static JesScene2D hero(double speed) {
    JesScene2D scene = new JesScene2D();
    CharacterEntity2D hero = new CharacterEntity2D(new SpriteSheet("hero.png", 16, 16, 4), 16, 16);
    hero.setSpeed(speed);
    scene.add(hero);
    scene.registerEntity("hero", hero);
    scene.setPlayerName("hero");
    scene.setContinuousMovementEnabled(true);
    scene.setInput(new Input());
    return scene;
  }

  private static long run(JesScene2D scene, long durationMs, long frameMs) {
    long elapsed = 0;
    for (; elapsed < durationMs; elapsed += frameMs) scene.update(frameMs);
    return elapsed;
  }
}
