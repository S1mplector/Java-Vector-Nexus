package com.jvn.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import org.junit.jupiter.api.Test;

class SwingLauncherMouseTest {
  @Test
  void theMouseFollowsTheScalingOfTheScene() {
    Engine engine = new Engine(ApplicationConfig.builder().width(800).height(600).build());

    SwingLauncher.moveMouse(engine, 2000, 1200, 1000, 600);

    assertEquals(400, engine.input().getMouseX(), 1e-6);
    assertEquals(300, engine.input().getMouseY(), 1e-6);
  }
}
