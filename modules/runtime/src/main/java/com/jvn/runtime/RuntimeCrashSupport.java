package com.jvn.runtime;

import com.jvn.core.diagnostics.CrashReport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Writes a report when a thread of the running game ends with an exception that nobody caught.
 *
 * <p>The report contains the used memory, the thread, the exception with its stack trace and, if there is one,
 * the last story state from {@link #updateVnStateSnapshot}. It is saved as
 * {@code ~/.jvn/crashes/runtime-<time>.json} with the time in UTC, and its path is logged. Recent lines of the
 * log are not included.
 *
 * <p>Call {@link #install()} once during application startup.
 */
public final class RuntimeCrashSupport {

  private static final Logger log = LoggerFactory.getLogger(RuntimeCrashSupport.class);
  /** Time in the name of a report, in UTC and exact to the second. */
  private static final DateTimeFormatter TS_FMT =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

  /** What {@link #updateVnStateSnapshot} stored last, or {@code null} for nothing. */
  private static volatile String lastVnStateSnapshot = null;

  private RuntimeCrashSupport() {}

  /** Call once on startup to register the uncaught-exception handler. */
  public static void install() {
    Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
      try {
        handleCrash(thread, throwable);
      } catch (Throwable secondary) {
        log.error("RuntimeCrashSupport: secondary failure writing crash report", secondary);
      }
    });
    log.debug("RuntimeCrashSupport installed");
  }

  /**
   * Stores a description of the current story state, which the next crash report includes. It replaces the one
   * before. The text goes into the report as it is, so leave out anything private.
   *
   * @param snapshot description of the state, or {@code null} to include none
   */
  public static void updateVnStateSnapshot(String snapshot) {
    lastVnStateSnapshot = snapshot;
  }

  /**
   * Creates the report and writes it to disk. Problems with the folder or file are logged instead of thrown.
   * Two crashes within the same second share a file name, so the later one replaces the first.
   */
  private static void handleCrash(Thread thread, Throwable throwable) {
    long heapMb = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / (1024 * 1024);

    StringWriter sw = new StringWriter();
    throwable.printStackTrace(new PrintWriter(sw));

    CrashReport report = CrashReport.builder()
        .heapUsedMb(heapMb)
        .thread(thread.getName())
        .exceptionType(throwable.getClass().getName())
        .exceptionMessage(throwable.getMessage())
        .stackTrace(sw.toString())
        .recentLogLines(List.of())
        .vnState(lastVnStateSnapshot)
        .build();

    Path crashDir = Path.of(System.getProperty("user.home"), ".jvn", "crashes");
    try {
      Files.createDirectories(crashDir);
    } catch (IOException e) {
      log.error("RuntimeCrashSupport: could not create crash dir {}", crashDir, e);
      return;
    }

    String timestamp = TS_FMT.format(Instant.now());
    Path reportFile = crashDir.resolve("runtime-" + timestamp + ".json");
    try {
      Files.writeString(reportFile, report.toJson(), StandardCharsets.UTF_8);
      log.error("RuntimeCrashSupport: crash report written to {}", reportFile);
    } catch (IOException e) {
      log.error("RuntimeCrashSupport: could not write crash report", e);
    }
  }
}
