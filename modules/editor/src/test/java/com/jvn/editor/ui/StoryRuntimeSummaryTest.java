package com.jvn.editor.ui;

import com.jvn.core.diagnostics.RunTelemetry;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoryRuntimeSummaryTest {
  @Test void reportsGameHeapSeparatelyFromImageCacheEstimates() {
    var sample = new RunTelemetry("VnScene", 59.94, 2.5, 64L << 20, 800, 600, 1, 2, 0, 4,
        List.of(new RunTelemetry.Cache("Backgrounds", 1, 3L << 20, 5, 0, "room.png", ""),
            new RunTelemetry.Cache("Sprites", 2, 1L << 19, 3, 5, "ginger.png", "old.png")));
    var summary = StoryRuntimeSummary.of(RunTelemetry.decode(sample.encode()));
    assertEquals("Game heap   64.0 MiB", summary.heap());
    assertEquals("Image caches   3.5 MiB  ·  3 entries", summary.images());
    assertEquals("VnScene  ·  59.9 FPS", summary.frame());
  }
}
