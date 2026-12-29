package com.jvn.fx;

import java.util.Locale;
import javafx.application.Platform;
import javafx.stage.Stage;

/** Opens windows maximized on Linux. */
public final class LinuxWindowState {
  private LinuxWindowState() {}

  /** Maximizes the window now and again once shown; does nothing on other systems. */
  public static void applyLinuxDefaultWindowState(Stage stage) {
    if (stage == null || !isLinux()) return;
    stage.setIconified(false);
    stage.setMaximized(true);
    Platform.runLater(() -> {
      stage.setIconified(false);
      stage.setMaximized(true);
    });
  }

  /** Returns whether the program runs on Linux, judged by the name of the operating system. */
  private static boolean isLinux() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
  }
}
