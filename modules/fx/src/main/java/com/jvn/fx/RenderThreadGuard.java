package com.jvn.fx;

import javafx.application.Platform;

/**
 * Checks during development that drawing code runs on the JavaFX thread.
 *
 * <p>JavaFX only allows its canvas to be used from one thread, and breaking that rule causes rare, confusing
 * errors much later. With {@code -Djvn.threadGuard=true} the methods here throw at once and name the caller.
 * Without that property, which is read once when the class is loaded, they do nothing.
 */
public final class RenderThreadGuard {

  /** Whether checks are active. It can't be changed while the program runs. */
  private static final boolean ENABLED =
      Boolean.getBoolean("jvn.threadGuard");

  private RenderThreadGuard() {}

  /**
   * Assert that the calling code is running on the JavaFX Application Thread.
   *
   * @param context a short description of the call site, included in the error message
   * @throws IllegalStateException if thread guard is enabled and the caller is off the FX thread
   */
  public static void requireFxThread(String context) {
    if (ENABLED && !Platform.isFxApplicationThread()) {
      throw new IllegalStateException(
          "RenderThreadGuard: '" + context + "' must run on the JavaFX Application Thread, "
          + "but was called from " + Thread.currentThread().getName());
    }
  }

  /**
   * Assert that the calling code is running on the JavaFX Application Thread.
   * Uses the caller's simple class name as context.
   *
   * @throws IllegalStateException if thread guard is enabled and the caller is off the FX thread
   */
  public static void requireFxThread() {
    if (ENABLED && !Platform.isFxApplicationThread()) {
      String caller = Thread.currentThread().getStackTrace().length > 2
          ? Thread.currentThread().getStackTrace()[2].getClassName()
          : "unknown";
      throw new IllegalStateException(
          "RenderThreadGuard: must run on the JavaFX Application Thread, "
          + "but was called from thread '" + Thread.currentThread().getName()
          + "' in " + caller);
    }
  }

  /** @return true if thread guard checks are active */
  public static boolean isEnabled() {
    return ENABLED;
  }
}
