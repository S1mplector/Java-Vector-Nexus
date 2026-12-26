package com.jvn.plugin.runtime;

import com.jvn.plugin.api.PluginDescriptor;
import java.nio.file.Path;

/**
 * What the host knows about one plugin at the moment {@link PluginHost#plugins()} was called.
 *
 * @param descriptor the plugin's manifest data
 * @param state how far the plugin had come in its life cycle
 * @param source absolute path of the jar, or {@code null} for a bundled plugin
 * @param failure reason for {@link PluginState#FAILED}; empty when the plugin has not failed
 */
public record LoadedPlugin(PluginDescriptor descriptor, PluginState state, Path source, String failure) {}
