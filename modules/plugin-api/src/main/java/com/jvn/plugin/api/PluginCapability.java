package com.jvn.plugin.api;

/**
 * The kinds of extensions that a plugin can add.
 *
 * <p>A plugin lists the ones it uses in its manifest. The host refuses access to the registry of a capability
 * that isn't listed, so the manifest shows what a plugin adds before any of its code runs. It isn't a security
 * boundary: plugin code has the same rights as the application.
 */
public enum PluginCapability {
  /** Permission to register script commands. */
  SCRIPT_COMMAND("script.command"),
  /** Permission to contribute editor tool actions. */
  EDITOR_TOOL("editor.tool"),
  /** Permission to register asset importers. */
  ASSET_IMPORTER("asset.importer"),
  /** Permission to observe runtime lifecycle events. */
  RUNTIME_LISTENER("runtime.listener"),
  /** Permission to contribute named easing curves. */
  ANIMATION_EASING("animation.easing"),
  /** Permission to contribute prepared raster image effects. */
  IMAGE_EFFECT("image.effect");

  /** Name of the capability in a manifest. */
  private final String id;

  /** Creates a capability with its name in a manifest. */
  PluginCapability(String id) { this.id = id; }
  /** Returns the manifest identifier.
   * @return stable lowercase identifier
   */
  public String id() { return id; }

  /** Resolves a manifest identifier.
   * @param id identifier
   * @return matching capability
   * @throws IllegalArgumentException if unknown
   */
  public static PluginCapability fromId(String id) {
    for (PluginCapability value : values()) if (value.id.equals(id)) return value;
    throw new IllegalArgumentException("Unknown plugin capability: " + id);
  }
}
