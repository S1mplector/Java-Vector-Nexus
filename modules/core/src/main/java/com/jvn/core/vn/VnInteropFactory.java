package com.jvn.core.vn;

import com.jvn.core.engine.Engine;

/**
 * Creates the {@link VnInterop} for an engine. The runtime registers one with the engine, so that menus in
 * {@code core} can start stories whose commands they don't know.
 */
public interface VnInteropFactory {
  /**
   * Creates the handler for a new story.
   *
   * @param engine engine that the story runs in
   * @return the handler; a story should get its own
   */
  VnInterop create(Engine engine);
}
