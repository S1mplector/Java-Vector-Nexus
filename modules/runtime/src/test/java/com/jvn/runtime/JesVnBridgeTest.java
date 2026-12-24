package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import com.jvn.scripting.jes.runtime.JesScene2D;

class JesVnBridgeTest {
  private static final String SCRIPT = "bridge/segment.vns";
  private final List<Map<String, Object>> endedEvents = new ArrayList<>();
  private Engine engine;
  private JesScene2D jes;

  @BeforeEach
  void startMinigame() {
    engine = new Engine(ApplicationConfig.builder().build());
    engine.start();
    jes = new JesScene2D();
    jes.registerCall("vnsEnded", endedEvents::add);
    new JesVnBridge(engine).attach(jes);
    engine.scenes().push(jes);
  }

  @Test
  void finishedSegmentReturnsToTheMinigameOnce() {
    VnScene segment = startSegment(Map.of("script", SCRIPT));
    assertTrue(jes.isPaused());

    finish(segment);
    for (int i = 0; i < 5; i++) engine.update(16);

    assertSame(jes, engine.scenes().peek());
    assertFalse(jes.isPaused());
    assertEquals(1, endedEvents.size());
    assertEquals(SCRIPT, endedEvents.getFirst().get("script"));
  }

  @Test
  void closingASegmentEarlyKeepsTheMinigame() {
    startSegment(Map.of("script", SCRIPT));

    engine.scenes().pop();

    assertSame(jes, engine.scenes().peek());
    assertFalse(jes.isPaused());
    assertEquals(1, endedEvents.size());
  }

  @Test
  void disabledAutoPopLeavesTheFinishedSegmentForTheHost() {
    VnScene segment = startSegment(Map.of("script", SCRIPT, "popOnExit", false));

    finish(segment);
    engine.update(16);

    assertSame(segment, engine.scenes().peek());
    assertTrue(endedEvents.isEmpty());
    engine.scenes().pop();
    assertSame(jes, engine.scenes().peek());
    assertEquals(1, endedEvents.size());
  }

  @Test
  void replacementSegmentDoesNotEmptyTheSceneStack() {
    VnScene segment = startSegment(Map.of("script", SCRIPT, "replace", true));

    finish(segment);
    engine.update(16);

    assertSame(segment, engine.scenes().peek());
  }

  private VnScene startSegment(Map<String, Object> props) {
    jes.invokeCall("startVns", props);
    return assertInstanceOf(BridgedVnScene.class, engine.scenes().peek());
  }

  private static void finish(VnScene segment) {
    segment.advance();
    assertEquals(VnNodeType.END, segment.getState().getCurrentNode().getType());
  }
}
