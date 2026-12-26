package com.jvn.core.diagnostics;

import java.lang.management.ManagementFactory;
import java.util.function.LongSupplier;

/**
 * Measures this process's CPU use between calls, as a share of all processors.
 *
 * <p>Use this instead of {@code OperatingSystemMXBean.getProcessCpuLoad()} on a UI thread. On
 * Windows that call can block for tens of milliseconds; reading the process CPU time takes
 * microseconds. Each reader needs its own meter because a call starts the next interval.</p>
 */
public final class ProcessCpuMeter {
  private final LongSupplier cpuTimeNanos;
  private final LongSupplier clockNanos;
  private final int processors;
  private long lastCpuNanos;
  private long lastClockNanos;

  /** Creates a meter for this process. */
  public ProcessCpuMeter() {
    this(platformCpuTime(), System::nanoTime, Runtime.getRuntime().availableProcessors());
  }

  ProcessCpuMeter(LongSupplier cpuTimeNanos, LongSupplier clockNanos, int processors) {
    this.cpuTimeNanos = cpuTimeNanos;
    this.clockNanos = clockNanos;
    this.processors = Math.max(1, processors);
    lastCpuNanos = cpuTimeNanos.getAsLong();
    lastClockNanos = clockNanos.getAsLong();
  }

  /** @return average load from 0 to 1 since the previous call, or -1 when unavailable */
  public double sample() {
    long cpu = cpuTimeNanos.getAsLong();
    long clock = clockNanos.getAsLong();
    long cpuDelta = cpu - lastCpuNanos;
    long clockDelta = clock - lastClockNanos;
    boolean valid = cpu >= 0 && lastCpuNanos >= 0 && cpuDelta >= 0 && clockDelta > 0;
    lastCpuNanos = cpu;
    lastClockNanos = clock;
    return valid ? Math.min(1.0, (double) cpuDelta / clockDelta / processors) : -1.0;
  }

  private static LongSupplier platformCpuTime() {
    var bean = ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class);
    return bean == null ? () -> -1L : bean::getProcessCpuTime;
  }
}
