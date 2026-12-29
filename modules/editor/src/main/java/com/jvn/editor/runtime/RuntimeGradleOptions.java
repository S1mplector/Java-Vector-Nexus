package com.jvn.editor.runtime;

import java.util.List;

/**
 * Gradle settings for starting a game from the editor. The user can choose them in the run console.
 *
 * <p>The fast defaults start a game quickly when it is run again and again: Gradle stays in memory, results are
 * reused, and only a few workers run at once so that the editor stays responsive. The compatible settings avoid
 * most of this, for cases in which a cache or a Gradle that keeps running causes trouble.
 *
 * @param reuseDaemon whether Gradle keeps running after a task, for the next one
 * @param buildCache whether results of earlier builds are reused
 * @param configurationCache whether the evaluated build scripts are reused
 * @param parallelExecution whether independent modules are built at the same time
 * @param sharedDependencyCache whether downloads are kept in the user's Gradle folder instead of the project
 * @param maxWorkers most tasks that run at the same time, at most 32. 0 or less lets Gradle decide and becomes
 *     {@link #AUTOMATIC_WORKERS}.
 */
public record RuntimeGradleOptions(
    boolean reuseDaemon,
    boolean buildCache,
    boolean configurationCache,
    boolean parallelExecution,
    boolean sharedDependencyCache,
    int maxWorkers) {

  /** Number of workers that means that Gradle decides. */
  public static final int AUTOMATIC_WORKERS = 0;
  /** Number of workers of the fast settings. */
  public static final int DEFAULT_MAX_WORKERS = 2;

  /** Limits the number of workers to its range. */
  public RuntimeGradleOptions {
    maxWorkers = normalizeWorkers(maxWorkers);
  }

  /** Returns the settings for starting games quickly, which are used unless the user chooses others. */
  public static RuntimeGradleOptions fastDefaults() {
    return new RuntimeGradleOptions(true, true, true, true, true, DEFAULT_MAX_WORKERS);
  }

  /** Returns the settings that depend least on earlier runs. Only the build cache stays on. */
  public static RuntimeGradleOptions compatibilityDefaults() {
    return new RuntimeGradleOptions(false, true, false, false, false, AUTOMATIC_WORKERS);
  }

  /** Returns a copy that lets Gradle keep running or not. */
  public RuntimeGradleOptions withReuseDaemon(boolean value) {
    return new RuntimeGradleOptions(
        value, buildCache, configurationCache, parallelExecution, sharedDependencyCache, maxWorkers);
  }

  /** Returns a copy with the build cache on or off. */
  public RuntimeGradleOptions withBuildCache(boolean value) {
    return new RuntimeGradleOptions(
        reuseDaemon, value, configurationCache, parallelExecution, sharedDependencyCache, maxWorkers);
  }

  /** Returns a copy with the configuration cache on or off. */
  public RuntimeGradleOptions withConfigurationCache(boolean value) {
    return new RuntimeGradleOptions(
        reuseDaemon, buildCache, value, parallelExecution, sharedDependencyCache, maxWorkers);
  }

  /** Returns a copy with parallel building on or off. */
  public RuntimeGradleOptions withParallelExecution(boolean value) {
    return new RuntimeGradleOptions(
        reuseDaemon, buildCache, configurationCache, value, sharedDependencyCache, maxWorkers);
  }

  /** Returns a copy that keeps downloads in the user's Gradle folder or in the project. */
  public RuntimeGradleOptions withSharedDependencyCache(boolean value) {
    return new RuntimeGradleOptions(
        reuseDaemon, buildCache, configurationCache, parallelExecution, value, maxWorkers);
  }

  /** Returns a copy with another number of workers, which is limited to its range. */
  public RuntimeGradleOptions withMaxWorkers(int value) {
    return new RuntimeGradleOptions(
        reuseDaemon, buildCache, configurationCache, parallelExecution, sharedDependencyCache, value);
  }

  /**
   * Returns the command line options for Gradle. Every setting is passed on explicitly, even if it is off, so
   * that those in {@code gradle.properties} don't count. {@link #sharedDependencyCache} isn't among them; see
   * {@link GradleRuntimeLauncher#gradleHome}.
   */
  public List<String> performanceArguments() {
    java.util.ArrayList<String> args = new java.util.ArrayList<>();
    args.add(reuseDaemon ? "--daemon" : "--no-daemon");
    args.add(buildCache ? "--build-cache" : "--no-build-cache");
    args.add(configurationCache ? "--configuration-cache" : "--no-configuration-cache");
    args.add(parallelExecution ? "--parallel" : "--no-parallel");
    if (maxWorkers > AUTOMATIC_WORKERS) {
      args.add("--max-workers=" + maxWorkers);
    }
    return List.copyOf(args);
  }

  /** Returns whether these are exactly the fast settings. */
  public boolean isFastPreset() {
    return equals(fastDefaults());
  }

  /** Returns whether these are exactly the compatible settings. */
  public boolean isCompatibilityPreset() {
    return equals(compatibilityDefaults());
  }

  /** Returns a name for the settings: {@code Fast}, {@code Compatible}, or {@code Custom} for any others. */
  public String shortLabel() {
    if (isFastPreset()) return "Fast";
    if (isCompatibilityPreset()) return "Compatible";
    return "Custom";
  }

  /** Returns a description of all settings on one line. */
  public String summary() {
    String workers = maxWorkers == AUTOMATIC_WORKERS ? "automatic workers" : maxWorkers + " workers";
    return (reuseDaemon ? "warm daemon" : "single-use daemon")
        + ", "
        + (buildCache ? "build cache" : "no build cache")
        + ", "
        + (configurationCache ? "configuration cache" : "no configuration cache")
        + ", "
        + (parallelExecution ? "parallel" : "serial")
        + ", "
        + workers
        + ", "
        + (sharedDependencyCache ? "shared dependencies" : "project dependencies");
  }

  /** Returns the number limited to 32, or {@link #AUTOMATIC_WORKERS} for 0 and less. */
  private static int normalizeWorkers(int value) {
    if (value <= AUTOMATIC_WORKERS) return AUTOMATIC_WORKERS;
    return Math.min(value, 32);
  }
}
