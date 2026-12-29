package com.jvn.editor.ui;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Shows the latest log files of the editor, launcher and project, for developer mode. The panel starts
 * collapsed, and logs are only searched when it is opened or refreshed. It shows the end of a file and doesn't
 * follow later changes.
 */
public final class DeveloperLogPanel extends VBox {
  /** Number of bytes at the end of a file that are shown. */
  private static final long MAX_TAIL_BYTES = 160 * 1024L;
  private static final int MAX_LOG_FILES = 80;
  private static final DateTimeFormatter DISPLAY_TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

  private final Supplier<List<Path>> contextRootsSupplier;
  private final TitledPane titledPane;
  private final ComboBox<LogFile> fileSelector = new ComboBox<>();
  private final TextArea logText = new TextArea();
  private final Label statusLabel = new Label("Expand to refresh logs");
  private final Button refreshButton = new Button("Refresh", CssIcon.refresh("#d0d0d0"));
  private final Button copyButton = new Button("Copy");
  private final Button revealButton = new Button("Reveal");
  private final Button saveButton = new Button("Save Logs...");

  private Task<LogSnapshot> refreshTask;

  /**
   * Creates a collapsed panel.
   *
   * @param title title; a blank one becomes {@code Logs}
   * @param contextRootsSupplier gives the folders of the workspace and project to search. It is called on a
   *     background thread and may be {@code null}.
   */
  public DeveloperLogPanel(String title, Supplier<List<Path>> contextRootsSupplier) {
    this.contextRootsSupplier = contextRootsSupplier;
    getStyleClass().add("developer-log-panel");
    setFillWidth(true);
    setMaxWidth(Double.MAX_VALUE);

    fileSelector.setMaxWidth(Double.MAX_VALUE);
    fileSelector.setCellFactory(list -> createLogFileCell());
    fileSelector.setButtonCell(createLogFileCell());
    fileSelector.valueProperty().addListener((obs, oldValue, newValue) -> loadSelectedLog(newValue));

    refreshButton.setOnAction(e -> refresh());
    refreshButton.setTooltip(new Tooltip("Refresh the discovered log files"));
    copyButton.setOnAction(e -> copyVisibleLog());
    copyButton.setTooltip(new Tooltip("Copy the visible log text"));
    revealButton.setOnAction(e -> revealSelectedLog());
    revealButton.setTooltip(new Tooltip("Reveal the selected log file on disk"));
    saveButton.setOnAction(e -> saveDiagnosticsBundle());
    saveButton.setTooltip(new Tooltip("Save all discovered logs and diagnostics to a folder you choose"));

    HBox controls = new HBox(8, new Label("File"), fileSelector, refreshButton, copyButton, revealButton, saveButton);
    controls.setAlignment(Pos.CENTER_LEFT);
    controls.setPadding(new Insets(8, 10, 4, 10));
    HBox.setHgrow(fileSelector, Priority.ALWAYS);

    logText.setEditable(false);
    logText.setWrapText(false);
    logText.setPrefRowCount(8);
    logText.setMinHeight(120);
    logText.setStyle("-fx-font-family: 'Menlo', 'Consolas', 'monospace'; -fx-font-size: 11px;");
    VBox.setVgrow(logText, Priority.ALWAYS);

    statusLabel.getStyleClass().add("developer-log-status");
    statusLabel.setPadding(new Insets(0, 10, 8, 10));

    VBox content = new VBox(6, controls, logText, statusLabel);
    content.setFillWidth(true);
    content.setPadding(new Insets(0, 0, 6, 0));

    titledPane = new TitledPane(title == null || title.isBlank() ? "Logs" : title, content);
    titledPane.setExpanded(false);
    titledPane.setMaxWidth(Double.MAX_VALUE);
    titledPane.expandedProperty().addListener((obs, wasExpanded, isExpanded) -> {
      if (Boolean.TRUE.equals(isExpanded)) refresh();
    });
    getChildren().add(titledPane);
  }

  /**
   * Searches the logs again in the background and shows the selected one. Can be called from any thread.
   * Nothing happens while a search is running.
   */
  public void refresh() {
    if (!Platform.isFxApplicationThread()) {
      Platform.runLater(this::refresh);
      return;
    }
    if (refreshTask != null && refreshTask.isRunning()) return;
    statusLabel.setText("Scanning logs...");
    refreshTask = new Task<>() {
      @Override
      protected LogSnapshot call() {
        List<LogFile> files = discoverLogFiles();
        return new LogSnapshot(files);
      }
    };
    refreshTask.setOnSucceeded(e -> applySnapshot(refreshTask.getValue()));
    refreshTask.setOnFailed(e -> {
      Throwable failure = refreshTask.getException();
      statusLabel.setText("Log scan failed: " + safeMessage(failure));
      fileSelector.setItems(FXCollections.emptyObservableList());
      logText.clear();
    });
    Thread thread = new Thread(refreshTask, "jvn-developer-log-scan");
    thread.setDaemon(true);
    thread.start();
  }

  /**
   * Shows the files that were found and keeps the selection if the file still exists. Otherwise the latest one
   * is selected.
   */
  private void applySnapshot(LogSnapshot snapshot) {
    List<LogFile> files = snapshot == null ? List.of() : snapshot.files();
    LogFile previous = fileSelector.getValue();
    fileSelector.setItems(FXCollections.observableArrayList(files));
    LogFile next = findSameFile(files, previous);
    if (next == null && !files.isEmpty()) next = files.get(0);
    fileSelector.setValue(next);
    if (next == null) {
      logText.setText("No log-like files were found in the current workspace, project, or user log folders.");
      statusLabel.setText("No logs found");
      return;
    }
    loadSelectedLog(next);
  }

  /** Returns the logs that were changed last, latest first. Folders and files that can't be read are left out. */
  private List<LogFile> discoverLogFiles() {
    List<LogFile> files = new ArrayList<>();
    for (Path dir : candidateLogDirectories()) {
      if (dir == null || !Files.isDirectory(dir)) continue;
      try (var stream = Files.find(dir, 4,
          (path, attrs) -> attrs.isRegularFile() && isLogLike(path))) {
        stream.forEach(path -> {
          try {
            files.add(new LogFile(
                path.toAbsolutePath().normalize(),
                Files.getLastModifiedTime(path).toInstant(),
                Files.size(path)));
          } catch (Exception ignored) {
            // Skip files that disappear or cannot be statted while scanning.
          }
        });
      } catch (Exception ignored) {
        // A missing or unreadable log directory should not break the UI.
      }
    }
    return files.stream()
        .distinct()
        .sorted(Comparator
            .comparing(LogFile::modified).reversed()
            .thenComparing(file -> file.path().toString()))
        .limit(MAX_LOG_FILES)
        .toList();
  }

  /** Returns the folders that may contain logs. */
  private List<Path> candidateLogDirectories() {
    Set<Path> dirs = new LinkedHashSet<>();
    addLogDir(dirs, DeveloperDiagnosticsExporter.defaultUserLogDirectory());
    addContextRoot(dirs, Path.of(System.getProperty("user.dir", ".")));
    List<Path> roots = contextRootsSupplier == null ? List.of() : contextRootsSupplier.get();
    if (roots != null) {
      for (Path root : roots) {
        addContextRoot(dirs, root);
      }
    }
    return new ArrayList<>(dirs);
  }

  /** Adds the usual log folders of a workspace or project. */
  private static void addContextRoot(Set<Path> dirs, Path root) {
    if (root == null) return;
    Path normalized = root.toAbsolutePath().normalize();
    if (normalized.getFileName() != null
        && "logs".equalsIgnoreCase(normalized.getFileName().toString())) {
      addLogDir(dirs, normalized);
    }
    addLogDir(dirs, normalized.resolve(".jvn").resolve("logs"));
    addLogDir(dirs, normalized.resolve("logs"));
    addLogDir(dirs, normalized.resolve("build").resolve("tmp"));
    addLogDir(dirs, normalized.resolve(".jvn-gradle-user-home").resolve("daemon"));
  }

  /** Adds a folder unless it is already in the set. */
  private static void addLogDir(Set<Path> dirs, Path dir) {
    if (dir == null) return;
    dirs.add(dir.toAbsolutePath().normalize());
  }

  /** Returns whether a file looks like a log, by the end of its name or the word {@code crash}. */
  private static boolean isLogLike(Path path) {
    if (path == null || path.getFileName() == null) return false;
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".log")
        || name.endsWith(".out")
        || name.endsWith(".err")
        || name.endsWith(".txt")
        || name.contains("crash");
  }

  /** Shows a file, which is read on the calling thread. {@code null} disables the buttons that need a file. */
  private void loadSelectedLog(LogFile file) {
    if (file == null) {
      revealButton.setDisable(true);
      copyButton.setDisable(true);
      return;
    }
    try {
      logText.setText(readTail(file.path()));
      logText.positionCaret(logText.getLength());
      revealButton.setDisable(false);
      copyButton.setDisable(false);
      statusLabel.setText(file.statusText());
    } catch (Exception ex) {
      logText.setText("Could not read log:\n" + file.path() + "\n\n" + safeMessage(ex));
      statusLabel.setText("Read failed: " + file.path().getFileName());
    }
  }

  /** Reads the end of a file, with a note if the beginning is missing. */
  private static String readTail(Path path) throws Exception {
    long size = Files.size(path);
    long offset = Math.max(0L, size - MAX_TAIL_BYTES);
    try (InputStream in = Files.newInputStream(path)) {
      if (offset > 0) in.skipNBytes(offset);
      byte[] data = in.readAllBytes();
      String text = new String(data, StandardCharsets.UTF_8);
      if (offset > 0) {
        return "[showing last " + MAX_TAIL_BYTES / 1024 + " KB]\n\n" + text;
      }
      return text;
    }
  }

  private void copyVisibleLog() {
    ClipboardContent content = new ClipboardContent();
    content.putString(logText.getText() == null ? "" : logText.getText());
    Clipboard.getSystemClipboard().setContent(content);
    statusLabel.setText("Copied visible log text");
  }

  private void revealSelectedLog() {
    LogFile file = fileSelector.getValue();
    if (file == null || file.path().getParent() == null) return;
    if (EditorPathExplorer.show(getScene() == null ? null : getScene().getWindow(), file.path().toFile())) {
      statusLabel.setText("Revealed log file");
    } else {
      statusLabel.setText("Could not reveal log file");
    }
  }

  /** Lets the user save all logs, see {@link DeveloperDiagnosticsExporter}. */
  private void saveDiagnosticsBundle() {
    DeveloperDiagnosticsExporter.chooseAndExport(
        getScene() == null ? null : getScene().getWindow(),
        "JVN Developer Logs",
        contextRootsSupplier);
  }

  /** Creates a list entry with name and time of a log. */
  private static ListCell<LogFile> createLogFileCell() {
    return new ListCell<>() {
      @Override
      protected void updateItem(LogFile item, boolean empty) {
        super.updateItem(item, empty);
        setText(empty || item == null ? "" : item.displayText());
      }
    };
  }

  /** Returns the entry for the same file in a new list, or {@code null}. */
  private static LogFile findSameFile(List<LogFile> files, LogFile previous) {
    if (previous == null) return null;
    for (LogFile file : files) {
      if (file.path().equals(previous.path())) return file;
    }
    return null;
  }

  /** Returns the message of an exception, or the name of its class if it has none. */
  private static String safeMessage(Throwable ex) {
    if (ex == null) return "Unknown error";
    String message = ex.getMessage();
    return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message.trim();
  }

  /**
   * The logs that a search has found.
   *
   * @param files the files, latest first
   */
  private record LogSnapshot(List<LogFile> files) {}

  /**
   * A log file.
   *
   * @param path the file
   * @param modified time of its last change
   * @param size size in bytes
   */
  private record LogFile(Path path, Instant modified, long size) {
    private String displayText() {
      return path.getFileName() + " - " + DISPLAY_TIME.format(modified);
    }

    private String statusText() {
      return path + " (" + ByteSizes.precise(size) + ", modified " + DISPLAY_TIME.format(modified) + ")";
    }

  }
}
