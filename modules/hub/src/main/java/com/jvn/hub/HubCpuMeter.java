package com.jvn.hub;

import java.lang.management.ManagementFactory;
import java.util.function.LongSupplier;

/**
 * Measures the Hub's CPU use between refreshes, as a share of all processors.
 *
 * <p>{@code getProcessCpuLoad()} can block the Swing thread for about 60 ms on Windows, while the
 * process CPU time is read in microseconds. This mirrors the engine's {@code ProcessCpuMeter}; the
 * Hub is built from JDK-only sources and cannot depend on the core module.</p>
 */
final class HubCpuMeter {
  /** Shorter intervals are too coarse to measure, so they repeat the previous result. */
  static final long MIN_INTERVAL_NANOS = 200_000_000L;

  private final LongSupplier cpuTimeNanos;
  private final LongSupplier clockNanos;
  private final int processors;
  private long lastCpuNanos;
  private long lastClockNanos;
  private double load = -1.0;

  HubCpuMeter() {
    this(platformCpuTime(), System::nanoTime, Runtime.getRuntime().availableProcessors());
  }

  HubCpuMeter(LongSupplier cpuTimeNanos, LongSupplier clockNanos, int processors) {
    this.cpuTimeNanos = cpuTimeNanos;
    this.clockNanos = clockNanos;
    this.processors = Math.max(1, processors);
    lastCpuNanos = cpuTimeNanos.getAsLong();
    lastClockNanos = clockNanos.getAsLong();
  }

  /** Returns the load from 0 to 1, or -1 when it is unavailable or not measured yet. */
  double sample() {
    long clock = clockNanos.getAsLong();
    long elapsed = clock - lastClockNanos;
    if (elapsed < MIN_INTERVAL_NANOS) return load;
    long cpu = cpuTimeNanos.getAsLong();
    long used = cpu - lastCpuNanos;
    load = cpu >= 0 && lastCpuNanos >= 0 && used >= 0
        ? Math.min(1.0, (double) used / elapsed / processors) : -1.0;
    lastCpuNanos = cpu;
    lastClockNanos = clock;
    return load;
  }

  private static LongSupplier platformCpuTime() {
    var bean = ManagementFactory.getOperatingSystemMXBean();
    return bean instanceof com.sun.management.OperatingSystemMXBean system
        ? system::getProcessCpuTime : () -> -1L;
  }
}
