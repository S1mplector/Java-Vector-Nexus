package com.jvn.fx;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Does slow one-time JavaFX work in the background while JavaFX starts. */
final class FxStartupWarmup {
  private static final Logger log = LoggerFactory.getLogger(FxStartupWarmup.class);
  /**
   * JavaFX loads this class for the first button or label. It then looks up the names of the Windows contrast
   * themes in every installed language, on every platform, which takes about a quarter of a second.
   */
  static final String CONTRAST_THEMES = "com.sun.javafx.application.WindowsHighContrastScheme";

  private FxStartupWarmup() {}

  /**
   * Call just before JavaFX starts; any earlier, it slows down loading the project. If the work isn't finished
   * when JavaFX needs it, JavaFX waits for it.
   */
  static Thread start() {
    return Thread.ofPlatform().daemon().name("jvn-fx-warmup").start(() -> load(CONTRAST_THEMES));
  }

  /**
   * Loads and initializes a class, which does its slow static setup now instead of later.
   *
   * @return false if the class doesn't exist or its setup failed, which is only logged for debugging
   */
  static boolean load(String className) {
    try {
      Class.forName(className, true, FxStartupWarmup.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException | LinkageError ex) {
      // Other JavaFX versions may not have the class. JavaFX then does its own setup as usual.
      log.debug("Skipped JavaFX warm-up of {}", className, ex);
      return false;
    }
  }
}
