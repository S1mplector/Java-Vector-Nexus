package com.jvn.plugin.api;

/**
 * Supplies a plugin that is part of the application instead of a separate jar file.
 *
 * <p>The plugin host finds providers with Java's {@link java.util.ServiceLoader}, so a module lists its class
 * under {@code META-INF/services}. Tests and embedding applications can also pass one to the host directly.
 * Such a plugin has no {@code jvn-plugin.json}; the provider returns the same data as an object. After that, it
 * is treated like any other plugin.
 */
public interface BundledPluginProvider {
  /** Returns manifest-equivalent metadata.
   * @return validated plugin metadata
   */
  PluginDescriptor descriptor();
  /** Creates a fresh entrypoint instance.
   * @return plugin instance
   */
  JvnPlugin create();
}
