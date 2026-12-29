package com.jvn.plugin.runtime;

import com.jvn.plugin.api.ExtensionEntry;
import com.jvn.plugin.api.ExtensionRegistry;
import com.jvn.plugin.api.Registration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Holds the extensions of one kind from every plugin and remembers which plugin registered each, so that they
 * can be removed together. Ids are shared by all plugins and ignore case.
 */
final class OwnedExtensionRegistry<T> {
  private final Map<String, ExtensionEntry<T>> entries = new LinkedHashMap<>();

  /** Plugins that were removed. They can't register anything more, even if they kept their registry. */
  private final java.util.Set<String> revoked = new java.util.HashSet<>();

  /** Returns a registry that a plugin uses to add its own extensions. It also shows those of other plugins. */
  synchronized ExtensionRegistry<T> forPlugin(String pluginId) {
    return new ExtensionRegistry<>() {
      @Override public Registration register(String id, T extension) {
        return registerOwned(pluginId, id, extension);
      }
      @Override public Optional<T> find(String id) { return OwnedExtensionRegistry.this.find(id); }
      @Override public List<ExtensionEntry<T>> entries() { return OwnedExtensionRegistry.this.entries(); }
    };
  }

  /**
   * Adds an extension of a plugin.
   *
   * @return a registration that removes the extension again
   * @throws IllegalStateException if the id is taken or the plugin was removed
   * @throws IllegalArgumentException if the id is blank or the extension is {@code null}
   */
  synchronized Registration registerOwned(String pluginId, String id, T extension) {
    if (revoked.contains(pluginId)) throw new IllegalStateException("Plugin registrations are closed: " + pluginId);
    if (id == null || id.isBlank()) throw new IllegalArgumentException("Extension id is required");
    if (extension == null) throw new IllegalArgumentException("Extension is required");
    String normalized = id.trim().toLowerCase(java.util.Locale.ROOT);
    if (entries.containsKey(normalized)) throw new IllegalStateException("Extension id already registered: " + normalized);
    ExtensionEntry<T> entry = new ExtensionEntry<>(normalized, pluginId, extension);
    entries.put(normalized, entry);
    return () -> { synchronized (OwnedExtensionRegistry.this) { entries.remove(normalized, entry); } };
  }

  /** Returns the extension with an id, from any plugin. */
  synchronized Optional<T> find(String id) {
    if (id == null) return Optional.empty();
    ExtensionEntry<T> entry = entries.get(id.trim().toLowerCase(java.util.Locale.ROOT));
    return entry == null ? Optional.empty() : Optional.of(entry.extension());
  }

  /** Returns a copy of all entries in the order they were registered. */
  synchronized List<ExtensionEntry<T>> entries() { return List.copyOf(entries.values()); }

  /** Removes every extension of a plugin and stops it from registering more. */
  synchronized void removePlugin(String pluginId) {
    revoked.add(pluginId);
    entries.values().removeIf(entry -> entry.pluginId().equals(pluginId));
  }
  /** Returns a read-only registry for the host. Registering through it always fails. */
  ExtensionRegistry<T> view() {
    return new ExtensionRegistry<>() {
      @Override public Registration register(String id, T extension) {
        throw new UnsupportedOperationException("Host registry views are read-only");
      }
      @Override public Optional<T> find(String id) { return OwnedExtensionRegistry.this.find(id); }
      @Override public List<ExtensionEntry<T>> entries() { return OwnedExtensionRegistry.this.entries(); }
    };
  }
}
