package com.jvn.hub;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Optional, device-wide readings. Called off the EDT only while monitoring. */
final class GpuReading {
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
