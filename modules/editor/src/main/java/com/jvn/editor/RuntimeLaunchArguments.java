package com.jvn.editor;

import com.jvn.editor.runtime.GradleRuntimeLauncher;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/** Builds the command line that starts a story project in the game player. */
final class RuntimeLaunchArguments {
  private RuntimeLaunchArguments() {}

  /**
   * Returns the player's options for a project. Settings that the manifest leaves blank are left out.
   *
   * @param script path of the script to start with, relative to the scripts folder, or {@code null} for the default
   * @param entryLabel label to play from, or {@code null} to start normally
   * @param perfHud whether to show the performance display
   */
  static List<String> of(File projectRoot, Properties manifest, String script, String entryLabel, boolean perfHud) {
    List<String> arguments = new ArrayList<>(List.of("--assets", projectRoot.getAbsolutePath()));
    add(arguments, "--script", script);
    if (entryLabel != null) arguments.add("--play-from=" + entryLabel);
    add(arguments, "--title", manifest.getProperty("name"));
    add(arguments, "--width", manifest.getProperty("width"));
    add(arguments, "--height", manifest.getProperty("height"));
    add(arguments, "--ui", manifest.getProperty("runtime.ui"));
    add(arguments, "--audio", manifest.getProperty("runtime.audio"));
    add(arguments, "--locale", manifest.getProperty("runtime.locale"));
    if (perfHud) arguments.add("--perf-hud");
    return arguments;
  }

  /** Returns the options in the form that a task needs: separate for an installed player, one {@code --args} for Gradle. */
  static String[] forTask(File workspace, String task, List<String> arguments) {
    if (GradleRuntimeLauncher.usesDesktop(workspace, task)) return arguments.toArray(String[]::new);
    return new String[] {
      "--args=" + arguments.stream().map(StartupSupport::quoteCliArg).collect(Collectors.joining(" "))
    };
  }

  private static void add(List<String> arguments, String option, String value) {
    if (value == null || value.isBlank()) return;
    arguments.add(option);
    arguments.add(value.trim());
  }
}
