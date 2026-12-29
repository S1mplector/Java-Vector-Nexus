package com.jvn.plugin.api.editor;

import java.nio.file.Path;
import java.util.Map;

/**
 * What the editor passes to an {@link EditorTool} when the user opens it.
 *
 * <p>Services are objects of the editor that a tool can use. Look them up by type with {@link #service(Class)}
 * and expect that one may be missing, because which ones exist depends on the version of the editor.
 *
 * @param projectDirectory open project, or {@code null}
 * @param services services by name, such as {@code imageEffectEditor}; never {@code null}
 */
public record EditorToolContext(Path projectDirectory, Map<String, Object> services) {
  /** Normalizes services to an immutable map. */
  public EditorToolContext {
    services = services == null ? Map.of() : Map.copyOf(services);
  }
  /** Finds an optional typed host service without coupling plugins to a UI toolkit.
   * @param <T> requested service type
   * @param type service contract
   * @return a matching host service, or an empty optional
   */
  public <T> java.util.Optional<T> service(Class<T> type) {
    return services.values().stream().filter(type::isInstance).map(type::cast).findFirst();
  }
}
