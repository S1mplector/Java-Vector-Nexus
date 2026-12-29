package com.jvn.plugin.runtime;

import com.jvn.plugin.api.PluginContext;
import com.jvn.plugin.api.PluginDescriptor;
import com.jvn.plugin.api.PluginEnvironment;
import com.jvn.plugin.api.PluginRegistries;
import com.jvn.plugin.api.PluginContributions;
import java.nio.file.Path;
import java.util.Map;
import org.slf4j.Logger;

/**
 * The {@link PluginContext} that {@link PluginHost} gives to one plugin. It only holds values; the rules for
 * capabilities are in the registries.
 *
 * @param dataDirectory folder of this plugin, which already exists
 * @param projectDirectory open project, or {@code null}
 * @param configuration entries of the {@code config.properties} in the data folder, read before the plugin is
 *     initialized
 * @param registries registries that add extensions in the name of this plugin
 * @param contribute shorter way to the same registries
 */
record DefaultPluginContext(
    PluginDescriptor descriptor,
    PluginEnvironment environment,
    String jvnVersion,
    Path dataDirectory,
    Path projectDirectory,
    Map<String, String> configuration,
    Logger logger,
    PluginRegistries registries,
    PluginContributions contribute
) implements PluginContext {}
