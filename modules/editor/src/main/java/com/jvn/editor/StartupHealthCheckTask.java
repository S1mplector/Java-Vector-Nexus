package com.jvn.editor;

import static com.jvn.editor.StartupSupport.readGradleWrapperVersion;
import static com.jvn.editor.StartupSupport.startupLogLine;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import javax.tools.ToolProvider;

import com.jvn.editor.ui.EditorWorkspaceHubView;
import com.jvn.editor.ui.StartupSplashOverlay;

import javafx.concurrent.Task;

/** Checks the workspace, JDK, Gradle, Git and storage while the splash screen is shown. */
final class StartupHealthCheckTask extends Task<Void> {

  private static final boolean STRICT_STARTUP_GRADLE_CHECK =
      Boolean.getBoolean("jvn.editor.strictStartupGradleCheck");
  private static final Pattern STARTUP_PROCESS_NOISE = Pattern.compile(
      "^(> Task |> Configure |BUILD SUCCESSFUL|Deprecated Gradle|\\d+ actionable|To honour the JVM|Daemon will be stopped|\\s*$)");
  private static final int STARTUP_COMMAND_TAIL_LINES = 14;

  private final StartupSplashOverlay splash;
  private final Supplier<File> workspaceRoot;
  private final Supplier<File> selectedProject;
  private final Consumer<List<EditorWorkspaceHubView.SetupIssue>> onIssues;

  /** {@code onIssues} receives the setup problems on the checking thread, once every check has run. */
  StartupHealthCheckTask(StartupSplashOverlay splash, Supplier<File> workspaceRoot, Supplier<File> selectedProject,
                         Consumer<List<EditorWorkspaceHubView.SetupIssue>> onIssues) {
    this.splash = splash;
    this.workspaceRoot = workspaceRoot;
    this.selectedProject = selectedProject;
    this.onIssues = onIssues;
  }

  @Override
  protected Void call() {
    final int totalChecks = 12;
    int step = 0;
    List<EditorWorkspaceHubView.SetupIssue> setupIssues = new ArrayList<>();
    updateProgress(0, totalChecks);

    StartupSplashOverlay.reportToHub("Locating the engine workspace");
    File workspace = workspaceRoot.get();
    if (workspace == null || !workspace.isDirectory()) {
      throw new StartupFailure(
          "Workspace root not found",
          "Launch the editor from the JVN repository root so Gradle and smoke tests can run.");
    }
    logSplash(splash, "OK", "Workspace", workspace.getAbsolutePath());
    updateMessage("Workspace root resolved");
    updateProgress(++step, totalChecks);

    Path stateDir = workspace.toPath().resolve(".jvn");
    StartupSplashOverlay.reportToHub("Checking access to the workspace state directory");
    ensureWritableStateDir(stateDir);
    logSplash(splash, "OK", "State", "Writable state path: " + stateDir.toAbsolutePath());
    updateMessage("State directory writable");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking the JDK compiler and runtime version");
    int requiredJava = readRequiredJavaVersion(workspace.toPath());
    int runtimeJava = parseJavaMajor(System.getProperty("java.version", "unknown"));
    if (requiredJava > 0 && runtimeJava > 0 && runtimeJava < requiredJava) {
      setupIssues.add(new EditorWorkspaceHubView.SetupIssue(
          "error",
          "JDK version mismatch",
          "Running Java " + runtimeJava + " but Gradle toolchain requires Java " + requiredJava + ".",
          "Launch JVN with JDK " + requiredJava + "+ or set JAVA_HOME to a compatible JDK before opening the editor."));
      logSplash(splash, "WARN", "Runtime",
          "Running Java " + runtimeJava + " but Gradle toolchain requires Java " + requiredJava + ".");
    }
    if (ToolProvider.getSystemJavaCompiler() == null) {
      setupIssues.add(new EditorWorkspaceHubView.SetupIssue(
          "error",
          "Full JDK not detected",
          "The editor is running without javac. Java source tools and Gradle checks may fail.",
          "Install JDK 21 and launch JVN with JAVA_HOME pointing at that JDK."));
      logSplash(splash, "WARN", "Runtime", "javac is not available in this Java runtime.");
    }
    logSplash(splash, "OK", "Runtime",
        "Java " + System.getProperty("java.version", "unknown")
            + " at " + System.getProperty("java.home", "<unknown>"));
    updateMessage("JDK toolchain verified");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Reading the JavaFX runtime version");
    String fxVersion = System.getProperty("javafx.version", "unknown");
    logSplash(splash, "OK", "Runtime", "JavaFX " + fxVersion);
    updateMessage("JavaFX runtime verified");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Finding the Gradle wrapper and its configuration");
    Path gradlew = workspace.toPath().resolve(isWindowsOs() ? "gradlew.bat" : "gradlew");
    Path wrapperProps = workspace.toPath().resolve("gradle/wrapper/gradle-wrapper.properties");
    if (!Files.isRegularFile(gradlew) || !Files.isRegularFile(wrapperProps)) {
      setupIssues.add(new EditorWorkspaceHubView.SetupIssue(
          "error",
          "Gradle wrapper is missing",
          "The workspace is missing gradlew or gradle/wrapper/gradle-wrapper.properties.",
          "Restore the Gradle wrapper files before running builds from the editor."));
      logSplash(splash, "WARN", "Gradle", "Gradle wrapper files are missing.");
    } else if (!isWindowsOs() && !Files.isExecutable(gradlew)) {
      setupIssues.add(new EditorWorkspaceHubView.SetupIssue(
          "warn",
          "Gradle wrapper is not executable",
          gradlew.toAbsolutePath() + " exists but is not executable.",
          "Run: chmod +x gradlew"));
      logSplash(splash, "WARN", "Gradle", "Wrapper is not executable: " + gradlew.toAbsolutePath());
    } else {
      logSplash(splash, "OK", "Gradle", "Wrapper ready (Gradle " + readGradleWrapperVersion(wrapperProps) + ")");
    }
    updateMessage("Gradle wrapper located");
    updateProgress(++step, totalChecks);

    if (STRICT_STARTUP_GRADLE_CHECK) {
      updateMessage("Checking Gradle environment");
      StartupSplashOverlay.reportToHub("Running the Gradle wrapper version check");
      runStartupProcess(
          workspace,
          splash,
          "Gradle",
          List.of(resolveGradleCommand(workspace), "--version"),
          "Gradle wrapper check failed",
          "Fix the Gradle wrapper or local JDK configuration, then retry.");
    } else {
      logSplash(splash, "INFO", "Gradle",
          "Wrapper process check skipped; set -Djvn.editor.strictStartupGradleCheck=true to enable it.");
      updateMessage("Gradle wrapper process check skipped");
    }
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking Git and its user configuration");
    collectGitSetupIssues(workspace, splash, setupIssues);
    updateMessage("Git setup checked");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking the GitHub CLI connection");
    collectGitHubSetupIssues(workspace, splash, setupIssues);
    updateMessage("GitHub setup checked");
    updateProgress(++step, totalChecks);

    updateMessage("Checking available resources...");
    logSplash(splash, "INFO", "Tests", "Full repository test suite not run during splash launch.");
    updateMessage("Checking storage and memory...");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking available workspace storage");
    File diskRoot = workspace;
    long usableBytes = diskRoot.getUsableSpace();
    double freeGb = usableBytes / (1024.0 * 1024.0 * 1024.0);
    boolean diskOk = usableBytes >= 512L * 1024L * 1024L;
    logSplash(splash, diskOk ? "OK" : "WARN", "Storage",
        String.format(Locale.ROOT, "Free disk %.2f GB at %s", freeGb, diskRoot.getAbsolutePath()));
    updateMessage("Storage check complete");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking available Java heap");
    long maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
    boolean heapOk = maxHeapMb >= 768L;
    logSplash(splash, heapOk ? "OK" : "WARN", "Memory", "Max heap " + maxHeapMb + " MB");
    updateMessage("Memory check complete");
    updateProgress(++step, totalChecks);

    StartupSplashOverlay.reportToHub("Checking the selected project directory");
    File projectRoot = selectedProject.get();
    boolean projectOk = projectRoot == null || projectRoot.isDirectory();
    logSplash(splash, projectOk ? "OK" : "WARN", "Project",
        projectRoot == null
            ? "No project selected yet"
            : (projectOk ? projectRoot.getAbsolutePath() : "Missing project path: " + projectRoot.getAbsolutePath()));
    updateMessage("Startup health checks complete");
    updateProgress(++step, totalChecks);

    logSplash(splash, "INFO", "Bootstrap", "Health checks complete");
    onIssues.accept(EditorWorkspaceHubView.SetupIssue.copyOf(setupIssues));
    return null;
  }

  /** Adds a line to the splash screen's log, if there is a splash screen. */
  private static void logSplash(StartupSplashOverlay splash, String level, String category, String detail) {
    if (splash == null) return;
    splash.appendLog(startupLogLine(level, category, detail));
  }

  /** Adds an issue if Git can't be run or has no global user name and email. */
  private void collectGitSetupIssues(File workspace,
                                     StartupSplashOverlay splash,
                                     List<EditorWorkspaceHubView.SetupIssue> issues) {
    QuickCommandResult gitVersion = runQuickCommand(workspace, List.of("git", "--version"), 1_000L);
    if (!gitVersion.success()) {
      issues.add(new EditorWorkspaceHubView.SetupIssue(
          "warn",
          "Git command not available",
          "Git was not found from the editor process. Version Control and update workflows may fail.",
          "Install Git or launch the editor from an environment where git is on PATH."));
      logSplash(splash, "WARN", "Git", "git --version failed: " + gitVersion.summary());
      return;
    }
    logSplash(splash, "OK", "Git", gitVersion.summary());

    QuickCommandResult name = runQuickCommand(workspace, List.of("git", "config", "--global", "--get", "user.name"), 800L);
    QuickCommandResult email = runQuickCommand(workspace, List.of("git", "config", "--global", "--get", "user.email"), 800L);
    boolean missingName = !name.success() || name.output().isBlank();
    boolean missingEmail = !email.success() || email.output().isBlank();
    if (missingName || missingEmail) {
      issues.add(new EditorWorkspaceHubView.SetupIssue(
          "warn",
          "Git identity is incomplete",
          "Commits need a global user.name and user.email. Current name: "
              + (missingName ? "(missing)" : name.output())
              + ", email: " + (missingEmail ? "(missing)" : email.output()) + ".",
          "Run: git config --global user.name \"Your Name\" && git config --global user.email \"you@example.com\""));
      logSplash(splash, "WARN", "Git", "Global Git identity incomplete.");
    } else {
      logSplash(splash, "OK", "Git", "Global identity: " + name.output() + " <" + email.output() + ">");
    }
  }

  /** Adds an issue if the GitHub CLI is missing or not signed in. */
  private void collectGitHubSetupIssues(File workspace,
                                        StartupSplashOverlay splash,
                                        List<EditorWorkspaceHubView.SetupIssue> issues) {
    QuickCommandResult ghVersion = runQuickCommand(workspace, List.of("gh", "--version"), 1_000L);
    if (!ghVersion.success()) {
      issues.add(new EditorWorkspaceHubView.SetupIssue(
          "info",
          "GitHub CLI is not available",
          "GitHub auth, PR helpers, and repository publishing need the gh command.",
          "Install GitHub CLI, then run: gh auth login"));
      logSplash(splash, "INFO", "GitHub", "gh command not found or not runnable.");
      return;
    }

    QuickCommandResult auth = runQuickCommand(workspace, List.of("gh", "auth", "status"), 1_500L);
    if (!auth.success()) {
      issues.add(new EditorWorkspaceHubView.SetupIssue(
          "warn",
          "GitHub CLI is not authenticated",
          "gh is installed but no authenticated GitHub session was detected.",
          "Run: gh auth login"));
      logSplash(splash, "WARN", "GitHub", "gh auth status failed: " + auth.summary());
    } else {
      logSplash(splash, "OK", "GitHub", "gh auth status is ready.");
    }
  }

  /**
   * Runs a command and waits for at most {@code timeoutMs}, but no less than 250 ms. Failures to start and timeouts are
   * returned with exit code -1, not thrown.
   */
  private QuickCommandResult runQuickCommand(File workspace, List<String> command, long timeoutMs) {
    if (command == null || command.isEmpty()) {
      return new QuickCommandResult(-1, "No command");
    }
    try {
      ProcessBuilder pb = new ProcessBuilder(command);
      if (workspace != null && workspace.isDirectory()) pb.directory(workspace);
      pb.redirectErrorStream(true);
      Process process = pb.start();
      boolean finished = process.waitFor(Math.max(250L, timeoutMs), TimeUnit.MILLISECONDS);
      if (!finished) {
        process.destroyForcibly();
        return new QuickCommandResult(-1, "Timed out");
      }
      String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
      return new QuickCommandResult(process.exitValue(), output);
    } catch (Exception ex) {
      return new QuickCommandResult(-1, safeMessage(ex));
    }
  }

  /** Returns an error's message, or its class name if it has none. */
  static String safeMessage(Throwable throwable) {
    if (throwable == null) return "Unknown startup error";
    String message = throwable.getMessage();
    if (message == null || message.isBlank()) return throwable.getClass().getSimpleName();
    return message.trim();
  }

  /** Creates the folder and writes a test file to it. Throws {@link StartupFailure} if that fails. */
  private static void ensureWritableStateDir(Path stateDir) {
    try {
      Files.createDirectories(stateDir);
      Path probe = stateDir.resolve(".startup-health-probe");
      Files.writeString(probe, "ok-" + System.nanoTime());
      Files.deleteIfExists(probe);
    } catch (Exception ex) {
      throw new StartupFailure(
          "State directory is not writable",
          "Unable to write under " + stateDir.toAbsolutePath() + ": " + safeMessage(ex),
          ex);
    }
  }

  /** Returns {@code javaVersion} from {@code gradle.properties}, or -1 if it is missing or not a number. */
  static int readRequiredJavaVersion(Path root) {
    String raw = readGradleProperty(root, "javaVersion");
    if (raw == null || raw.isBlank()) return -1;
    try {
      return Integer.parseInt(raw.trim());
    } catch (Exception ignore) {
      return -1;
    }
  }

  /** Returns a value from {@code gradle.properties}, or null if it or the file can't be read. */
  private static String readGradleProperty(Path root, String key) {
    if (root == null || key == null || key.isBlank()) return null;
    Path propsPath = root.resolve("gradle.properties");
    if (!Files.isRegularFile(propsPath)) return null;
    Properties props = new Properties();
    try (InputStream in = Files.newInputStream(propsPath)) {
      props.load(in);
      return props.getProperty(key);
    } catch (Exception ignore) {
      return null;
    }
  }

  /** Returns the major version, such as 21 for {@code 21.0.4} and 8 for {@code 1.8.0}, or -1. */
  static int parseJavaMajor(String raw) {
    if (raw == null || raw.isBlank()) return -1;
    String trimmed = raw.trim();
    if (trimmed.startsWith("1.")) {
      trimmed = trimmed.substring(2);
    }
    int dot = trimmed.indexOf('.');
    int dash = trimmed.indexOf('-');
    int end = trimmed.length();
    if (dot >= 0) end = Math.min(end, dot);
    if (dash >= 0) end = Math.min(end, dash);
    try {
      return Integer.parseInt(trimmed.substring(0, end));
    } catch (Exception ex) {
      return -1;
    }
  }

  /** Returns true on Windows, where the Gradle wrapper is a batch file. */
  private static boolean isWindowsOs() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
  }

  private record QuickCommandResult(int exitCode, String output) {
    /** Returns true if the command ended with exit code 0. */
    boolean success() {
      return exitCode == 0;
    }

    /** Returns the output without surrounding blank space, never null. */
    public String output() {
      return output == null ? "" : output.strip();
    }

    /** Returns the first line of the output, or the exit code if there is none. */
    String summary() {
      String text = output();
      if (text.isBlank()) return "exit " + exitCode;
      String firstLine = text.split("\\R", 2)[0].trim();
      return firstLine.isBlank() ? "exit " + exitCode : firstLine;
    }
  }

  /** Returns the workspace's Gradle wrapper, or {@code gradle} if it has none. */
  private static String resolveGradleCommand(File workspace) {
    File gradlew = new File(workspace, isWindowsOs() ? "gradlew.bat" : "gradlew");
    if (gradlew.isFile()) {
      return gradlew.getAbsolutePath();
    }
    return "gradle";
  }

  /**
   * Runs a command to its end and logs its output. Throws {@link StartupFailure} with the last lines of the output if
   * it can't be run or fails.
   */
  private void runStartupProcess(File workspace,
                                 StartupSplashOverlay splash,
                                 String category,
                                 List<String> command,
                                 String failureSummary,
                                 String failureDetail) {
    logSplash(splash, "INFO", category, "Running: " + String.join(" ", command));
    Deque<String> tail = new ArrayDeque<>();
    try {
      ProcessBuilder pb = new ProcessBuilder(command);
      pb.directory(workspace);
      pb.redirectErrorStream(true);
      if (workspace != null) {
        File gradleUserHome = new File(workspace, ".jvn-gradle-user-home");
        pb.environment().put("GRADLE_USER_HOME", gradleUserHome.getAbsolutePath());
      }
      String runtimeJavaHome = System.getProperty("java.home", "").trim();
      if (!runtimeJavaHome.isEmpty()) {
        pb.environment().put("JAVA_HOME", runtimeJavaHome);
      }
      Process process = pb.start();
      try (BufferedReader reader =
               new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          String trimmed = line == null ? "" : line.trim();
          if (trimmed.isBlank()) continue;
          rememberStartupTail(tail, trimmed);
          if (STARTUP_PROCESS_NOISE.matcher(trimmed).matches()) continue;
          logSplash(splash, classifyStartupLine(trimmed), category, trimmed);
        }
      }
      int exitCode = process.waitFor();
      if (exitCode != 0) {
        String detail = failureDetail;
        if (!tail.isEmpty()) {
          detail = (detail == null ? "" : detail + " ")
              + "Recent output: " + String.join(" | ", tail);
        }
        throw new StartupFailure(failureSummary, detail == null ? "Command failed." : detail.trim());
      }
    } catch (StartupFailure ex) {
      throw ex;
    } catch (Exception ex) {
      String detail = (failureDetail == null ? "" : failureDetail + " ")
          + safeMessage(ex);
      throw new StartupFailure(failureSummary, detail.trim(), ex);
    }
  }

  /** Keeps a line of output, dropping the oldest once {@link #STARTUP_COMMAND_TAIL_LINES} are held. */
  private static void rememberStartupTail(Deque<String> tail, String line) {
    if (line == null || line.isBlank()) return;
    while (tail.size() >= STARTUP_COMMAND_TAIL_LINES) {
      tail.removeFirst();
    }
    tail.addLast(line.trim());
  }

  /** Returns the log level that a line's wording suggests: ERROR, WARN or INFO. */
  static String classifyStartupLine(String line) {
    String normalized = line == null ? "" : line.toLowerCase(Locale.ROOT);
    if (normalized.contains("error") || normalized.contains("failed") || normalized.contains("exception")) {
      return "ERROR";
    }
    if (normalized.contains("warn") || normalized.contains("deprecated")) {
      return "WARN";
    }
    return "INFO";
  }
}
