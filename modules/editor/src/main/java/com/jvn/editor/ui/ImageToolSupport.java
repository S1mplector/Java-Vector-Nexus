package com.jvn.editor.ui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.jvn.core.io.PropertiesFiles;

/** Behavior shared by the image tool panels. */
final class ImageToolSupport {
  private static final Logger log = LoggerFactory.getLogger(ImageToolSupport.class);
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

  /**
   * Reads saved tool state. An unreadable file is copied first, because the tool saves over it.
   *
   * @return whether the state could be read
   */
  static boolean loadState(Path file, Properties state) {
    state.clear();
    if (file == null || !Files.exists(file)) return true;
    try {
      state.putAll(PropertiesFiles.load(file));
      return true;
    } catch (IOException e) {
      log.warn("Could not read tool state from {}: {}", file, e.toString());
      PropertiesFiles.keepUnreadableCopy(file);
      return false;
    }
  }

  /** Saves tool state and returns whether it was written. */
  static boolean saveState(Path file, Properties state, String comment) {
    try {
      PropertiesFiles.store(file, state, comment);
      return true;
    } catch (IOException e) {
      log.warn("Could not save tool state to {}: {}", file, e.toString());
      return false;
    }
  }

  /** Returns the tool's state file in the project, or null without an open project. */
  static Path statePath(File projectRoot, String stateFile) {
    if (projectRoot == null || !projectRoot.isDirectory()) return null;
    return projectRoot.toPath().resolve(stateFile);
  }

  /** Returns a name as part of a state key, where any character is safe. Changing this loses what users saved. */
  static String encodeKey(String raw) {
    String value = trimPath(raw);
    if (value.isBlank()) return "_";
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  /** Returns the tag, or only its end if it is long. */
  static String shortTag(String raw) {
    String value = trimPath(raw);
    if (value.isBlank()) return "(none)";
    if (value.length() <= 48) return value;
    return "..." + value.substring(value.length() - 45);
  }

  /** Returns true for image files that can be previewed, by file extension. */
  static boolean isImageFile(Path path) {
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".png")
        || name.endsWith(".jpg")
        || name.endsWith(".jpeg")
        || name.endsWith(".webp")
        || name.endsWith(".gif");
  }

  /** Limits the position of the divider next to the sidebar, so that neither side disappears. */
  static double clampSidebarDivider(double value, double fallback) {
    if (!Double.isFinite(value)) return fallback;
    return Math.max(0.35, Math.min(0.90, value));
  }

  /** Returns a trimmed path with forward slashes, or an empty string for null. */
  static String trimPath(String raw) {
    return raw == null ? "" : raw.trim().replace('\\', '/');
  }
}
