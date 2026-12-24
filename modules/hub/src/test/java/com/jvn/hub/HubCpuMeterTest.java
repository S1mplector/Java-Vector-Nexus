package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HubCpuMeterTest {
  private static final long SECOND = 1_000_000_000L;
  private final long[] cpu = {0};
  private final long[] clock = {0};

  private HubCpuMeter meter(int processors) {
    return new HubCpuMeter(() -> cpu[0], () -> clock[0], processors);
  }

  @Test
  void reportsTheShareOfAllProcessorsSinceThePreviousRefresh() {
    var meter = meter(4);
    cpu[0] = SECOND;
    clock[0] = SECOND;
    assertEquals(0.25, meter.sample(), 1e-9);
    clock[0] = 2 * SECOND;
    assertEquals(0.0, meter.sample(), 1e-9);
  }

  @Test
  void refreshesInQuickSuccessionDoNotCauseASpike() {
    var meter = meter(1);
    assertEquals(-1.0, meter.sample(), "nothing measured yet");
    cpu[0] = SECOND / 2;
    clock[0] = SECOND;
    assertEquals(0.5, meter.sample(), 1e-9);
    cpu[0] += 15_600_000L;
    clock[0] += 1_000_000L;
    assertEquals(0.5, meter.sample(), 1e-9);
    clock[0] = 2 * SECOND;
    assertEquals(0.0156, meter.sample(), 1e-9);
  }

  @Test
  void reportsUnavailableReadingsAndRecovers() {
    cpu[0] = -1;
    var meter = meter(1);
    clock[0] = SECOND;
    assertEquals(-1.0, meter.sample());
    cpu[0] = 0;
    clock[0] = 2 * SECOND;
    assertEquals(-1.0, meter.sample(), "no earlier reading to compare with");
    cpu[0] = SECOND / 2;
    clock[0] = 3 * SECOND;
    assertEquals(0.5, meter.sample(), 1e-9);
  }

  @Test
  void platformMeterSeesThisProcessWorking() {
    var meter = new HubCpuMeter();
    long end = System.nanoTime() + 300_000_000L;
    while (System.nanoTime() < end) Thread.onSpinWait();
    double load = meter.sample();
    assertTrue(load > 0 && load <= 1, "load: " + load);
  }
}
