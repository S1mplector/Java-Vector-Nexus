package com.jvn.editor.ui;

import com.jvn.core.diagnostics.RunTelemetry;
import java.util.Locale;

/**
 * Performance values of a running game as three lines of text.
 *
 * @param frame scene and frames per second
 * @param heap memory that the game uses
 * @param images size and number of entries of all image caches together
 */
record StoryRuntimeSummary(String frame, String heap, String images) {
  /** Describes one telemetry sample. */
  static StoryRuntimeSummary of(RunTelemetry sample) {
    long bytes = 0;
    long entries = 0;
    for (var cache : sample.caches()) {
      bytes += cache.bytes();
      entries += cache.entries();
    }
    return new StoryRuntimeSummary(
        String.format(Locale.ROOT, "%s  ·  %.1f FPS", sample.scene(), sample.fps()),
        "Game heap   " + size(sample.heapBytes()),
        "Image caches   " + size(bytes) + "  ·  " + entries + " entries");
  }

  /** Formats a number of bytes in MiB. */
  static String size(long bytes) {
    return String.format(Locale.ROOT, "%.1f MiB", bytes / 1048576.0);
  }
}
