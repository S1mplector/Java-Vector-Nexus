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

/**
 * Behavior shared by the image tool panels: their saved state, the export folder, the look of common buttons,
 * and paths and tags as text.
 *
 * <p>Each tool keeps its state, such as selections and slider values, in its own properties file in the
 * project. All paths and tags in it use forward slashes, so a project can be moved between Windows and other
 * systems.
 */
final class ImageToolSupport {
  private static final Logger log = LoggerFactory.getLogger(ImageToolSupport.class);
  private ImageToolSupport() {}

  /**
   * Returns a path as shown to the user: relative to the project with forward slashes, or absolute if the file
   * is somewhere else. The project folder itself, and {@code null}, become {@code Project root}.
   *
   * @param projectRoot folder of the open project; may be {@code null}
   * @param file file or folder, which doesn't need to exist
   */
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

  /**
   * Returns the directory or its nearest existing parent, for dialogs that refuse to start in a missing folder.
   *
   * @param directory wanted folder; may be {@code null}
   * @param projectRoot folder to use if none of the parents exists
   * @return an existing folder, or {@code null} if there is none
   */
  static File existingDirectoryOrProject(File directory, File projectRoot) {
    File current = directory;
    while (current != null && (!current.exists() || !current.isDirectory())) {
      current = current.getParentFile();
    }
    if (current != null) return current;
    return projectRoot != null && projectRoot.isDirectory() ? projectRoot : null;
  }

  /**
   * Shows a folder in the file explorer of the system, creating it first if it doesn't exist. Success and
   * failure are reported as a message.
   *
   * @param directory folder to show; {@code null} only asks the user to choose one
   * @param projectRoot folder of the open project, to shorten the path in the message
   * @param status shows a message to the user
   */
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

  /**
   * Shows the button that fits the state of the sidebar and hides the other one, without leaving a gap. Either
   * button may be {@code null}.
   *
   * @param hideButton collapses the sidebar
   * @param showButton brings it back
   */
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

  /**
   * Gives the full screen button the icon and tooltip for what it does next.
   *
   * @param button the button; {@code null} is ignored
   * @param fullscreen whether the tool is shown in full screen now
   */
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
   * Reads saved tool state in place of the current one. A missing file is no error and gives an empty state. An
   * unreadable file is copied first, because the tool saves over it later; if even the copy fails, this is only
   * logged.
   *
   * @param file state file, or {@code null} without an open project
   * @param state receives the entries; it is always emptied first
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

  /**
   * Saves tool state. A failed save leaves the old file as it was.
   *
   * @param file file to write
   * @param comment first line of the file, which says what it belongs to
   * @return whether it was written; the reason for a failure is in the log
   */
  static boolean saveState(Path file, Properties state, String comment) {
    try {
      PropertiesFiles.store(file, state, comment);
      return true;
    } catch (IOException e) {
      log.warn("Could not save tool state to {}: {}", file, e.toString());
      return false;
    }
  }

  /**
   * Returns the tool's state file in the project, or {@code null} without an open project. The file may not
   * exist.
   *
   * @param stateFile path of the file within the project
   */
  static Path statePath(File projectRoot, String stateFile) {
    if (projectRoot == null || !projectRoot.isDirectory()) return null;
    return projectRoot.toPath().resolve(stateFile);
  }

  /**
   * Returns a name as part of a state key, where any character is safe. Names are trimmed and use forward
   * slashes; a blank one becomes {@code _}. Changing this loses what users saved, because the old keys aren't
   * found any more.
   */
  static String encodeKey(String raw) {
    String value = trimPath(raw);
    if (value.isBlank()) return "_";
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Returns a tag for places with little room. Tags with more than 48 characters are cut at the start, because
   * the file name at the end tells more. A blank tag becomes {@code (none)}.
   */
  static String shortTag(String raw) {
    String value = trimPath(raw);
    if (value.isBlank()) return "(none)";
    if (value.length() <= 48) return value;
    return "..." + value.substring(value.length() - 45);
  }

  /** Returns whether a file is an image that can be previewed, by its extension. The file isn't opened. */
  static boolean isImageFile(Path path) {
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".png")
        || name.endsWith(".jpg")
        || name.endsWith(".jpeg")
        || name.endsWith(".webp")
        || name.endsWith(".gif");
  }

  /**
   * Limits the position of the divider next to the sidebar, so that neither side disappears.
   *
   * @param value position from 0 through 1, usually from the saved state
   * @param fallback position to use if {@code value} isn't a finite number
   */
  static double clampSidebarDivider(double value, double fallback) {
    if (!Double.isFinite(value)) return fallback;
    return Math.max(0.35, Math.min(0.90, value));
  }

  /** Returns a trimmed path with forward slashes, or an empty string for null. */
  static String trimPath(String raw) {
    return raw == null ? "" : raw.trim().replace('\\', '/');
  }
}
