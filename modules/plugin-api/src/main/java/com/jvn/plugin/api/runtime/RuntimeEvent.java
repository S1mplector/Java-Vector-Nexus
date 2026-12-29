package com.jvn.plugin.api.runtime;

import java.nio.file.Path;
import java.util.Map;

/**
 * What a {@link RuntimeListener} is told about the program when something happens in it.
 *
 * <p>Which event it is follows from the method that is called. The attributes leave room for more details in
 * later versions, so ignore names that you don't know.
 *
 * @param jvnVersion version of the engine, or {@code dev}
 * @param projectDirectory open project, or {@code null}
 * @param attributes further details; currently {@code environment} with the name of the
 *     {@link com.jvn.plugin.api.PluginEnvironment}
 */
public record RuntimeEvent(String jvnVersion, Path projectDirectory, Map<String, Object> attributes) {
  /** Normalizes attributes to an immutable map. */
  public RuntimeEvent {
    attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
  }
}
