package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.jvn.scripting.jes.JesLoader;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JesRpgTest {
  @Test
  void defenseIsAvailableToCustomHandlersWhileBuiltInDamageStaysExact() throws Exception {
    JesScene2D scene = scene("""
        item "shield" { type: "equipment" equipSlot: "weapon" defBonus: 5 }
        entity "hero" { component Stats { atk: 6 } }
        entity "slime" {
          component Stats { maxHp: 30 hp: 30 def: 4 }
          component Equipment { weapon: "shield" }
        }
        timeline { damage "slime" { amount: 3 } }
        """);
    assertEquals(9, scene.getStats("slime").getDef());
    scene.update(1);
    assertEquals(27, scene.getStats("slime").getHp());
    scene.invokeCall("attack", Map.of("attacker", "hero", "target", "slime"));
    assertEquals(21, scene.getStats("slime").getHp());
  }

  @Test
  void anAttackerWithoutStatsDoesNotDamageItsTarget() throws Exception {
    JesScene2D scene = scene("""
        entity "slime" { component Stats { maxHp: 30 hp: 30 } }
        """);

    scene.invokeCall("attack", Map.of("attacker", "trap", "target", "slime"));
    assertEquals(30, scene.getStats("slime").getHp());

    scene.applyDamage("slime", 10, "hero");
    assertEquals(20, scene.getStats("slime").getHp());
  }

  @Test
  void unequippingKeepsAnItemThatDoesNotFitInTheInventory() throws Exception {
    JesScene2D scene = scene("""
        item "sword" { type: "equipment" equipSlot: "weapon" }
        item "herb" { type: "consumable" }
        entity "hero" {
          component Inventory { slots: 1 items: "herb*2" }
          component Equipment { weapon: "sword" }
        }
        """);

    scene.invokeCall("unequipItem", Map.of("user", "hero", "slot", "weapon"));

    assertEquals("sword", scene.getEquipment("hero").get("weapon"));

    scene.takeItem("hero", "herb", 2);
    scene.invokeCall("unequipItem", Map.of("user", "hero", "slot", "weapon"));

    assertNull(scene.getEquipment("hero").get("weapon"));
    assertEquals(1, scene.getInventory("hero").getCount("sword"));
  }

  @Test
  void swappingEquipmentKeepsBothItemsWhenTheOldOneDoesNotFitInTheInventory() throws Exception {
    JesScene2D scene = scene("""
        item "sword" { type: "equipment" equipSlot: "weapon" }
        item "axe" { type: "equipment" equipSlot: "weapon" }
        entity "hero" {
          component Inventory { slots: 1 items: "axe*2" }
          component Equipment { weapon: "sword" }
        }
        """);

    scene.invokeCall("equipItem", Map.of("user", "hero", "slot", "weapon", "itemId", "axe"));

    assertEquals("sword", scene.getEquipment("hero").get("weapon"));
    assertEquals(2, scene.getInventory("hero").getCount("axe"));

    scene.takeItem("hero", "axe", 1);
    scene.invokeCall("equipItem", Map.of("user", "hero", "slot", "weapon", "itemId", "axe"));

    assertEquals("axe", scene.getEquipment("hero").get("weapon"));
    assertEquals(Map.of("sword", 1), scene.getInventory("hero").getItemCounts());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "component Stats { atk: 10 } component Equipment { weapon: \"sword\" }",
      "component Equipment { weapon: \"sword\" } component Stats { atk: 10 }"
  })
  void equipmentWornFromTheStartGivesItsBonus(String components) throws Exception {
    JesScene2D scene = scene("""
        item "sword" { type: "equipment" equipSlot: "weapon" atkBonus: 5 }
        entity "hero" { %s }
        """.formatted(components));

    assertEquals(15, scene.getStats("hero").getAtk());
  }

  @ParameterizedTest
  @ValueSource(strings = {"healAmount", "hpRestore"})
  void usingAHealingItemRestoresHp(String property) throws Exception {
    JesScene2D scene = scene("""
        item "potion" { type: "consumable" %s: 50 }
        entity "hero" {
          component Stats { maxHp: 100 hp: 20 }
          component Inventory { items: "potion" }
        }
        """.formatted(property));

    scene.invokeCall("useItem", Map.of("user", "hero", "itemId", "potion"));

    assertEquals(70, scene.getStats("hero").getHp());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "damage \"slime\" { amount: 5 } wait 10 heal \"slime\" { amount: 3 }",
      "parallel { damage \"slime\" { amount: 5 } } wait 10 parallel { heal \"slime\" { amount: 3 } }"
  })
  void timelineDamageLowersHpAndHealRaisesIt(String timeline) throws Exception {
    JesScene2D scene = scene("""
        entity "slime" { component Stats { maxHp: 30 hp: 10 } }
        timeline { %s }
        """.formatted(timeline));

    scene.update(1);
    assertEquals(5, scene.getStats("slime").getHp());

    for (int i = 0; i < 5; i++) scene.update(16);
    assertEquals(8, scene.getStats("slime").getHp());
  }

  private static JesScene2D scene(String body) throws Exception {
    return JesLoader.load("scene \"Rpg\" {\n" + body + "}\n");
  }

  @Test
  void theDeathCallRunsOncePerDeath() throws Exception {
    JesScene2D scene = scene("""
        entity "hero" {
          component Panel2D { x: 0 y: 0 w: 10 h: 10 }
          component Stats { maxHp: 10 hp: 10 onDeathCall: "gameOver" }
        }
        entity "slime" {
          component Panel2D { x: 5 y: 0 w: 10 h: 10 }
          component Ai2D { type: "chase" target: "hero" attackRange: 50 attackAmount: 10 attackIntervalMs: 100 }
        }
        """);
    int[] deaths = {0};
    scene.registerCall("gameOver", props -> deaths[0]++);

    for (int i = 0; i < 60; i++) scene.update(16);
    assertEquals(1, deaths[0]);

    scene.heal("hero", 10, null);
    for (int i = 0; i < 60; i++) scene.update(16);
    assertEquals(2, deaths[0]);
  }
}
