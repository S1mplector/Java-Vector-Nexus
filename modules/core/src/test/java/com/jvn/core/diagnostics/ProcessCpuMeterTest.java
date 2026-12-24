package com.jvn.core.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProcessCpuMeterTest {
  private final long[] cpu = {0};
  private final long[] clock = {0};

  private ProcessCpuMeter meter(int processors) {
    return new ProcessCpuMeter(() -> cpu[0], () -> clock[0], processors);
  }

  @Test
  void reportsTheShareOfAllProcessorsSinceThePreviousCall() {
    var meter = meter(4);
    cpu[0] = 1_000;
    clock[0] = 1_000;
    assertEquals(0.25, meter.sample(), 1e-9);
    cpu[0] = 3_000;
    clock[0] = 2_000;
    assertEquals(0.5, meter.sample(), 1e-9);
    clock[0] = 3_000;
    assertEquals(0.0, meter.sample(), 1e-9);
  }

  @Test
  void limitsRoundingAboveFullLoad() {
    var meter = meter(1);
    cpu[0] = 1_100;
    clock[0] = 1_000;
    assertEquals(1.0, meter.sample(), 1e-9);
  }

  @Test
  void reportsUnavailableReadingsAndRecovers() {
    cpu[0] = -1;
    var meter = meter(2);
    clock[0] = 1_000;
    assertEquals(-1.0, meter.sample());
    cpu[0] = 500;
    clock[0] = 2_000;
    assertEquals(-1.0, meter.sample(), "no earlier reading to compare with");
    assertEquals(-1.0, meter.sample(), "no time has passed");
    cpu[0] = 1_500;
    clock[0] = 3_000;
    assertEquals(0.5, meter.sample(), 1e-9);
  }

  @Test
  void platformMeterSeesThisProcessWorking() {
    var meter = new ProcessCpuMeter();
    long end = System.nanoTime() + 300_000_000L;
    while (System.nanoTime() < end) Thread.onSpinWait();
    double load = meter.sample();
    assertTrue(load > 0 && load <= 1, "load: " + load);
  }
}
