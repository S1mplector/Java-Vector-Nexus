package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.scene.Scene;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RuntimeFramePacerTest {
  private static final long SECOND = 1_000_000_000L;

  private record Totals(int updates, int renders, long gameMs, long longestStepMs) {}

  private static Totals run(RuntimeFramePacer pacer, long startNs, long pulseNs, long durationNs, boolean minimized) {
    int updates = 0;
    int renders = 0;
    long gameMs = 0;
    long longest = 0;
    for (long t = startNs; t <= startNs + durationNs; t += pulseNs) {
      var frame = pacer.next(t, minimized);
      if (frame.update()) updates++;
      if (frame.render()) renders++;
      gameMs += frame.deltaMs();
      longest = Math.max(longest, frame.deltaMs());
    }
    return new Totals(updates, renders, gameMs, longest);
  }

  @ParameterizedTest
  @ValueSource(ints = {75, 100, 120, 144, 165, 240})
  void fastDisplaysAverageSixtyFramesPerSecond(int refreshRate) {
    var totals = run(new RuntimeFramePacer(60), 0, SECOND / refreshRate, 10 * SECOND, false);
    assertEquals(600, totals.renders(), 20);
    assertEquals(totals.renders(), totals.updates());
    assertEquals(10_000, totals.gameMs(), 20);
  }

  @ParameterizedTest
  @ValueSource(doubles = {30, 59.94, 60, 60.05})
  void displaysAtOrBelowTheLimitDrawEveryPulse(double refreshRate) {
    long pulse = Math.round(SECOND / refreshRate);
    var totals = run(new RuntimeFramePacer(60), 0, pulse, 10 * SECOND, false);
    assertEquals(10 * SECOND / pulse, totals.renders());
  }

  @Test
  void smallPulseJitterDoesNotDropFramesOnASixtyHertzDisplay() {
    var pacer = new RuntimeFramePacer(60);
    pacer.next(0, false);
    long pulse = SECOND / 60;
    for (int i = 1; i <= 600; i++) {
      long jitter = i % 2 == 0 ? 400_000L : -400_000L;
      assertTrue(pacer.next(i * pulse + jitter, false).render(), "pulse " + i);
    }
  }

  @Test
  void zeroLimitFollowsTheDisplay() {
    var totals = run(new RuntimeFramePacer(0), 0, SECOND / 165, SECOND, false);
    assertEquals(165, totals.renders(), 1);
    assertEquals(1_000, totals.gameMs(), 10);
  }

  @Test
  void minimizedWindowDrawsRarelyButKeepsRealTime() {
    var totals = run(new RuntimeFramePacer(60), 0, 500_000L, 10 * SECOND, true);
    assertEquals(300, totals.updates(), 20);
    assertEquals(100, totals.renders(), 25);
    assertEquals(10_000, totals.gameMs(), 50);
  }

  @Test
  void minimizedIntervalAppliesEvenWithoutAVisibleLimit() {
    var totals = run(new RuntimeFramePacer(0), 0, 500_000L, 10 * SECOND, true);
    assertTrue(totals.updates() < 350, "updates: " + totals.updates());
  }

  @Test
  void engineTimeIsNotClampedWhileMinimized() {
    long[] advanced = {0};
    var engine = new Engine(ApplicationConfig.builder().build());
    engine.start();
    engine.scenes().push(new Scene() {
      @Override public void update(long deltaMs) { advanced[0] += deltaMs; }
    });
    var pacer = new RuntimeFramePacer(60);
    for (long t = 0; t <= 10 * SECOND; t += 500_000L) {
      var frame = pacer.next(t, true);
      if (frame.update()) engine.update(frame.deltaMs());
    }
    assertEquals(10_000, advanced[0], 100);
  }

  @Test
  void restoringTheWindowDrawsOnTheNextPulse() {
    var pacer = new RuntimeFramePacer(60);
    run(pacer, 0, 500_000L, SECOND, true);
    assertTrue(pacer.next(SECOND + 1_000_000L, false).render());
  }

  @Test
  void aLongStallDoesNotCauseABurstOfFrames() {
    var pacer = new RuntimeFramePacer(60);
    pacer.next(0, false);
    var resumed = pacer.next(5 * SECOND, false);
    assertTrue(resumed.render());
    assertEquals(5_000, resumed.deltaMs());
    assertFalse(pacer.next(5 * SECOND + 1_000_000L, false).update());
  }
}
