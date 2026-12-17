package com.jvn.editor.runtime;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Builds and starts runtime Gradle commands consistently for the editor and launcher. */
public final class GradleRuntimeLauncher {
  private GradleRuntimeLauncher() {}

  public static Process start(
      File runRoot,
      @Nullable File gradleWrapper,
      String task,
      String @Nullable [] taskArguments,
      @Nullable RuntimeGradleOptions requestedOptions) throws IOException {
    return start(runRoot, gradleWrapper, task, taskArguments, requestedOptions, null);
  }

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
  public static boolean usesDesktop(File root, String task) {
    String installed = System.getProperty("jvn.desktop.root", "");
    return ":runtime:run".equals(task) && !installed.isBlank()
        && root.toPath().toAbsolutePath().normalize().equals(Path.of(installed).toAbsolutePath().normalize());
  }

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
