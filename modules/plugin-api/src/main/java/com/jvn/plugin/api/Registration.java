package com.jvn.plugin.api;

/**
 * Removes one extension again when it is closed.
 *
 * <p>Plugins only need it to remove an extension while they keep running, since the host removes all extensions
 * of a plugin that stops or fails. Closing it more than once is harmless.
 */
@FunctionalInterface
public interface Registration extends AutoCloseable {
  @Override void close();
}
