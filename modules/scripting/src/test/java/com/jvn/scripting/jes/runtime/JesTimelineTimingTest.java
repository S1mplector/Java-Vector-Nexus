package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.scripting.jes.JesLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks that timelines take as long as they say, whatever the length of a frame is. */
class JesTimelineTimingTest {

  @ParameterizedTest
  @ValueSource(longs = {1, 7, 16, 33, 250})
  void stepsOneAfterAnotherDoNotAddUpDelays(long frameMs) throws Exception {
    assertEndsAt(1000, frameMs, "wait 100 ".repeat(10));
    assertEndsAt(1000, frameMs, "move \"s\" { x: 5 dur: 100 } fade \"s\" { alpha: 0.5 dur: 100 } ".repeat(5));
  }

  @ParameterizedTest
  @ValueSource(longs = {1, 7, 16, 33, 250})
  void loopsTakeAsLongAsTheirSteps(long frameMs) throws Exception {
    assertEndsAt(1000, frameMs, "loop 10 { wait 100 }");
    assertEndsAt(1000, frameMs, "loop 5 { loop 2 { wait 50 move \"s\" { x: 5 dur: 50 } } }");
    assertEndsAt(1000, frameMs, "loop 100 { wait 10 }");
  }

  @ParameterizedTest
  @ValueSource(longs = {1, 7, 16, 33, 250})
  void jumpsBackTakeAsLongAsTheirSteps(long frameMs) throws Exception {
    JesScene2D scene = scene("label \"again\" wait 10 call \"tick\" jump \"again\"");
    List<String> calls = record(scene);
    for (long time = frameMs; time <= 1000; time += frameMs) {
      scene.update(frameMs);
      assertEquals(time / 10, calls.size(), "calls after " + time + " ms");
    }
  }

  @Test
  void aJumpBackAfterWaitingForACallLosesNoTime() throws Exception {
    JesScene2D scene = scene("label \"again\" move \"s\" { x: 0 } move \"s\" { x: 100 dur: 100 } waitForCall \"go\" jump \"again\"");
    scene.update(100);
    scene.update(16);
    scene.invokeCall("go", Map.of());
    scene.update(16);
    assertEquals(16, scene.find("s").getX(), 1e-6);
  }

  @Test
  void instantStepsShareAFrame() throws Exception {
    JesScene2D scene = scene("""
        visible "s" { value: false } label "here" move "s" { x: 5 } playAudio "bgm" call "end" wait 100 call "late"
        """);
    List<String> calls = record(scene);
    scene.update(16);
    assertEquals(List.of("playAudio", "end"), calls);
    assertEquals(5, scene.find("s").getX(), 1e-6);
    assertFalse(scene.find("s").isVisible());
  }

  @Test
  void aStepStartsWithTheTimeLeftFromTheOneBefore() throws Exception {
    JesScene2D scene = scene("wait 10 move \"s\" { x: 100 dur: 100 }");
    scene.update(16);
    assertEquals(6, scene.find("s").getX(), 1e-6);
  }

  @Test
  void parallelStepsStartWithTheTimeLeftToo() throws Exception {
    JesScene2D scene = scene("wait 10 parallel { move \"s\" { x: 100 dur: 100 } }");
    scene.update(16);
    assertEquals(6, scene.find("s").getX(), 1e-6);
    scene.update(16);
    assertEquals(22, scene.find("s").getX(), 1e-6);

    scene = scene("parallel { loop 1 { wait 10 parallel { move \"s\" { x: 100 dur: 100 } } } }");
    scene.update(16);
    assertEquals(6, scene.find("s").getX(), 1e-6);
  }

  @Test
  void repeatingOnlyInstantStepsRunsThemOncePerFrame() throws Exception {
    for (String timeline : List.of(
        "label \"again\" call \"tick\" jump \"again\"",
        "loop { call \"tick\" }",
        "loop { loop 1 { call \"tick\" } }",
        "label \"again\" call \"tick\" waitForCall \"tick\" wait 0 jump \"again\"")) {
      JesScene2D scene = scene(timeline);
      List<String> calls = record(scene);
      for (int frame = 1; frame <= 3; frame++) {
        scene.update(16);
        assertEquals(frame, calls.size(), timeline);
      }
    }
  }

  @Test
  void aCallThatPausesTheSceneHoldsTheNextStep() throws Exception {
    JesScene2D scene = scene("call \"pause\" call \"next\"");
    List<String> calls = new ArrayList<>();
    scene.setActionHandler((name, props) -> {
      calls.add(name);
      if ("pause".equals(name)) scene.setPaused(true);
    });
    scene.update(16);
    assertEquals(List.of("pause"), calls);
    scene.setPaused(false);
    scene.update(16);
    assertEquals(List.of("pause", "next"), calls);
  }

  /** Plays the steps followed by a call, which must come in the first frame that reaches the given time. */
  private static void assertEndsAt(long expectedMs, long frameMs, String steps) throws Exception {
    JesScene2D scene = scene(steps + " call \"end\"");
    List<String> calls = record(scene);
    long time = 0;
    while (calls.isEmpty() && time < expectedMs * 3) {
      scene.update(frameMs);
      time += frameMs;
    }
    assertTrue(time >= expectedMs && time < expectedMs + frameMs,
        steps + "with frames of " + frameMs + " ms ended after " + time + " ms");
  }

  private static JesScene2D scene(String timeline) throws Exception {
    return JesLoader.load("""
        scene "Demo" {
          entity "s" { component Sprite2D { x: 0 y: 0 w: 10 h: 10 image: "a.png" } }
          timeline { %s }
        }
        """.formatted(timeline));
  }

  private static List<String> record(JesScene2D scene) {
    List<String> calls = new ArrayList<>();
    scene.setActionHandler((name, props) -> calls.add(name));
    return calls;
  }
}
