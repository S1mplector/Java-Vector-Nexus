package com.jvn.hub;

import com.jvn.performance.PerformanceChart;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Locale;
import static com.jvn.hub.RenderPipelineSettings.*;

/**
 * What the last program that the Hub started reported about its drawing. {@link JvnHub} passes the program's
 * output to {@link #accept}, and {@link RenderDashboard} shows the result.
 *
 * <p>It keeps the requested settings apart from what was measured. The renderer is only known once JavaFX has
 * printed it; a request for the graphics card is no proof that it is used. For use on the Swing thread only.
 */
final class RenderSession {
  /** CPU and memory use and frame rate over time. */
  final PerformanceChart load = new PerformanceChart(false);
  /** Longest frame of each report over time. */
  final PerformanceChart times = PerformanceChart.frameTimes();
  /**
   * Results of the last five complete benchmarks as finished texts, the newest first. They stay when a new
   * program starts.
   */
  final ArrayDeque<String> runs = new ArrayDeque<>();
  /** The renderer that was requested for this program. */
  Mode mode = Mode.AUTO;
  /** The settings with which the program was started. */
  Options options = Options.defaults();
  /** Whether any program was started since the Hub runs. */
  boolean started;
  /** What the program reported about itself. Everything is empty until it arrives. */
  String label = "No session", backend = "", adapter = "", vendor = "", driver = "", capabilities = "";
  /**
   * {@code activity} is what the program does now, {@code metrics} the last frame rates, {@code gpu} the last
   * reading from {@link GpuReading}, and {@code result} and {@code cost} are the two lines of a finished
   * benchmark.
   */
  String activity = "", metrics = "", gpu = "", result = "", cost = "";
  boolean running;
  /** Number of slow frames since the program started. */
  int spikes;

  /**
   * Forgets what the last program reported and starts a new session. The results of benchmarks stay, and so
   * does {@code gpu}, which shows the old reading until the next one arrives.
   *
   * @param task name of the program for the user
   * @param requested the renderer that was requested
   * @param tuning the settings with which it starts
   */
  void begin(String task, Mode requested, Options tuning) {
    label = task + "   ·   " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    started = true;
    mode = requested;
    options = tuning;
    backend = adapter = vendor = driver = capabilities = metrics = result = cost = "";
    activity = "Starting";
    running = true;
    spikes = 0;
    load.clear();
    times.clear();
  }

  /**
   * Reads one line of the program's output. It knows JavaFX's own lines about the renderer and those of JVN
   * programs, which start with {@code [jvn-} or {@code [render-check]}. Other lines, and damaged ones, are
   * ignored.
   */
  void accept(String raw) {
    String line = raw.strip();
    if (line.startsWith("Initialized prism pipeline:")) {
      backend = line.substring(line.lastIndexOf('.') + 1).replace("Pipeline", "").trim();
      if (backend.equals("SW")) backend = "Software";
      activity = "Running";
    } else if (line.startsWith("Graphics Vendor:")) vendor = value(line);
    else if (line.startsWith("Renderer:")) adapter = value(line);
    else if (line.startsWith("Version:")) driver = value(line);
    else if (line.startsWith("[render-check] Hardware features:")) capabilities = value(line);
    else if (line.startsWith("[jvn-workload] ")) activity = line.substring(15);
    else if (line.startsWith("[jvn-result] ")) result = line.substring(13);
    else if (line.startsWith("[jvn-cost] ")) cost = line.substring(11);
    else if (line.startsWith("[jvn-frames] ")) {
      String[] fields = line.split("\\s+");
      if (fields.length != 9) return;
      try {
        double fps = Double.parseDouble(fields[1]), mean = Double.parseDouble(fields[2]);
        double worst = Double.parseDouble(fields[3]), cpu = Double.parseDouble(fields[5]);
        int count = Integer.parseInt(fields[4]);
        long heap = Long.parseLong(fields[6]), max = Long.parseLong(fields[7]);
        double target = Double.parseDouble(fields[8]);
        long now = PerformanceChart.now();
        load.add(new PerformanceChart.Sample(now, cpu, heap, max, fps, target, -1));
        times.addFrameTime(now, worst);
        spikes += count;
        metrics = String.format(Locale.ROOT,
            "%.1f FPS   ·   %.1f ms mean   ·   %.1f ms worst   ·   %d spikes   ·   CPU %s   ·   Heap %d MiB",
            fps, mean, worst, spikes, cpu < 0 ? "—" : Math.round(cpu * 100) + "%", heap);
      } catch (NumberFormatException ignored) { /* Unexpected child output. */ }
    }
  }

  /** Returns the text after the first colon of a line. */
  private static String value(String line) { return line.substring(line.indexOf(':') + 1).trim(); }

  /**
   * Ends the session. If the program was a benchmark that finished without an error, its result is added to
   * {@link #runs}.
   *
   * @param exit exit code of the program
   */
  void finish(int exit) {
    running = false;
    activity = exit == 0 ? "Finished" : "Stopped (exit " + exit + ")";
    if (exit == 0 && !result.isBlank() && !cost.isBlank()) {
      runs.addFirst(renderer() + "   ·   " + settings() + "\n" + result + "\n" + cost);
      while (runs.size() > 5) runs.removeLast();
    }
  }

  /**
   * Returns whether the graphics card was requested but JavaFX uses software. False as long as the renderer
   * isn't known.
   */
  boolean fallback() { return mode == Mode.HARDWARE && backend.equals("Software"); }

  /**
   * Returns a text for the user with the renderer and the graphics card, or with the reason why they aren't
   * known.
   */
  String renderer() {
    if (backend.isBlank()) return running ? "Detecting renderer…" : !started ? "Renderer not checked" : "Renderer not reported";
    return backend + (adapter.isBlank() ? "" : "   ·   " + adapter) + (fallback() ? "   ·   GPU fallback" : "");
  }

  /**
   * Returns a text for the user with the settings of this session, or an empty text before the first one.
   * Values that nearly always stay the same are only named if they differ.
   */
  String settings() {
    if (!started) return "";
    return mode.displayName() + "  /  " + (options.previewMaxFps() == 0 ? "Auto" : options.previewMaxFps()) +
        " FPS  /  VSync " + (options.vsync() ? "on" : "off") + "  /  Cache " + options.shapeCache()
        + (options.dirtyRegions() ? "" : "  /  Full repaint") + (options.occlusionCulling() ? "" : "  /  No culling")
        + (options.diagnosticsEnabled() ? "  /  Diagnostics" : "");
  }

  /** Returns everything that is known as a text of several lines, which the user can copy into a bug report. */
  String report() {
    return String.join("\n", label + "   ·   " + activity, renderer(), settings(),
        "Vendor: " + (vendor.isBlank() ? "—" : vendor) + "   Driver: " + (driver.isBlank() ? "—" : driver),
        "JavaFX hardware features: " + (capabilities.isBlank() ? "—" : capabilities),
        gpu, metrics, String.join("\n\n", runs));
  }
}
