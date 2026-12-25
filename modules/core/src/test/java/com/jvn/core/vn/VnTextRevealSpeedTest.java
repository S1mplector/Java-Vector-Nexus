package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VnTextRevealSpeedTest {
  @ParameterizedTest
  @CsvSource({"30,16", "20,16", "10,16", "5,16", "1,16", "20,8", "5,8", "30,33"})
  void revealTimeFollowsTheSettingAtAnyFrameRate(int msPerCharacter, int frameMs) {
    int length = 120;
    VnScene scene = scene("x".repeat(length), msPerCharacter);

    long elapsed = 0;
    while (scene.getState().getTextRevealProgress() < length && elapsed < 60_000) {
      scene.update(frameMs);
      elapsed += frameMs;
    }

    long ideal = (long) length * msPerCharacter;
    assertTrue(elapsed >= ideal && elapsed < ideal + frameMs, "expected about " + ideal + " but was " + elapsed);
  }

  @Test
  void fastTextStillStopsAtAWaitTag() {
    VnScene scene = scene("Hi{w} there.", 1);

    for (int i = 0; i < 10; i++) scene.update(16);

    assertEquals(2, scene.getState().getTextRevealProgress());
    assertTrue(scene.getState().isWaitingForInput());
  }

  @ParameterizedTest
  @CsvSource({
      "{speed=0.5}abcdefghij{/speed}, 20, 400",
      "{speed=2}abcdefghij{/speed}, 20, 100",
      "abcde{speed=0.5}fghij{/speed}, 20, 300",
      "abcde{delay=500}fghij, 20, 700",
      "{delay=500}abcdefghij, 0, 500",
      "{speed=0}abcdefghij{/speed}, 20, 200",
      "{speed=-1}abcdefghij{/speed}, 20, 200",
      "{speed=oops}{delay=-9}abcdefghij, 20, 200",
      "{SPEED=0.5}abcdefghij, 20, 400",
  })
  void speedAndDelayTagsChangeTheRevealTime(String text, int msPerCharacter, long ideal) {
    for (int frameMs : new int[] {5, 16}) {
      VnScene scene = scene(text, msPerCharacter);
      long elapsed = 0;
      while (scene.getState().getTextRevealProgress() < 10 && elapsed < 60_000) {
        scene.update(frameMs);
        elapsed += frameMs;
      }
      assertTrue(elapsed >= ideal && elapsed < ideal + frameMs, "expected about " + ideal + " but was " + elapsed);
    }
  }

  private static VnScene scene(String text, int msPerCharacter) {
    VnScene scene = new VnScene(new VnScenarioBuilder("reveal").dialogue("N", text).end().build());
    scene.getState().getSettings().setTextSpeed(msPerCharacter);
    scene.onEnter();
    return scene;
  }
}
