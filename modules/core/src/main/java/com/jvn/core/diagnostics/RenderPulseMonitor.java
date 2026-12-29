package com.jvn.core.diagnostics;

import java.util.Locale;

/**
 * Measures how regularly frames are drawn and reports it to the Engine Hub, which reads the process output. It
 * works only if the environment variable {@code JVN_HUB_RENDER_STATS} was {@code 1} when the monitor was
 * created.
 *
 * <p>Each line starts with {@code [jvn-frames]} and has these values: frames per second, average and longest
 * frame time in milliseconds, number of late frames, processor load from 0 to 1, used and maximum heap in
 * mebibytes, and the intended frames per second. A frame is late if it took more than 1.5 times the intended
 * time.
 *
 * <p>Not thread-safe. Call it from the thread that draws.
 */
public final class RenderPulseMonitor {
  private final ProcessCpuMeter cpu = "1".equals(System.getenv("JVN_HUB_RENDER_STATS")) ? new ProcessCpuMeter() : null;
  private long start, previous, worst;
  private int frames, spikes;

  /**
   * Records one frame and prints a summary line to standard output about every half second. Does nothing
   * unless the Hub asked for this data.
   *
   * @param now time of the frame in nanoseconds
   * @param target intended frames per second; zero or less means 60
   */
  public void frame(long now, double target) {
    if (cpu == null) return;
    if (previous == 0) { start = previous = now; return; }
    if (target <= 0) target = 60;
    long dt = now - previous;
    previous = now;
    frames++;
    if (dt > 1.5e9 / target) spikes++;
    worst = Math.max(worst, dt);
    long elapsed = now - start;
    if (elapsed < 500_000_000L) return;
    var vm = Runtime.getRuntime();
    System.out.printf(Locale.ROOT, "[jvn-frames] %.2f %.2f %.2f %d %.5f %d %d %.1f%n",
        frames * 1e9 / elapsed, elapsed / 1e6 / frames, worst / 1e6, spikes, cpu.sample(),
        (vm.totalMemory() - vm.freeMemory()) >> 20, vm.maxMemory() >> 20, target);
    start = now;
    frames = spikes = 0;
    worst = 0;
  }
}
