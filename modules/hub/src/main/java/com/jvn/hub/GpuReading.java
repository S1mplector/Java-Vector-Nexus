package com.jvn.hub;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Reads how busy the graphics card is. The values are for the whole computer and not only for JVN. They come
 * from {@code ioreg} on macOS and {@code nvidia-smi} elsewhere, so there are none on computers with other
 * graphics cards.
 *
 * <p>A reading starts a program and waits for it. {@link RenderDashboard} therefore takes it on a background
 * thread, and only while its chart is visible.
 */
final class GpuReading {
  /**
   * Takes a reading, waiting for at most about two seconds.
   *
   * @return a text for the user such as {@code System GPU 12%   ·   512 MiB VRAM}, or an empty text if there is
   *     no reading
   */
  static String sample() {
    boolean mac = System.getProperty("os.name", "").startsWith("Mac");
    try {
      String[] command = mac ? new String[]{"/usr/sbin/ioreg", "-r", "-d", "1", "-c", "IOAccelerator"}
          : new String[]{"nvidia-smi", "--query-gpu=utilization.gpu,memory.used", "--format=csv,noheader,nounits"};
      var process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
      var timeout = process.onExit().orTimeout(2, TimeUnit.SECONDS).exceptionally(error -> process.destroyForcibly());
      try (var stream = process.getInputStream()) {
        var text = new String(stream.readNBytes(1 << 20), StandardCharsets.UTF_8);
        if (timeout.join().exitValue() != 0) return "";
        return parse(text, mac);
      } finally { if (process.isAlive()) process.destroyForcibly(); }
    } catch (IOException | RuntimeException unavailable) { return ""; }
  }

  /**
   * Makes the text for the user from the output of a program. If there are several graphics cards, only the
   * first counts. The memory is left out if the output doesn't name it.
   *
   * @param mac whether the text comes from {@code ioreg}, which counts memory in bytes, and not from
   *     {@code nvidia-smi}, which counts in MiB
   * @return the text, or an empty one if the usage is missing
   */
  static String parse(String text, boolean mac) {
    var utilization = Pattern.compile(mac ? "\"Device Utilization %\"=(\\d+)" : "(?m)^(\\d+),").matcher(text);
    var memory = Pattern.compile(mac ? "\"In use system memory\"=(\\d+)" : "(?m)^\\d+,\\s*(\\d+)").matcher(text);
    if (!utilization.find()) return "";
    String usage = "System GPU " + utilization.group(1) + "%";
    if (!memory.find()) return usage;
    long amount = Long.parseLong(memory.group(1));
    return usage + String.format(Locale.ROOT, "   ·   %d MiB %s", mac ? amount >> 20 : amount, mac ? "shared" : "VRAM");
  }
}
