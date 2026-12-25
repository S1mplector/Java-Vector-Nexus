package com.jvn.editor.ui;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;

/** Behavior shared by the image tool panels. */
final class ImageToolSupport {
  private ImageToolSupport() {}

  static String describePathRelativeToProject(File projectRoot, File file) {
    if (file == null) return "Project root";
    try {
      if (projectRoot != null && projectRoot.isDirectory()) {
        Path root = projectRoot.toPath().toAbsolutePath().normalize();
        Path target = file.toPath().toAbsolutePath().normalize();
        if (target.equals(root)) return "Project root";
        if (target.startsWith(root)) {
          String relative = root.relativize(target).toString().replace('\\', '/');
          return relative.isBlank() ? "Project root" : relative;
        }
      }
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
    }
    return file.getAbsolutePath();
  }

  /** Returns the directory or its nearest existing parent, then the project folder. */
  static File existingDirectoryOrProject(File directory, File projectRoot) {
    File current = directory;
    while (current != null && (!current.exists() || !current.isDirectory())) {
      current = current.getParentFile();
    }
    if (current != null) return current;
    return projectRoot != null && projectRoot.isDirectory() ? projectRoot : null;
  }

  static void revealExportDirectory(File directory, File projectRoot, Consumer<String> status) {
    if (directory == null) {
      status.accept("Choose an export folder first.");
      return;
    }
    try {
      Files.createDirectories(directory.toPath());
    } catch (Exception ex) {
      status.accept("Failed to prepare export folder: " + ex.getMessage());
      return;
    }
    if (AssetPickerSupport.revealFile(directory)) {
      status.accept("Revealed export folder: " + describePathRelativeToProject(projectRoot, directory));
    } else {
      status.accept("Could not reveal export folder.");
    }
  }

  static void updateSidebarToggleButtons(Button hideButton, Button showButton, boolean collapsed) {
    if (hideButton != null) {
      hideButton.setManaged(!collapsed);
      hideButton.setVisible(!collapsed);
    }
    if (showButton != null) {
      showButton.setManaged(collapsed);
      showButton.setVisible(collapsed);
    }
  }

  static void updateFullscreenButton(Button button, boolean fullscreen) {
    if (button == null) return;
    if (fullscreen) {
      button.setGraphic(SidebarToolIcon.clearX("#f38ba8"));
      button.setTooltip(new Tooltip("Exit panel fullscreen"));
    } else {
      button.setGraphic(SidebarToolIcon.expand("#f5c46b"));
      button.setTooltip(new Tooltip("Fullscreen this panel in the current editor window"));
    }
  }

  /** Returns a trimmed path with forward slashes, or an empty string for null. */
  static String trimPath(String raw) {
    return raw == null ? "" : raw.trim().replace('\\', '/');
  }
}
