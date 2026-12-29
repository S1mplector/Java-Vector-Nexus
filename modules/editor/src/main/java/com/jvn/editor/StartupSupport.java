package com.jvn.editor;

import com.jvn.editor.ui.StartupSplashOverlay;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Properties;
import javafx.application.Platform;

/**
 * Helpers shared by the startup of the editor and of the launcher: finding the workspace, reading the Gradle
 * version, and messages for the splash screen.
 */
public final class StartupSupport {
  private static final DateTimeFormatter STARTUP_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

  private StartupSupport() {}

  /**
   * Reads the Gradle version of a workspace from the download address in its wrapper settings.
   *
   * @param wrapperProps the file {@code gradle-wrapper.properties}
   * @return the version, such as {@code 8.10}, or {@code unknown} if the file can't be read or names no version
   */
  public static String readGradleWrapperVersion(Path wrapperProps) {
    Properties props = new Properties();
    try (InputStream in = Files.newInputStream(wrapperProps)) {
      props.load(in);
      String distributionUrl = props.getProperty("distributionUrl", "");
      int gradleIndex = distributionUrl.indexOf("gradle-");
      int zipIndex = distributionUrl.indexOf(".zip");
      if (gradleIndex < 0 || zipIndex <= gradleIndex) return "unknown";
      String version = distributionUrl.substring(gradleIndex + "gradle-".length(), zipIndex);
      if (version.endsWith("-bin")) version = version.substring(0, version.length() - 4);
      if (version.endsWith("-all")) version = version.substring(0, version.length() - 4);
      return version;
    } catch (Exception ignore) {
      return "unknown";
    }
  }

  /**
   * Turns the path of a start script from a project's manifest into the form that the player expects: relative
   * to the scripts folder and with forward slashes. A blank or missing path gives {@code null}, which means the
   * player's default.
   */
  static String normalizeRuntimeScriptPath(String entryVns) {
    if (entryVns == null || entryVns.isBlank()) return null;
    String script = entryVns.trim().replace('\\', '/');
    if (script.startsWith("./")) script = script.substring(2);
    if (script.startsWith("game/scripts/")) script = script.substring("game/scripts/".length());
    if (script.startsWith("scripts/")) script = script.substring("scripts/".length());
    return script.isBlank() ? null : script;
  }

  /** Returns the JVN workspace that contains the current folder, or {@code null}. */
  static File resolveWorkspaceRoot() {
    File fromCwd = findGradleRoot(new File(System.getProperty("user.dir", ".")));
    return fromCwd != null ? fromCwd : findGradleRoot(new File("."));
  }

  /** Returns the folder itself or its nearest parent with a Gradle wrapper and settings file, or {@code null}. */
  static File findGradleRoot(File start) {
    for (File folder = start; folder != null; folder = folder.getParentFile()) {
      boolean wrapper = new File(folder, "gradlew").exists() || new File(folder, "gradlew.bat").exists();
      boolean settings =
          new File(folder, "settings.gradle.kts").exists() || new File(folder, "settings.gradle").exists();
      if (wrapper && settings) return folder;
    }
    return null;
  }

  /**
   * Shows on the splash screen why the startup checks failed, with buttons to retry and to quit.
   *
   * @param failure the error, or {@code null} if it is unknown
   * @param fallbackSummary headline for an error that isn't a {@link StartupFailure}
   */
  static void showStartupFailure(
      StartupSplashOverlay splash, Throwable failure, String fallbackSummary, Runnable retry) {
    StartupFailure shown = failure instanceof StartupFailure known
        ? known
        : new StartupFailure(fallbackSummary, StartupHealthCheckTask.safeMessage(failure), failure);
    splash.appendLog(startupLogLine("ERROR", "Preflight", shown.summary()));
    if (!shown.detail().isBlank()) splash.appendLog(startupLogLine("ERROR", "Preflight", shown.detail()));
    splash.showFailure(shown.summary(), shown.detail(), retry, Platform::exit);
  }

  /**
   * Puts a value in single quotes if it is empty or contains a space, so that Gradle doesn't split it. Quotes
   * within the value aren't escaped. {@code null} counts as empty.
   */
  static String quoteCliArg(String raw) {
    String value = raw == null ? "" : raw;
    if (value.isEmpty() || value.contains(" ")) {
      return "'" + value + "'";
    }
    return value;
  }

  /**
   * Returns a line for the log on the splash screen, with the current time.
   *
   * @param level kind of message; {@code null} means {@code INFO}
   * @param category part of the startup it belongs to; {@code null} means {@code Startup}
   * @param detail the message; may be {@code null}
   */
  static String startupLogLine(String level, String category, String detail) {
    String time = LocalTime.now().format(STARTUP_TIME_FORMAT);
    String lv = level == null ? "INFO" : level.trim().toUpperCase(Locale.ROOT);
    String cat = category == null ? "Startup" : category.trim();
    String msg = detail == null ? "" : detail.trim();
    return "[" + time + "] [" + lv + "] " + cat + " - " + msg;
  }
}
