package com.jvn.editor.ui;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

/**
 * Small in-editor path browser used by Reveal actions.
 *
 * <p>JavaFX exposes file and directory choosers, but it does not expose a
 * portable "reveal this path in Finder/Explorer" API. Keeping reveal inside
 * the editor avoids the platform and packaging failures of {@code Desktop.open}.
 */
public final class EditorPathExplorer {
  private EditorPathExplorer() {
  }

  /**
   * Shows a file or folder in a window of its own, without a window it belongs to. See
   * {@link #show(Window, File)}.
   */
  public static boolean show(File target) {
    return show(null, target);
  }

  /**
   * Opens a window with the folder of a file and selects the file. A folder is opened itself. Can be called
   * from any thread.
   *
   * @param owner window to which the new one belongs, or {@code null}
   * @param target file or folder. If it doesn't exist, the folder that should contain it is shown.
   * @return whether there is a folder to show. The window may open only after this method has returned.
   */
  public static boolean show(Window owner, File target) {
    File directory = initialDirectory(target);
    if (directory == null) return false;
    File selection = initialSelection(target);
    Runnable open = () -> new ExplorerWindow(owner, directory, selection).show();
    if (Platform.isFxApplicationThread()) {
      open.run();
    } else {
      Platform.runLater(open);
    }
    return true;
  }

  /** Returns the folder to open for a file or folder, or {@code null} if there is none. */
  static File initialDirectory(File target) {
    if (target == null) return null;
    File absolute = target.getAbsoluteFile();
    if (absolute.isDirectory()) return absolute;
    File parent = absolute.getParentFile();
    return parent != null && parent.isDirectory() ? parent : null;
  }

  /** Returns the file to select, or {@code null} for a folder or a missing file. */
  static File initialSelection(File target) {
    if (target == null) return null;
    File absolute = target.getAbsoluteFile();
    return absolute.isFile() ? absolute : null;
  }

  /** A window that shows the contents of one folder at a time. Its methods run on the JavaFX thread. */
  private static final class ExplorerWindow {
    private final Stage stage = new Stage();
    private final TextField pathField = new TextField();
    private final ComboBox<File> roots = new ComboBox<>();
    private final ListView<File> entries = new ListView<>();
    private final Label status = new Label();
    private File directory;
    /** File to select the next time the folder is read, or {@code null}. */
    private File pendingSelection;
    /** Whether the code is just changing the selected drive, so that this isn't taken for a choice of the user. */
    private boolean updatingRoot;

    /**
     * Creates the window and reads the folder.
     *
     * @param owner window to which this one belongs, or {@code null}
     * @param directory first folder
     * @param selection file to select, or {@code null}
     */
    ExplorerWindow(Window owner, File directory, File selection) {
      this.directory = directory;
      this.pendingSelection = selection;
      if (owner != null) stage.initOwner(owner);
      stage.setTitle("JVN Path Explorer");
      stage.setMinWidth(620);
      stage.setMinHeight(400);
      stage.setScene(buildScene());
      refresh();
    }

    /** Shows the window in front of the others. */
    void show() {
      stage.show();
      stage.toFront();
    }

    private Scene buildScene() {
      roots.getItems().setAll(File.listRoots());
      roots.setConverter(new StringConverter<>() {
        @Override public String toString(File file) {
          return file == null ? "" : file.getAbsolutePath();
        }
        @Override public File fromString(String value) {
          return value == null || value.isBlank() ? null : new File(value);
        }
      });
      roots.setOnAction(e -> {
        if (!updatingRoot) navigate(roots.getValue(), null);
      });
      roots.setTooltip(new Tooltip("Filesystem root"));

      pathField.setOnAction(e -> navigatePath(pathField.getText()));
      HBox.setHgrow(pathField, Priority.ALWAYS);

      Button up = new Button("Up", CssIcon.arrowUp("#d6dbe5"));
      up.setOnAction(e -> navigate(directory == null ? null : directory.getParentFile(), null));
      Button refresh = new Button("Refresh", CssIcon.refresh("#d6dbe5"));
      refresh.setOnAction(e -> refresh());
      HBox toolbar = new HBox(8, roots, pathField, up, refresh);
      toolbar.setAlignment(Pos.CENTER_LEFT);
      toolbar.setPadding(new Insets(10));

      entries.setPlaceholder(new Label("This folder is empty or cannot be read."));
      entries.setCellFactory(list -> new ListCell<>() {
        @Override protected void updateItem(File file, boolean empty) {
          super.updateItem(file, empty);
          if (empty || file == null) {
            setText(null);
            setGraphic(null);
            return;
          }
          setText(file.getName().isBlank() ? file.getAbsolutePath() : file.getName());
          setGraphic(ProjectFileIcons.iconFor(ProjectFileIcons.kindFor(file, directory)));
        }
      });
      entries.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, selected) -> {
        status.setText(selected == null ? currentDirectoryText() : selected.getAbsolutePath());
      });
      entries.setOnMouseClicked(event -> {
        if (event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 2) return;
        openSelectedDirectory();
      });
      entries.setOnKeyPressed(event -> {
        if (event.getCode() == KeyCode.ENTER) {
          openSelectedDirectory();
          event.consume();
        }
      });

      Button openFolder = new Button("Open Folder");
      openFolder.setOnAction(e -> openSelectedDirectory());
      Button copy = new Button("Copy Path");
      copy.setOnAction(e -> copySelectedPath());
      Button close = new Button("Close");
      close.setOnAction(e -> stage.close());
      HBox actions = new HBox(8, openFolder, copy, close);
      actions.setAlignment(Pos.CENTER_RIGHT);

      status.setWrapText(true);
      HBox.setHgrow(status, Priority.ALWAYS);
      HBox footer = new HBox(12, status, actions);
      footer.setAlignment(Pos.CENTER_LEFT);
      footer.setPadding(new Insets(10));

      VBox center = new VBox(entries);
      VBox.setVgrow(entries, Priority.ALWAYS);
      BorderPane root = new BorderPane(center);
      root.setTop(toolbar);
      root.setBottom(footer);
      root.getStyleClass().add("welcome-center-root");

      Scene scene = new Scene(root, 860, 560);
      scene.setOnKeyPressed(event -> {
        if (event.getCode() == KeyCode.ESCAPE) {
          stage.close();
          event.consume();
        }
      });
      EditorTheme.apply(scene);
      return scene;
    }

    /** Goes to a path that the user has typed. For a file, its folder is opened and the file selected. */
    private void navigatePath(String rawPath) {
      if (rawPath == null || rawPath.isBlank()) return;
      File target = new File(rawPath.trim()).getAbsoluteFile();
      if (target.isDirectory()) {
        navigate(target, null);
      } else if (target.isFile()) {
        navigate(target.getParentFile(), target);
      } else {
        status.setText("Path does not exist: " + target.getAbsolutePath());
      }
    }

    /** Opens the selected folder. Files are ignored. */
    private void openSelectedDirectory() {
      File selected = entries.getSelectionModel().getSelectedItem();
      if (selected != null && selected.isDirectory()) navigate(selected, null);
    }

    /**
     * Opens a folder. Nothing happens if it doesn't exist.
     *
     * @param nextDirectory the folder; may be {@code null}
     * @param selection file to select, or {@code null}
     */
    private void navigate(File nextDirectory, File selection) {
      if (nextDirectory == null || !nextDirectory.isDirectory()) return;
      directory = nextDirectory.getAbsoluteFile();
      pendingSelection = selection;
      refresh();
    }

    /** Reads the folder again and shows folders before files. */
    private void refresh() {
      if (directory == null || !directory.isDirectory()) return;
      pathField.setText(directory.getAbsolutePath());
      selectMatchingRoot(directory);
      File[] listed = directory.listFiles();
      List<File> files = listed == null ? List.of() : Arrays.stream(listed)
          .sorted(Comparator.comparing(File::isFile)
              .thenComparing(File::getName, String.CASE_INSENSITIVE_ORDER))
          .toList();
      entries.setItems(FXCollections.observableArrayList(files));
      status.setText(files.size() + " item" + (files.size() == 1 ? "" : "s"));
      if (pendingSelection != null) {
        File wanted = pendingSelection.getAbsoluteFile();
        for (int i = 0; i < files.size(); i++) {
          if (!files.get(i).getAbsoluteFile().equals(wanted)) continue;
          entries.getSelectionModel().select(i);
          entries.scrollTo(i);
          break;
        }
        pendingSelection = null;
      }
    }

    /** Selects the drive or root folder of a file without opening it. */
    private void selectMatchingRoot(File file) {
      for (File root : roots.getItems()) {
        if (!file.toPath().startsWith(root.toPath())) continue;
        updatingRoot = true;
        try {
          roots.getSelectionModel().select(root);
        } finally {
          updatingRoot = false;
        }
        return;
      }
    }

    /** Copies the path of the selected file, or of the open folder if nothing is selected. */
    private void copySelectedPath() {
      File selected = entries.getSelectionModel().getSelectedItem();
      String path = selected == null ? currentDirectoryText() : selected.getAbsolutePath();
      ClipboardContent content = new ClipboardContent();
      content.putString(path);
      Clipboard.getSystemClipboard().setContent(content);
      status.setText("Copied: " + path);
    }

    private String currentDirectoryText() {
      return directory == null ? "" : directory.getAbsolutePath();
    }
  }
}
