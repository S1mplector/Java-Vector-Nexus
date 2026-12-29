package com.jvn.editor.runtime;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Builds and starts the commands that run a game from the editor or the launcher.
 *
 * <p>There are two ways. Usually, Gradle runs a task of the workspace, which compiles the engine first if
 * necessary. If the editor belongs to an installed engine, the player is started directly with Java and needs
 * no Gradle. {@link #usesDesktop} decides.
 */
public final class GradleRuntimeLauncher {
  private GradleRuntimeLauncher() {}

  /**
   * Starts a task without recording the run for the inspector. See
   * {@link #start(File, File, String, String[], RuntimeGradleOptions, Path)}.
   */
  public static Process start(
      File runRoot,
      @Nullable File gradleWrapper,
      String task,
      String @Nullable [] taskArguments,
      @Nullable RuntimeGradleOptions requestedOptions) throws IOException {
    return start(runRoot, gradleWrapper, task, taskArguments, requestedOptions, null);
  }

  /**
   * Starts a task in a new process and returns at once. Errors of the process are part of its normal output.
   * The caller must read the output, since the process stops when nobody takes it.
   *
   * @param runRoot folder in which the command runs, usually the workspace
   * @param gradleWrapper Gradle wrapper; if it is {@code null} or missing, the installed {@code gradle} is used
   * @param task Gradle task, such as {@code :runtime:run}
   * @param taskArguments further arguments, see {@link com.jvn.editor.runtime.GradleRuntimeLauncher#command}
   * @param requestedOptions Gradle settings; {@code null} means the fast ones
   * @param inspectorSession folder through which the game and the run console exchange measurements and
   *     requests, passed on in an environment variable, or {@code null} for none
   * @throws IOException if the process can't be started
   * @throws IllegalStateException if files of the installed player are missing
   */
  public static Process start(File runRoot, @Nullable File gradleWrapper, String task,
      String @Nullable [] taskArguments, @Nullable RuntimeGradleOptions requestedOptions,
      @Nullable Path inspectorSession) throws IOException {
    RuntimeGradleOptions options =
        requestedOptions == null ? RuntimeGradleOptions.fastDefaults() : requestedOptions;
    boolean bundled = usesDesktop(runRoot, task);
    Path gradleHome = gradleHome(runRoot, options);
    if (!bundled) Files.createDirectories(gradleHome);

    ProcessBuilder builder =
        new ProcessBuilder(command(runRoot, gradleWrapper, task, taskArguments, options));
    builder.directory(runRoot);
    builder.redirectErrorStream(true);
    if (!bundled) builder.environment().put("GRADLE_USER_HOME", gradleHome.toAbsolutePath().toString());
    if (inspectorSession != null) builder.environment().put(
        com.jvn.core.diagnostics.RunTelemetry.SESSION_ENV, inspectorSession.toString());
    else builder.environment().remove(com.jvn.core.diagnostics.RunTelemetry.SESSION_ENV);
    return builder.start();
  }

  // Only use the installed engine selected by the Hub. Never run a project's own argfile.
  /**
   * Returns whether a task is run by the installed player instead of Gradle. This is only the case for
   * {@code :runtime:run} in the engine folder that Engine Hub has passed in the system property
   * {@code jvn.desktop.root}. Files that a project brings along are never run this way.
   */
  public static boolean usesDesktop(File root, String task) {
    String installed = System.getProperty("jvn.desktop.root", "");
    return ":runtime:run".equals(task) && !installed.isBlank()
        && root.toPath().toAbsolutePath().normalize().equals(Path.of(installed).toAbsolutePath().normalize());
  }

  /**
   * Returns the command that starts the installed player: the Java of this program, the user's Java options
   * from Engine Hub, the graphics settings of this program, and the game's own options.
   *
   * @param root folder of the installed engine
   * @param args options for the game; may be {@code null}
   * @throws IllegalStateException if files of the player are missing
   */
  private static List<String> desktopCommand(File root, String[] args) {
    if (!new File(root, ".jvn-desktop/runtime.args").isFile()) {
      throw new IllegalStateException("Runtime files are missing. Restart Engine Hub to restore them.");
    }
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin",
        File.separatorChar == '\\' ? "java.exe" : "java").toString());
    String preferences = System.getenv("JVN_APP_JAVA_OPTS_FILE");
    if (preferences != null && Files.isRegularFile(Path.of(preferences))) {
      try {
        Files.readAllLines(Path.of(preferences)).stream().map(String::trim)
            .filter(value -> !value.isEmpty()).forEach(command::add);
      } catch (IOException error) {
        throw new java.io.UncheckedIOException("Cannot read JVM preferences", error);
      }
    }
    for (String key : List.of("jvn.graphics.mode", "prism.order")) {
      String value = System.getProperty(key);
      if (value != null) command.add("-D" + key + "=" + value);
    }
    command.add("@.jvn-desktop/runtime.args");
    command.add("com.jvn.runtime.JvnApp");
    if (args != null) java.util.Collections.addAll(command, args);
    return List.copyOf(command);
  }

  /**
   * Returns the command that {@link #start} would run, without starting it.
   *
   * @param runRoot folder in which the command runs
   * @param gradleWrapper Gradle wrapper; if it is {@code null} or missing, the installed {@code gradle} is used
   * @param task Gradle task; may be {@code null} or blank for none
   * @param taskArguments further arguments. Blank ones are left out for Gradle. May be {@code null}.
   * @param requestedOptions Gradle settings; {@code null} means the fast ones. The installed player ignores
   *     them.
   * @return the program and its arguments, unmodifiable
   */
  public static List<String> command(
      File runRoot,
      @Nullable File gradleWrapper,
      String task,
      String @Nullable [] taskArguments,
      @Nullable RuntimeGradleOptions requestedOptions) {
    RuntimeGradleOptions options =
        requestedOptions == null ? RuntimeGradleOptions.fastDefaults() : requestedOptions;
    Path gradleHome = gradleHome(runRoot, options);
    if (usesDesktop(runRoot, task)) return desktopCommand(runRoot, taskArguments);
    ArrayList<String> command = new ArrayList<>();
    command.add(
        gradleWrapper != null && gradleWrapper.isFile()
            ? gradleWrapper.getAbsolutePath()
            : "gradle");
    command.add("--console=plain");
    command.add("--gradle-user-home");
    command.add(gradleHome.toAbsolutePath().toString());
    command.addAll(options.performanceArguments());
    command.add("-Dorg.gradle.vfs.watch=false");
    if (task != null && !task.isBlank()) command.add(task.trim());
    if (taskArguments != null) {
      for (String argument : taskArguments) {
        if (argument != null && !argument.isBlank()) command.add(argument);
      }
    }
    return List.copyOf(command);
  }

  /**
   * Returns the folder in which Gradle keeps downloads and caches: the user's own if the options share it,
   * otherwise one in {@code runRoot}.
   *
   * @param runRoot folder in which the command runs; {@code null} means the current one
   * @param requestedOptions Gradle settings; {@code null} means the fast ones
   */
  public static Path gradleHome(
      @Nullable File runRoot, @Nullable RuntimeGradleOptions requestedOptions) {
    RuntimeGradleOptions options =
        requestedOptions == null ? RuntimeGradleOptions.fastDefaults() : requestedOptions;
    if (options.sharedDependencyCache()) {
      return RuntimeGradleOptionsStore.sharedGradleHome();
    }
    File safeRoot =
        runRoot == null ? new File(System.getProperty("user.dir", ".")) : runRoot;
    return safeRoot.toPath().resolve(".jvn-gradle-user-home");
  }
}
