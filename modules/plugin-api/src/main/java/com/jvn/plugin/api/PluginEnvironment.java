package com.jvn.plugin.api;

/**
 * The program that a plugin is running in.
 *
 * <p>A plugin can use it to leave out what makes no sense there, such as editor tools in a finished game. The
 * same plugin file is used in all of them.
 */
public enum PluginEnvironment {
  /** Shipped game runtime. */
  RUNTIME,
  /** JavaFX authoring editor. */
  EDITOR,
  /** Unit or integration test harness. */
  TEST
}
