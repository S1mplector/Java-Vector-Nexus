package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.scripting.jes.JesLoader;
import org.junit.jupiter.api.Test;

class JesGuardAiTest {
  private static JesScene2D scene(double archerX, double heroX) throws Exception {
    JesScene2D scene = JesLoader.load("""
        scene "Guard" {
          entity "hero" {
            component Panel2D { x: 0 y: 0 w: 10 h: 10 }
            component Stats { hp: 100 maxHp: 100 }
          }
          entity "archer" {
            component Panel2D { x: 0 y: 0 w: 10 h: 10 }
            component Ai2D { type: "guard" target: "hero" attackRange: 200 attackAmount: 5 guardRadius: 100 }
          }
        }
        """);
    scene.find("archer").setPosition(archerX, 0);
    scene.find("hero").setPosition(heroX, 0);
    scene.update(16);
    return scene;
  }

  @Test
  void guardWalkingBackDoesNotHurtATargetOutOfReach() throws Exception {
    JesScene2D scene = scene(150, 550);

    assertEquals(100, scene.getStats("hero").getHp(), 1e-9);
    Entity2D archer = scene.find("archer");
    assertTrue(archer.getX() < 150, "the guard should walk back");
  }

  @Test
  void guardAttacksATargetInReach() throws Exception {
    assertEquals(95, scene(0, 150).getStats("hero").getHp(), 1e-9);
  }
}
