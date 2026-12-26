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
  void anAttackerWithoutStatsDoesNotDamageItsTarget() throws Exception {
    JesScene2D scene = scene("""
        entity "slime" { component Stats { maxHp: 30 hp: 30 } }
        """);

    scene.invokeCall("attack", Map.of("attacker", "trap", "target", "slime"));
    assertEquals(30, scene.getStats("slime").getHp());

    scene.applyDamage("slime", 10, "hero");
    assertEquals(20, scene.getStats("slime").getHp());
  }

  private static JesScene2D scene(String body) throws Exception {
    return JesLoader.load("scene \"Rpg\" {\n" + body + "}\n");
  }
}
