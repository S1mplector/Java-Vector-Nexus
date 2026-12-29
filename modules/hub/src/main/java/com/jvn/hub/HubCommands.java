package com.jvn.hub;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Runs, finds and quotes command line programs for the Hub.
 *
 * <p>{@link EngineCheckout} uses it for Git, and {@link JvnHub} for short system checks and for preparing the
 * programs it starts. {@link #runLocalCommand} is meant for quick commands: it waits for the end, keeps only
 * the beginning of the output and gives no progress. Longer tasks such as Gradle builds are started by
 * {@link JvnHub} itself.
 *
 * <p>The class keeps no state.
 */
final class HubCommands {
  private HubCommands() {}

  /** Makes a child process use the installed Hub's own Java. Does nothing when the Hub runs from source. */
  static void configurePackagedJava(ProcessBuilder child) {
    if (System.getProperty("jpackage.app-path") == null) return;
    Path javaHome = Path.of(System.getProperty("java.home"));
    var environment = child.environment();
    environment.put("JAVA_HOME", javaHome.toString());
    environment.put("PATH", javaHome.resolve("bin") + java.io.File.pathSeparator + environment.getOrDefault("PATH", ""));
  }

  /**
   * Runs a command and waits for it, so don't call this on the Swing thread for anything that may be slow.
   * Error output is mixed into the normal output, and after about 4,000 characters further lines are read but
   * not kept.
   *
   * @param directory working folder of the command
   * @param command program and arguments, without quoting for a shell
   * @param timeoutSeconds how long to wait before the program is killed
   * @return the exit code and output; the code is -1 if the program didn't start, took too long or the thread
   *     was interrupted, and the output then says why
   */
  static CommandResult runLocalCommand(Path directory, List<String> command, long timeoutSeconds) {
    Process process;
    try {
      ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true);
      configurePackagedJava(builder);
      process = builder.start();
    } catch (IOException e) {
      return new CommandResult(-1, e.getMessage());
    }

    StringBuilder output = new StringBuilder();
    Thread reader = new Thread(() -> {
      try (BufferedReader br = new BufferedReader(
          new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = br.readLine()) != null) {
          if (output.length() < 4096) output.append(line).append('\n');
        }
      } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
        // Best-effort capture only.
      }
    }, "jvn-hub-command-output");
    reader.setDaemon(true);
    reader.start();

    try {
      boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
      if (!finished) {
        process.destroyForcibly();
        return new CommandResult(-1, "timed out");
      }
      reader.join(1000);
      return new CommandResult(process.exitValue(), output.toString());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      process.destroyForcibly();
      return new CommandResult(-1, "interrupted");
    }
  }

  /** Returns true if the program is found in the {@code PATH}, without running it. */
  static boolean commandExists(String command) {
    if (command == null || command.isBlank()) return false;
    String path = System.getenv("PATH");
    if (path == null || path.isBlank()) return false;
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    String[] dirs = path.split(java.io.File.pathSeparator);
    if (os.contains("win")) {
      String pathext = System.getenv("PATHEXT");
      String[] exts = pathext == null || pathext.isBlank()
          ? new String[] { ".exe", ".cmd", ".bat", "" }
          : pathext.toLowerCase(Locale.ROOT).split(";");
      for (String dir : dirs) {
        for (String ext : exts) {
          Path candidate = Paths.get(dir, command + ext);
          if (Files.isRegularFile(candidate) || Files.isExecutable(candidate)) return true;
        }
      }
      return false;
    }
    for (String dir : dirs) {
      Path candidate = Paths.get(dir, command);
      if (Files.isExecutable(candidate)) return true;
    }
    return false;
  }

  /** Joins a command for display. The result isn't safe to run in a shell. */
  static String quoteCommandForLog(List<String> command) {
    if (command == null || command.isEmpty()) return "";
    List<String> quoted = new ArrayList<>();
    for (String part : command) {
      if (part == null) continue;
      boolean needsQuotes = part.isBlank()
          || part.chars().anyMatch(Character::isWhitespace)
          || part.contains("\"");
      quoted.add(needsQuotes ? "\"" + part.replace("\"", "\\\"") + "\"" : part);
    }
    return String.join(" ", quoted);
  }

  /**
   * Splits arguments at blanks. Quotes keep blanks, and a backslash keeps the next character except in single quotes.
   */
  static List<String> splitExtraGradleArgs(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<String> out = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean inSingle = false;
    boolean inDouble = false;
    boolean escaping = false;
    for (int i = 0; i < raw.length(); i++) {
      char ch = raw.charAt(i);
      if (escaping) {
        current.append(ch);
        escaping = false;
        continue;
      }
      if (ch == '\\' && !inSingle) {
        escaping = true;
        continue;
      }
      if (ch == '\'' && !inDouble) {
        inSingle = !inSingle;
        continue;
      }
      if (ch == '"' && !inSingle) {
        inDouble = !inDouble;
        continue;
      }
      if (Character.isWhitespace(ch) && !inSingle && !inDouble) {
        if (current.length() > 0) {
          out.add(current.toString());
          current.setLength(0);
        }
        continue;
      }
      current.append(ch);
    }
    if (escaping) current.append('\\');
    if (current.length() > 0) out.add(current.toString());
    return out;
  }
}
