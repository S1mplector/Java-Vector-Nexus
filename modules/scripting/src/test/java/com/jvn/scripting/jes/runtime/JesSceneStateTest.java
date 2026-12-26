package com.jvn.scripting.jes.runtime;

import com.jvn.core.scene2d.Sprite2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class JesSceneStateTest {
  @Test
  public void entityAliasesResolveWithoutCreatingAdditionalSceneEntities() {
    JesScene2D scene = new JesScene2D();
    Sprite2D body = new Sprite2D("body.png", 10, 10);
    scene.add(body);
    scene.registerEntity("john_current_body", body);
    scene.registerEntityAlias("john_neutral_body", body);
    scene.registerEntityAlias("john_talking_body", body);

    assertSame(body, scene.find("john_current_body"));
    assertSame(body, scene.find("john_neutral_body"));
    assertSame(body, scene.find("john_talking_body"));
    assertEquals(java.util.Set.of("john_current_body"), scene.names());
    assertEquals(java.util.Set.of("john_current_body"), scene.exportNamed().keySet());
  }

  @Test
  public void savesAndRestoresCoreState() {
    JesScene2D scene = new JesScene2D();
    Sprite2D hero = new Sprite2D("hero.png", 10, 10);
    hero.setPosition(5, 6);
    scene.add(hero);
    scene.registerEntity("hero", hero);
    scene.setPlayerName("hero");
    scene.setGridSize(1, 1);

    Stats stats = new Stats();
    stats.setMaxHp(10);
    stats.setHp(8);
    stats.setAtk(4);
    stats.setAtkBonus(1);
    scene.setStats("hero", stats);

    Inventory inv = new Inventory();
    inv.setSlots(2);
    inv.add("potion", 3);
    scene.setInventory("hero", inv);

    Equipment eq = new Equipment();
    eq.set("weapon", "sword");
    scene.setEquipment("hero", eq);

    // Save baseline
    scene.setPlayerFacing("up"); // force a known value
    JesSceneState saved = scene.saveState();

    // Mutate
    hero.setPosition(100, 100);
    stats.setHp(1);
    inv.remove("potion", 3);
    eq.set("weapon", null);
    scene.setPlayerFacing("left");

    // Restore
    scene.loadState(saved);

    assertEquals(5.0, hero.getX(), 1e-6);
    assertEquals(6.0, hero.getY(), 1e-6);
    assertEquals(8.0, stats.getHp(), 1e-6);
    assertEquals(4.0, stats.getBaseAtk(), 1e-6);
    assertEquals(1.0, stats.getAtkBonus(), 1e-6);
    assertEquals(3, scene.getInventory("hero").getCount("potion"));
    assertEquals("sword", scene.getEquipment("hero").get("weapon"));
    assertEquals("up", scene.getPlayerFacing());
  }

  @Test
  public void restoresInventoriesOfStatesWithoutSlotCounts() {
    JesScene2D scene = new JesScene2D();
    JesSceneState state = new JesSceneState();
    state.inventories.put("hero", new java.util.HashMap<>(java.util.Map.of("potion", 3)));
    state.inventorySlots = null;

    scene.loadState(state);

    assertEquals(3, scene.getInventory("hero").getCount("potion"));
  }
}
