package com.jvn.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SwingFrameClockTest {
  @Test
  void framesThatLastPartOfAMillisecondLongerDoNotSlowTheGameDown() {
    SwingLauncher.FrameClock clock = new SwingLauncher.FrameClock();
    long now = 5_000_000_000L;
    assertEquals(0, clock.tick(now));

    long played = 0;
    for (int frame = 0; frame < 600; frame++) {
      now += 16_900_000L;
      played += clock.tick(now);
    }

    assertEquals(600 * 16.9, played, 1.0);
  }
}
