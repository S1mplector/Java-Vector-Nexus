package com.jvn.editor.ui;

import javafx.application.Platform;
import javafx.scene.Node;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tells the user when one of their project files could not be read or saved. */
final class FileErrors {
  private static final Logger log = LoggerFactory.getLogger(FileErrors.class);

  private FileErrors() {}

  /** Logs the failure and shows it once the current event has finished. */
  static void report(Node owner, String title, String message, Exception cause) {
    log.warn("{}: {}", title, message, cause);
    Platform.runLater(() -> EditorDialogs.error(
        owner.getScene() == null ? null : owner.getScene().getWindow(), title, message, cause));
  }
}
