package com.jvn.editor.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javax.imageio.ImageIO;

/**
 * The folder an image tool exports to, with its dialogs, and writing files there.
 *
 * <p>The folder is remembered in the tool's saved state, so each project keeps its own. Until one is chosen, it
 * is the project folder. Every successful export makes the folder of the written file the new export folder.
 *
 * <p>Everything runs on the JavaFX thread, including the writing of files. The user is told about failures
 * through the status message, not by exceptions.
 */
final class ImageExportFolder {
  private static final String STATE_KEY = "global.exportDir";

  private final Node tool;
  private final Properties state;
  private final Supplier<File> projectRoot;
  private final Consumer<String> status;
  private final Runnable onChanged;

  /**
   * Creates the export folder of a tool.
   *
   * @param tool the panel whose window owns the file dialogs
   * @param state the tool's saved state, which this class changes but doesn't save
   * @param projectRoot returns the open project's folder, or null
   * @param status shows a message to the user
   * @param onChanged saves the state and updates the controls, called each time the folder is set
   */
  ImageExportFolder(
      Node tool, Properties state, Supplier<File> projectRoot, Consumer<String> status, Runnable onChanged) {
    this.tool = tool;
    this.state = state;
    this.projectRoot = projectRoot;
    this.status = status;
    this.onChanged = onChanged;
  }

  /** Returns the chosen folder, otherwise the project folder, or null without an open project. It may not exist yet. */
  File get() {
    File chosen = chosen();
    if (chosen != null) return chosen;
    File root = projectRoot.get();
    return root != null && root.isDirectory() ? root : null;
  }

  /**
   * Remembers the folder in the tool's state and has the state saved.
   *
   * @param directory new folder, or {@code null} to go back to the project folder
   */
  void set(File directory) {
    remember(directory);
    onChanged.run();
  }

  /** Writes the chosen folder to the state as an absolute path, without saving the state. */
  void updateState() {
    remember(chosen());
  }

  /**
   * Returns the file with this name in the export folder. Neither has to exist.
   *
   * @return the file, or {@code null} if there is no folder or the name is blank
   */
  File file(String fileName) {
    File directory = get();
    if (directory == null || fileName == null || fileName.isBlank()) return null;
    return new File(directory, fileName);
  }

  /**
   * Lets the user choose the folder. Nothing changes if the user cancels.
   *
   * @param title title of the dialog
   */
  void choose(String title) {
    DirectoryChooser chooser = new DirectoryChooser();
    chooser.setTitle(title);
    File initial = existing();
    if (initial != null) chooser.setInitialDirectory(initial);
    File selected = chooser.showDialog(window());
    if (selected == null) return;
    set(selected);
    status.accept("Export folder: " + describe(selected));
  }

  /** Shows the folder in the file explorer of the system, creating it if needed. */
  void reveal() {
    ImageToolSupport.revealExportDirectory(get(), projectRoot.get(), status);
  }

  /**
   * Asks where to save a file. The dialog also asks before an existing file is replaced. Nothing is written
   * yet.
   *
   * @param title title of the dialog
   * @param description name of the file type
   * @param pattern file name pattern of the type, such as {@code *.png}
   * @param suggestedName file name to start with
   * @return the chosen file, or {@code null} if the user cancels
   */
  File chooseSaveFile(String title, String description, String pattern, String suggestedName) {
    FileChooser chooser = fileChooser(title, description, pattern);
    chooser.setInitialFileName(suggestedName);
    return chooser.showSaveDialog(window());
  }

  /**
   * Asks for a file to open.
   *
   * @param title title of the dialog
   * @param description name of the file type
   * @param patterns file name patterns of the type, such as {@code *.png}
   * @return the chosen file, or {@code null} if the user cancels
   */
  File chooseOpenFile(String title, String description, String... patterns) {
    return fileChooser(title, description, patterns).showOpenDialog(window());
  }

  /**
   * Writes a PNG file and remembers its folder. A failure is always shown to the user.
   *
   * @param reportSuccess whether to show a message when it worked
   * @return whether the file was written
   */
  boolean writePng(Image image, File file, boolean reportSuccess) {
    return write(file, "PNG", reportSuccess,
        path -> ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", path.toFile()));
  }

  /**
   * Writes a UTF-8 text file and remembers its folder. A failure is always shown to the user.
   *
   * @param kind what the file contains, for the messages, such as {@code setup}
   * @param reportSuccess whether to show a message when it worked
   * @return whether the file was written
   */
  boolean writeText(String text, File file, String kind, boolean reportSuccess) {
    return write(file, kind, reportSuccess, path -> Files.writeString(path, text, StandardCharsets.UTF_8));
  }

  /** Writes a file with {@code writer}, creating its folder first. */
  private boolean write(File file, String kind, boolean reportSuccess, FileWriter writer) {
    try {
      Path parent = file.toPath().getParent();
      if (parent != null) Files.createDirectories(parent);
      writer.write(file.toPath());
      set(file.getParentFile());
      if (reportSuccess) status.accept("Exported " + kind + ": " + describe(file));
      return true;
    } catch (Exception ex) {
      status.accept(kind.substring(0, 1).toUpperCase(Locale.ROOT) + kind.substring(1)
          + " export failed: " + ex.getMessage());
      return false;
    }
  }

  /** Returns the folder the user chose, or null if none was chosen. */
  private File chosen() {
    String path = state.getProperty(STATE_KEY, "").trim();
    return path.isBlank() ? null : new File(path);
  }

  /** Changes the folder in the state only. */
  private void remember(File directory) {
    if (directory == null) {
      state.remove(STATE_KEY);
    } else {
      state.setProperty(STATE_KEY, directory.getAbsolutePath());
    }
  }

  /** Creates a dialog that starts in the export folder. */
  private FileChooser fileChooser(String title, String description, String... patterns) {
    FileChooser chooser = new FileChooser();
    chooser.setTitle(title);
    chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, patterns));
    File initial = existing();
    if (initial != null) chooser.setInitialDirectory(initial);
    return chooser;
  }

  /** Returns the nearest folder that exists, because file dialogs refuse to start in a missing one. */
  private File existing() {
    return ImageToolSupport.existingDirectoryOrProject(get(), projectRoot.get());
  }

  /** Returns the path relative to the project where possible. */
  private String describe(File file) {
    return ImageToolSupport.describePathRelativeToProject(projectRoot.get(), file);
  }

  /** Returns the tool's window, or null while it isn't shown. */
  private Window window() {
    return tool.getScene() == null ? null : tool.getScene().getWindow();
  }

  /** Writes the contents of one file. */
  @FunctionalInterface
  private interface FileWriter {
    /** Writes to the path, whose folder exists. */
    void write(Path path) throws Exception;
  }
}
