package com.jvn.plugin.runtime;

/** How far a plugin has come in its life cycle. */
public enum PluginState {
  /** Found and accepted, but not initialized. A plugin with unusable dependencies stays in this state. */
  DISCOVERED,
  /** Has received its context and may have registered extensions. */
  INITIALIZED,
  /** Running. */
  STARTED,
  /** Threw an exception, or a plugin that it needs did not start. Its extensions were removed. */
  FAILED,
  /** Stopped because the host was closed. */
  STOPPED
}
