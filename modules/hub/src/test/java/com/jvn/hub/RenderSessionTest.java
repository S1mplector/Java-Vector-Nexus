package com.jvn.hub;

import com.jvn.performance.PerformanceChart.Metric;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.jvn.hub.RenderPipelineSettings.*;
import static org.junit.jupiter.api.Assertions.*;

class RenderSessionTest {
  @Test void observesOnlyInitializedBackendAndResetsStaleMeasurements() {
    var session = new RenderSession();
    session.begin("Probe", Mode.HARDWARE, Options.defaults());
    session.accept("Prism pipeline name = com.sun.prism.es2.ES2Pipeline");
    assertEquals("", session.backend);
    session.accept("Initialized prism pipeline: com.sun.prism.sw.SWPipeline");
    session.accept("BUILD SUCCESSFUL in 7s");
    session.finish(0);
    assertTrue(session.fallback());
    assertTrue(session.renderer().contains("Software"));
    session.begin("Run Editor", Mode.AUTO, Options.defaults());
    assertFalse(session.fallback());
    assertEquals("", session.backend);
    session.accept("Initialized prism pipeline: com.sun.prism.es2.ES2Pipeline");
    session.accept("       Renderer: Apple M3 Pro");
    session.accept("[jvn-frames] malformed");
    session.accept("[jvn-frames] 59 16.95 34.5 2 0.01 250 1024 60");
    assertTrue(session.renderer().contains("Apple M3 Pro"));
    assertEquals(59, session.load.peak(Metric.FPS).fps());
    assertTrue(session.times.summary().contains("34.5"));
    assertEquals(2, session.spikes);
  }

  @Test void comparesOnlyCompletedRunsAndRetainsTheSettingsUsed() {
    var env = new HashMap<String, String>();
    assertTrue(applyLaunchEnvironment(env, List.of("gradlew", ":editor:benchmarkGraphics"),
        Mode.AUTO, Options.defaults()));
    assertEquals("1", env.get("JVN_HUB_RENDER_STATS"));
    var session = new RenderSession();
    for (int fps : List.of(30, 60, 120)) {
      session.begin("Benchmark", Mode.AUTO, Options.defaults().withPreviewMaxFps(fps));
      session.accept("[jvn-result] 30 FPS");
      session.accept("[jvn-cost] 0 spikes");
      session.finish(fps == 120 ? 1 : 0);
    }
    assertEquals(2, session.runs.size());
    assertTrue(session.runs.getFirst().contains("60 FPS"));
    assertTrue(session.runs.getLast().contains("30 FPS"));
  }

  @Test void parsesOptionalDeviceCounters() {
    assertEquals("System GPU 17%   ·   1024 MiB shared", GpuReading.parse(
        "\"Device Utilization %\"=17,\"In use system memory\"=1073741824", true));
    assertEquals("System GPU 30%   ·   500 MiB VRAM", GpuReading.parse("30, 500", false));
    assertEquals("", GpuReading.parse("N/A", false));
  }
}
