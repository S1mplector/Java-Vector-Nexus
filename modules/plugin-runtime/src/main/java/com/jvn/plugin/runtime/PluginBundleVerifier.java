package com.jvn.plugin.runtime;

import com.jvn.plugin.api.JvnPlugin;
import com.jvn.plugin.api.PluginDescriptor;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

/**
 * Checks the jar file of a plugin without running any of its code.
 *
 * <p>{@link PluginHost} uses it before it loads a plugin. It can also be used on its own to tell the user
 * whether a file is a plugin that fits this engine. It doesn't look at dependencies, because those depend on
 * the other plugins that are installed.
 */
public final class PluginBundleVerifier {
  private final PluginManifestReader manifestReader = new PluginManifestReader();

  /**
   * Checks that a file is a {@code .jar} with a readable manifest, that it accepts this engine's plugin API
   * version, and that its entrypoint is a public {@link JvnPlugin} class with a public no-argument
   * constructor. The entrypoint class is loaded but not initialized, so none of the plugin's code runs.
   *
   * <p>Expected problems are returned as a failed verification instead of being thrown.
   *
   * @param source the bundle to check; {@code null} gives a failed verification
   * @throws IllegalArgumentException if the manifest names an unknown capability or its API version range
   *     can't be parsed
   */
  public Verification verify(Path source) {
    Path jar = source == null ? null : source.toAbsolutePath().normalize();
    if (jar == null || !Files.isRegularFile(jar)) {
      return Verification.failed(jar, "Plugin bundle is not a regular file");
    }
    if (!jar.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) {
      return Verification.failed(jar, "Plugin bundle must be a .jar file");
    }
    try (JarFile archive = new JarFile(jar.toFile())) {
      var entry = archive.getJarEntry(PluginManifestReader.MANIFEST_PATH);
      if (entry == null) return Verification.failed(jar, "Missing " + PluginManifestReader.MANIFEST_PATH);
      PluginDescriptor descriptor;
      try (var input = archive.getInputStream(entry)) {
        descriptor = manifestReader.read(input);
      }
      if (!VersionRange.accepts(descriptor.apiVersion(), PluginHost.API_VERSION)) {
        return Verification.failed(jar, descriptor, "Requires JVN Plugin API " + descriptor.apiVersion()
            + "; this engine provides " + PluginHost.API_VERSION);
      }
      try (URLClassLoader loader = new URLClassLoader(
          new URL[] {jar.toUri().toURL()}, JvnPlugin.class.getClassLoader())) {
        Class<?> entrypoint = Class.forName(descriptor.entrypoint(), false, loader);
        if (!JvnPlugin.class.isAssignableFrom(entrypoint)) {
          return Verification.failed(jar, descriptor, "Entrypoint does not implement JvnPlugin");
        }
        if (!Modifier.isPublic(entrypoint.getModifiers())) {
          return Verification.failed(jar, descriptor, "Entrypoint class must be public");
        }
        var constructor = entrypoint.getDeclaredConstructor();
        if (!Modifier.isPublic(constructor.getModifiers())) {
          return Verification.failed(jar, descriptor, "Entrypoint needs a public no-argument constructor");
        }
      }
      return Verification.valid(jar, descriptor);
    } catch (ReflectiveOperationException | LinkageError | IOException error) {
      String detail = error.getMessage();
      return Verification.failed(jar, detail == null || detail.isBlank()
          ? error.getClass().getSimpleName() : detail);
    }
  }

  /**
   * The outcome of checking one bundle.
   *
   * @param source absolute, normalized path of the bundle, or {@code null} if none was given
   * @param descriptor manifest data, or {@code null} if it wasn't read or the check ended with an exception
   * @param error the reason for the failure; empty when the bundle is valid
   */
  public record Verification(Path source, PluginDescriptor descriptor, String error) {
    /** Returns whether the bundle passed every check. A valid bundle always has a descriptor. */
    public boolean isValid() { return error == null || error.isBlank(); }

    /** Creates the result for a bundle that passed all checks. */
    private static Verification valid(Path source, PluginDescriptor descriptor) {
      return new Verification(source, descriptor, "");
    }

    /** Creates the result for a failed check without the data of the manifest. */
    private static Verification failed(Path source, String error) {
      return new Verification(source, null, error);
    }

    /**
     * Creates the result for a failed check of a bundle whose manifest could be read, so that the plugin can
     * still be named.
     */
    private static Verification failed(Path source, PluginDescriptor descriptor, String error) {
      return new Verification(source, descriptor, error);
    }
  }
}
