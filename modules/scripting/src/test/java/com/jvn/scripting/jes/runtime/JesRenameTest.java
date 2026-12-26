package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.scripting.jes.JesLoader;
import org.junit.jupiter.api.Test;

class JesRenameTest {
  private static JesScene2D renamed() throws Exception {
    JesScene2D scene = JesLoader.load("""
        scene "Rename" {
          item "herb" { type: "consumable" }
          entity "hero" {
            component Panel2D { x: 0 y: 0 w: 10 h: 10 }
            component Stats { hp: 100 maxHp: 100 }
            component Inventory { items: "herb*2" }
            component Equipment { weapon: "sword" }
          }
          entity "slime" {
            component Panel2D { x: 500 y: 0 w: 10 h: 10 }
            component Ai2D { type: "chase" target: "hero" }
          }
          entity "ball" { component PhysicsBody2D { shape: circle x: 50 y: 60 r: 5 } }
          timeline {
            call "hero"
            move "hero" { x: 40 y: 0 dur: 0 }
            damage "hero" { amount: 10 source: "hero" }
            parallel { rotate "hero" { deg: 90 dur: 0 } }
          }
        }
        """);
    assertTrue(scene.rename("hero", "knight"));
    assertTrue(scene.rename("ball", "stone"));
    return scene;
  }

  @Test
  void renamingKeepsWhatBelongsToTheEntity() throws Exception {
    JesScene2D scene = renamed();

    assertEquals(100, scene.getStats("knight").getHp());
    assertEquals(2, scene.getInventory("knight").getCount("herb"));
    assertEquals("sword", scene.getEquipment("knight").get("weapon"));
    assertNull(scene.getStats("hero"));
    assertEquals("knight", scene.getAi("slime").getTarget());
    int bodies = scene.getWorld().getBodies().size();
    assertTrue(scene.removeEntity("stone"));
    assertEquals(bodies - 1, scene.getWorld().getBodies().size());
  }

  @Test
  void timelineStillMovesARenamedEntity() throws Exception {
    JesScene2D scene = renamed();
    assertEquals("hero", scene.exportTimeline().get(0).target, "a call keeps its name");

    for (int i = 0; i < 6; i++) scene.update(16);

    assertEquals(40, scene.find("knight").getX(), 1e-9);
    assertEquals(90, scene.find("knight").getRotationDeg(), 1e-9);
    assertEquals(90, scene.getStats("knight").getHp(), 1e-9);
  }

  @Test
  void scriptCallTargetCanNameAHandlerInsteadOfAnEntity() throws Exception {
    JesScene2D scene = JesLoader.load("""
        scene "Rename" {
          entity "hero" { component Panel2D { x: 0 y: 0 w: 10 h: 10 } }
          timeline {
            event "script_call" { target: "hero" }
            event "script_call" { handler: "focus" target: "hero" }
          }
        }
        """);
    assertTrue(scene.rename("hero", "knight"));
    var calls = new java.util.ArrayList<String>();
    scene.setActionHandler((name, props) -> calls.add(name + "/" + props.get("target")));
    scene.update(16);
    assertEquals(java.util.List.of("hero/hero", "focus/knight"), calls);
  }
}
