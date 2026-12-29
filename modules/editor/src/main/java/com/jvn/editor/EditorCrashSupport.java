package com.jvn.editor;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.diagnostics.CrashReport;
import com.jvn.editor.ui.EditorDialogs;

import javafx.application.Platform;

/**
 * Handles exceptions that nothing else in the editor caught: writes a crash log and shows an error dialog. The
 * editor keeps running afterwards, so that the user can still save work in other windows.
 *
 * <p>Only one dialog is shown at a time. If more exceptions follow while it is open, they are only written to
 * log files. Running out of memory is handled with special care, because even writing the report needs some.
 */
final class EditorCrashSupport {
  private static final Logger log = LoggerFactory.getLogger(EditorCrashSupport.class);
  private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
  private static final AtomicBoolean SHOWING_ALERT = new AtomicBoolean(false);
  /**
   * Memory that is given up when none is left, so that the crash log can still be written. It isn't reserved
   * again afterwards.
   */
  private static volatile byte[] emergencyMemoryReserve = new byte[2 * 1024 * 1024];
  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private EditorCrashSupport() {}

  /** Makes this class the handler of uncaught exceptions on every thread. Later calls do nothing. */
  static void installProcessHandler() {
    if (!INSTALLED.compareAndSet(false, true)) return;
    Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> handleUncaught(thread, throwable));
  }

  /**
   * Writes a crash report as readable text and as JSON to the user's log folder. The names of both files
   * contain the current time to the second.
   *
   * @param throwable the error; {@code null} is reported as an unknown one
   * @param thread thread in which it happened, or {@code null} if it isn't known
   * @return the text file, or {@code null} if the report couldn't be written
   */
  static Path writeCrashLog(Throwable throwable, Thread thread) {
    try {
      Path dir = defaultLogDirectory();
      Files.createDirectories(dir);
      String ts = FILE_TIME.format(LocalDateTime.now());

      // Human-readable .log
      Path logFile = dir.resolve("editor-crash-" + ts + ".log");
      Files.writeString(logFile, buildCrashReport(throwable, thread), StandardCharsets.UTF_8);

      // Machine-readable .json (shared CrashReport model)
      Throwable t = throwable != null ? throwable : new RuntimeException("Unknown editor failure");
      StringWriter sw = new StringWriter();
      t.printStackTrace(new PrintWriter(sw));
      long heapMb = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / (1024 * 1024);
      CrashReport report = CrashReport.builder()
          .heapUsedMb(heapMb)
          .thread(thread != null ? thread.getName() : "unknown")
          .exceptionType(t.getClass().getName())
          .exceptionMessage(t.getMessage())
          .stackTrace(sw.toString())
          .recentLogLines(List.of())
          .build();
      Path jsonFile = dir.resolve("editor-crash-" + ts + ".json");
      Files.writeString(jsonFile, report.toJson(), StandardCharsets.UTF_8);

      return logFile;
    } catch (Exception e) {
      log.warn("Failed to write crash log: {}", e.getMessage());
      return null;
    }
  }

  /**
   * Returns the readable text of a crash report: time, thread, exception and stack trace.
   *
   * @param throwable the error; {@code null} is reported as an unknown one
   * @param thread thread in which it happened; {@code null} means the current one
   */
  static String buildCrashReport(Throwable throwable, Thread thread) {
    Throwable failure = throwable != null ? throwable : new RuntimeException("Unknown editor failure");
    Thread sourceThread = thread != null ? thread : Thread.currentThread();
    StringWriter stack = new StringWriter();
    failure.printStackTrace(new PrintWriter(stack));
    return """
        JVN Editor Crash Report
        Timestamp: %s
        Thread: %s
        Exception: %s
        Message: %s

        Stack Trace:
        %s
        """.formatted(
        DISPLAY_TIME.format(LocalDateTime.now()),
        sourceThread.getName(),
        failure.getClass().getName(),
        safeMessage(failure),
        stack.toString().stripTrailing());
  }

  /**
   * Handles an exception that ended a task or event. It is logged and written to a crash log on the thread
   * where it happened, and then shown to the user on the JavaFX thread. If JavaFX isn't running, the log is all
   * there is. A known harmless exception of JavaFX is only logged.
   */
  private static void handleUncaught(Thread thread, Throwable throwable) {
    if (isRecoverableJavaFxToolbarTraversalBug(throwable)) {
      log.warn(
          "Suppressed recoverable JavaFX ToolBar focus traversal failure (JDK-8364088) on thread {}",
          thread != null ? thread.getName() : "unknown");
      return;
    }
    boolean outOfMemory = containsOutOfMemory(throwable);
    if (outOfMemory) emergencyMemoryReserve = null;
    Path logFile = writeCrashLog(throwable, thread);
    if (throwable != null) {
      log.error("Uncaught exception on thread {}", thread.getName(), throwable);
    }
    if (Platform.isFxApplicationThread()) {
      showCrashAlert(thread, throwable, logFile, outOfMemory);
      return;
    }
    try {
      Platform.runLater(() -> showCrashAlert(thread, throwable, logFile, outOfMemory));
    } catch (IllegalStateException ignored) {
            // reason: JavaFX state race on shutdown; not actionable at call site
      // JavaFX toolkit is not available; stderr/log file are the fallback.
    }
  }

  /**
   * Returns whether an exception comes from a known JavaFX toolbar bug (JDK-8364088) that is safe to ignore. It
   * happens when the focus moves within a toolbar and is recognized by the methods in its stack trace.
   */
  static boolean isRecoverableJavaFxToolbarTraversalBug(Throwable throwable) {
    if (!(throwable instanceof NullPointerException)) return false;
    boolean toolbarSelect = false;
    boolean focusCleanup = false;
    for (StackTraceElement frame : throwable.getStackTrace()) {
      if ("javafx.scene.control.skin.ToolBarSkin$1".equals(frame.getClassName())
          && "select".equals(frame.getMethodName())) {
        toolbarSelect = true;
      }
      if ("javafx.scene.Scene$ScenePulseListener".equals(frame.getClassName())
          && "focusCleanup".equals(frame.getMethodName())) {
        focusCleanup = true;
      }
    }
    return toolbarSelect && focusCleanup;
  }

  /**
   * Returns whether an exception or one of its causes is an {@link OutOfMemoryError}. At most 32 causes are
   * followed, because causes can form a circle.
   */
  static boolean containsOutOfMemory(Throwable throwable) {
    Throwable current = throwable;
    for (int depth = 0; current != null && depth < 32; depth++) {
      if (current instanceof OutOfMemoryError) return true;
      current = current.getCause();
    }
    return false;
  }

  /**
   * Shows the error dialog unless one is already open. Must be called on the JavaFX thread.
   *
   * @param logFile the crash log, or {@code null} if it couldn't be written
   * @param outOfMemory whether to explain how to give the editor more memory
   */
  private static void showCrashAlert(
      Thread thread,
      Throwable throwable,
      Path logFile,
      boolean outOfMemory
  ) {
    if (!SHOWING_ALERT.compareAndSet(false, true)) return;
    try {
      String pathLine = logFile != null
          ? "Crash log written to:\n" + logFile.toAbsolutePath()
          : "No crash log could be written.";
      EditorDialogs.error(
          null,
          outOfMemory ? "Editor memory exhausted" : "Unexpected editor error",
          outOfMemory
              ? "The editor exhausted its JVM memory on thread "
                  + (thread != null ? thread.getName() : "<unknown>") + "."
              : "The editor could not complete the last action.",
          throwable,
          pathLine,
          outOfMemory
              ? "Restart through Engine Hub and review Tools > JVM Memory Settings; enable an OOM heap dump if this repeats."
              : "Save any recoverable work in other windows before continuing.",
          outOfMemory
              ? "Use the crash log and diagnostics bundle to distinguish a retained-object leak from a legitimately undersized heap."
              : "Restart the editor if the UI behaves inconsistently after this error.");
    } catch (Exception ex) {
      log.error("Failed to show crash alert", ex);
    } finally {
      SHOWING_ALERT.set(false);
    }
  }

  /**
   * Returns the folder for crash logs: {@code Library/Logs/JVN} in the home folder on a Mac, otherwise
   * {@code .jvn/logs} there. Without a known home folder, it is in the current one.
   */
  private static Path defaultLogDirectory() {
    String home = System.getProperty("user.home", "").trim();
    if (home.isEmpty()) {
      return Path.of(".jvn", "logs");
    }
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("mac")) {
      return Path.of(home, "Library", "Logs", "JVN");
    }
    return Path.of(home, ".jvn", "logs");
  }

  /** Returns the message of an exception, or the name of its class if it has none. */
  private static String safeMessage(Throwable throwable) {
    if (throwable == null) return "Unknown error";
    String message = throwable.getMessage();
    return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message.trim();
  }
}
