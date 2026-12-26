package com.jvn.hub;

import com.jvn.performance.PerformanceChart;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Locale;
import static com.jvn.hub.RenderPipelineSettings.*;

/** EDT-owned snapshot. A requested preference is never evidence of a renderer. */
final class RenderSession {
  final PerformanceChart load = new PerformanceChart(false);
  final PerformanceChart times = PerformanceChart.frameTimes();
  final ArrayDeque<String> runs = new ArrayDeque<>();
  Mode mode = Mode.AUTO;
  Options options = Options.defaults();
  boolean started;
  String label = "No session", backend = "", adapter = "", vendor = "", driver = "", capabilities = "";
  String activity = "", metrics = "", gpu = "", result = "", cost = "";
  boolean running;
  int spikes;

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

  private static String value(String line) { return line.substring(line.indexOf(':') + 1).trim(); }

  void finish(int exit) {
    running = false;
    activity = exit == 0 ? "Finished" : "Stopped (exit " + exit + ")";
    if (exit == 0 && !result.isBlank() && !cost.isBlank()) {
      runs.addFirst(renderer() + "   ·   " + settings() + "\n" + result + "\n" + cost);
      while (runs.size() > 5) runs.removeLast();
    }
  }

  boolean fallback() { return mode == Mode.HARDWARE && backend.equals("Software"); }

  String renderer() {
    if (backend.isBlank()) return running ? "Detecting renderer…" : !started ? "Renderer not checked" : "Renderer not reported";
    return backend + (adapter.isBlank() ? "" : "   ·   " + adapter) + (fallback() ? "   ·   GPU fallback" : "");
  }

  String settings() {
    if (!started) return "";
    return mode.displayName() + "  /  " + (options.previewMaxFps() == 0 ? "Auto" : options.previewMaxFps()) +
        " FPS  /  VSync " + (options.vsync() ? "on" : "off") + "  /  Cache " + options.shapeCache()
        + (options.dirtyRegions() ? "" : "  /  Full repaint") + (options.occlusionCulling() ? "" : "  /  No culling")
        + (options.diagnosticsEnabled() ? "  /  Diagnostics" : "");
  }

  String report() {
    return String.join("\n", label + "   ·   " + activity, renderer(), settings(),
        "Vendor: " + (vendor.isBlank() ? "—" : vendor) + "   Driver: " + (driver.isBlank() ? "—" : driver),
        "JavaFX hardware features: " + (capabilities.isBlank() ? "—" : capabilities),
        gpu, metrics, String.join("\n\n", runs));
  }
}
