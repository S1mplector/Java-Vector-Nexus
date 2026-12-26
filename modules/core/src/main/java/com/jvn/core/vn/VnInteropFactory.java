package com.jvn.core.vn;

import com.jvn.core.engine.Engine;

/** Creates the {@link VnInterop} for an engine. */
public interface VnInteropFactory {
  VnInterop create(Engine engine);
}
