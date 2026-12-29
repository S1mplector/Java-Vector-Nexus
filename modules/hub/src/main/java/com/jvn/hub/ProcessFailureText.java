package com.jvn.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Finds the line in a failed process's output that explains the failure to the user.
 *
 * <p>A failed Gradle build prints dozens of lines, and the last ones are usually general advice. {@link JvnHub}
 * keeps the end of the output with {@link #rememberProcessOutput} while a process runs. If it fails,
 * {@link #summarizeProcessFailure} picks one text for the status line: an explanation of a known JavaFX or
 * display problem, or else the last line that looks like an error.
 *
 * <p>This is guesswork by keywords in English text. The complete output is still in the Hub's log.
 */
final class ProcessFailureText {
  private ProcessFailureText() {}

  static final int PROCESS_OUTPUT_TAIL_LINES = 40;

  /** Keeps a line of output, dropping the oldest once {@link #PROCESS_OUTPUT_TAIL_LINES} are held. */
  static void rememberProcessOutput(List<String> recentOutput, String line) {
    if (recentOutput == null || line == null || line.isBlank()) return;
    while (recentOutput.size() >= PROCESS_OUTPUT_TAIL_LINES) {
      recentOutput.remove(0);
    }
    recentOutput.add(line.trim());
  }

  /**
   * Returns a known explanation, otherwise the last line that looks like an error, otherwise the fallback. Returns an
   * empty text if none of them helps.
   */
  static String summarizeProcessFailure(String outputPrefix, List<String> recentOutput, String fallback) {
    String combined = ((outputPrefix == null ? "" : outputPrefix) + "\n"
        + (recentOutput == null ? "" : String.join("\n", recentOutput))).strip();
    String friendly = friendlyProcessFailure(combined);
    if (!friendly.isBlank()) return friendly;

    List<String> candidates = new ArrayList<>();
    if (outputPrefix != null && !outputPrefix.isBlank()) {
      candidates.addAll(List.of(outputPrefix.split("\\R")));
    }
    if (recentOutput != null) candidates.addAll(recentOutput);

    for (int i = candidates.size() - 1; i >= 0; i--) {
      String line = candidates.get(i);
      if (isActionableFailureLine(line)) return HubText.compactMessage(line);
    }
    if (fallback != null && !fallback.isBlank() && !isProcessNoiseLine(fallback)) {
      return HubText.compactMessage(fallback);
    }
    return "";
  }

  /** Explains known JavaFX and display problems. Returns an empty text for others. */
  static String friendlyProcessFailure(String output) {
    if (output == null || output.isBlank()) return "";
    String lower = output.toLowerCase(Locale.ROOT);
    if (lower.contains("javafx runtime components are missing")) {
      return "JavaFX runtime components are missing from the launch classpath.";
    }
    if (lower.contains("unable to open display")) {
      return "JavaFX could not open a desktop display for this session.";
    }
    if (lower.contains("incompatible architecture") && lower.contains("javafx")) {
      return "JavaFX native libraries do not match this CPU architecture.";
    }
    if (lower.contains("glass gtk") || lower.contains("glassgtk") || lower.contains("libgtk")
        || (lower.contains("gtk") && lower.contains("javafx"))) {
      return "JavaFX GTK native support is missing or cannot load on this Linux desktop.";
    }
    if (lower.contains("x11") && (lower.contains("javafx") || lower.contains("glass"))) {
      return "JavaFX could not connect to the Linux X11 desktop session.";
    }
    if (lower.contains("graphics device initialization failed") || lower.contains("quantumrenderer")) {
      return "JavaFX graphics pipeline failed to initialize.";
    }
    if (lower.contains("no toolkit found")) {
      return "JavaFX toolkit native runtime was not available.";
    }
    return "";
  }

  /** Returns true if the line looks like an error and isn't one of Gradle's usual messages. */
  static boolean isActionableFailureLine(String line) {
    if (line == null || line.isBlank() || isProcessNoiseLine(line)) return false;
    String lower = line.toLowerCase(Locale.ROOT);
    return lower.contains("exception")
        || lower.contains("caused by:")
        || lower.contains("error")
        || lower.contains("failed")
        || lower.contains("could not")
        || lower.contains("unable to")
        || lower.contains("unsupportedclassversion")
        || lower.contains("java.lang.")
        || lower.contains("com.sun.glass")
        || lower.contains("graphics device initialization");
  }

  /** Returns true for blank lines and for Gradle messages that explain nothing. */
  static boolean isProcessNoiseLine(String line) {
    if (line == null) return true;
    String lower = line.trim().toLowerCase(Locale.ROOT);
    return lower.isBlank()
        || lower.startsWith("> task ")
        || lower.startsWith("reusing configuration cache")
        || lower.startsWith("configuration cache entry")
        || lower.startsWith("calculating task graph")
        || lower.startsWith("build failed")
        || lower.startsWith("build successful")
        || lower.startsWith("deprecated gradle features were used");
  }
}
