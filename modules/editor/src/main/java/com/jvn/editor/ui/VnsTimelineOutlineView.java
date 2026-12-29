package com.jvn.editor.ui;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import com.jvn.core.assets.AsyncAssetLoader;

/**
 * Lists the timelines of the open story script with their lines and approximate length. They can be searched,
 * opened in the editor and copied. {@link VnsCodeEditor#computeTimelineOutlineEntries()} finds them.
 */
public class VnsTimelineOutlineView extends BorderPane {
  private final Label titleLabel = new Label("Timeline Outline");
  private final Label fileLabel = new Label("No active file");
  private final Label summaryLabel = new Label("Open a .vns script to see its timeline blocks.");
  private final Label placeholderLabel = new Label("Open a .vns script to see its timeline blocks.");
  private final ListView<OutlineRow> listView = new ListView<>();

  /** All timelines of the script; the list shows those that match the search. */
  private final List<OutlineRow> rows = new ArrayList<>();
  private final PauseTransition refreshDebounce = new PauseTransition(Duration.millis(300));
  /** Number of the latest request. Results of older ones are dropped. */
  private final AtomicLong generation = new AtomicLong();
  private boolean hasActiveFile;
  private Consumer<Integer> onOpenLine;
  private final javafx.scene.control.TextField filter = new javafx.scene.control.TextField();
  private File activeFile;
  /** The script when the timelines were read. Their positions refer to it. */
  private String lastText = "";
  /** Receives what is copied. Tests replace it. */
  private Consumer<ClipboardContent> copyTarget = content -> Clipboard.getSystemClipboard().setContent(content);

  /** Creates the panel without a script. */
  public VnsTimelineOutlineView() {
    getStyleClass().addAll("vns-timeline-outline-root", "sidebar-tool-root");
    titleLabel.getStyleClass().addAll("vns-timeline-outline-title", "sidebar-tool-title");
    fileLabel.getStyleClass().addAll("vns-timeline-outline-file", "sidebar-tool-subtitle");
    summaryLabel.getStyleClass().addAll("vns-timeline-outline-summary", "sidebar-tool-summary");
    summaryLabel.setWrapText(true);

    placeholderLabel.getStyleClass().add("vns-timeline-outline-placeholder");
    placeholderLabel.setWrapText(true);
    listView.setPlaceholder(placeholderLabel);
    listView.getStyleClass().add("vns-timeline-outline-list");
    listView.setCellFactory(lv -> new OutlineCell());
    listView.setOnMouseClicked(e -> {
      if (e.getClickCount() < 2) return;
      openSelectedRow();
    });
    listView.setOnKeyPressed(e -> {
      if (e.isShortcutDown() && e.getCode() == KeyCode.C) {
        copySelectedBlock();
        e.consume();
      } else if (e.getCode() == KeyCode.ENTER) {
        openSelectedRow();
        e.consume();
      }
    });
    installRowContextMenu();

    HBox titleRow = SidebarToolLayout.heading(titleLabel, SidebarToolHelp.button(this, "Timeline Outline", """
        Lists every timeline { ... } block found in the active .vns script, in \
document order, with its line range and approximate duration.

Double-click or press Enter on an entry to scroll the editor to that \
timeline block's start line. The list refreshes automatically a short \
while after you stop typing, so duration parsing never blocks editing."""));
    titleRow.getStyleClass().add("vns-timeline-outline-title-row");

    SidebarToolLayout.filter(this, filter, "Find action, text or line");
    SidebarToolLayout.navigate(filter, listView, this::openSelectedRow);
    filter.textProperty().addListener((o, old, value) -> applyFilter());
    var copy = new javafx.scene.control.Button("Copy block");
    copy.disableProperty().bind(listView.getSelectionModel().selectedItemProperty().isNull());
    copy.setOnAction(e -> copySelectedBlock());
    VBox header = SidebarToolLayout.header(titleRow, fileLabel, summaryLabel, new SidebarToolLayout.FilterRow(filter, copy));

    setTop(header);
    setCenter(listView);
    setPadding(new Insets(0));
  }

  /** Sets what opens a line of the script. It receives the line counted from 1. */
  public void setOnOpenLine(Consumer<Integer> onOpenLine) {
    this.onOpenLine = onOpenLine;
  }

  /** Empties the panel and drops a refresh that is still running. */
  public void clear() {
    refreshDebounce.stop();
    activeFile = null;
    hasActiveFile = false;
    lastText = "";
    filter.clear();
    generation.incrementAndGet();
    fileLabel.setText("No active file");
    fileLabel.setTooltip(null);
    summaryLabel.setText("Open a .vns script to see its timeline blocks.");
    rows.clear();
    listView.getItems().clear();
    updatePlaceholder();
  }

  /**
   * Reads the timelines again after a short pause in typing. Lengths are computed on a background thread. Call
   * it on the JavaFX thread; it may be called for every key.
   *
   * @param scriptFile the script. Another one than before empties the list and the search at once.
   * @param editor its editor. If either is {@code null}, the panel is emptied.
   */
  public void scheduleRefresh(File scriptFile, VnsCodeEditor editor) {
    if (scriptFile == null || editor == null) {
      clear();
      return;
    }
    if (!scriptFile.equals(activeFile)) {
      clear();
      activeFile = scriptFile;
    }
    hasActiveFile = true;
    fileLabel.setText(scriptFile.getName());
    fileLabel.setTooltip(new javafx.scene.control.Tooltip(scriptFile.getAbsolutePath()));

    long gen = generation.incrementAndGet();
    refreshDebounce.setOnFinished(e -> runRefresh(gen, editor));
    refreshDebounce.playFromStart();
  }

  /**
   * Reads the timelines, computes their lengths in the background and shows them unless there is a newer
   * request.
   */
  private void runRefresh(long gen, VnsCodeEditor editor) {
    List<VnsCodeEditor.TimelineOutlineEntry> entries = editor.computeTimelineOutlineEntries();
    String text = editor.getText();
    AsyncAssetLoader.getExecutor().execute(() -> {
      List<OutlineRow> computed = new ArrayList<>();
      for (VnsCodeEditor.TimelineOutlineEntry entry : entries) {
        if (generation.get() != gen) return;
        String block = safeSubstring(text, entry.startOffset(), entry.endOffset());
        String duration = VnsCodeEditor.formatTimelineOutlineDuration(block);
        computed.add(new OutlineRow(entry, duration, preview(block)));
      }
      if (generation.get() != gen) return;
      Platform.runLater(() -> {
        if (generation.get() != gen) return;
        lastText = text;
        applyRows(computed);
      });
    });
  }

  /** Returns a part of a text, with both ends limited to the text. */
  private static String safeSubstring(String text, int start, int end) {
    if (text == null) return "";
    int len = text.length();
    int s = Math.max(0, Math.min(start, len));
    int en = Math.max(s, Math.min(end, len));
    return text.substring(s, en);
  }

  /** Replaces all timelines. */
  private void applyRows(List<OutlineRow> computed) {
    rows.clear();
    rows.addAll(computed);
    applyFilter();
  }

  /**
   * Shows the timelines that match the search and keeps the selection if possible. The search looks at the
   * lines, the length and the whole code.
   */
  private void applyFilter() {
    String query = filter.getText().strip().toLowerCase(java.util.Locale.ROOT);
    var selected = listView.getSelectionModel().getSelectedItem();
    var visible = rows.stream().filter(row -> {
      var entry = row.entry();
      return query.isEmpty() || ("L" + entry.oneBasedStartLine() + " L" + entry.oneBasedEndLine()
          + " " + row.duration() + " " + safeSubstring(lastText, entry.startOffset(), entry.endOffset()))
          .toLowerCase(java.util.Locale.ROOT).contains(query);
    }).toList();
    listView.getItems().setAll(visible);
    if (selected != null && visible.contains(selected)) listView.getSelectionModel().select(selected);
    else if (!query.isEmpty()) listView.getSelectionModel().selectFirst();
    if (!hasActiveFile) return;
    if (!query.isEmpty()) {
      summaryLabel.setText(visible.size() + " of " + rows.size() + " blocks");
      placeholderLabel.setText("No matching blocks. Press Esc to clear the search.");
      return;
    }
    summaryLabel.setText(rows.isEmpty()
        ? "No timeline blocks found."
        : rows.size() + (rows.size() == 1 ? " timeline block" : " timeline blocks"));
    updatePlaceholder();
  }

  /** Sets the text for an empty list. */
  private void updatePlaceholder() {
    if (!hasActiveFile) {
      placeholderLabel.setText("Open a .vns script to see its timeline blocks.");
      return;
    }
    placeholderLabel.setText("No timeline blocks found in this script.");
  }

  /** Opens the selected timeline in the editor. */
  private void openSelectedRow() {
    OutlineRow row = listView.getSelectionModel().getSelectedItem();
    if (row == null || onOpenLine == null) return;
    onOpenLine.accept(row.entry().oneBasedStartLine());
  }

  /**
   * Context menu for "Copy Timeline Block", so the block can be
   * copied without manually selecting hundreds of lines in the editor.
   * Selects the row under the cursor first so right-clicking an unselected
   * row still copies the right block.
   */
  private void installRowContextMenu() {
    MenuItem copyItem = new MenuItem("Copy Timeline Block");
    copyItem.setOnAction(e -> copySelectedBlock());
    ContextMenu menu = new ContextMenu(copyItem);
    listView.setContextMenu(menu);
    listView.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
      if (!e.isSecondaryButtonDown()) return;
      OutlineCell cell = findCellFromTarget(e.getTarget());
      if (cell != null && cell.getItem() != null) {
        listView.getSelectionModel().select(cell.getItem());
      }
    });
    copyItem.disableProperty().bind(
        listView.getSelectionModel().selectedItemProperty().isNull());
  }

  /** Returns the entry of the list to which a clicked element belongs, or {@code null}. */
  private static OutlineCell findCellFromTarget(javafx.event.EventTarget target) {
    javafx.scene.Node node = target instanceof javafx.scene.Node n ? n : null;
    while (node != null) {
      if (node instanceof OutlineCell cell) return cell;
      node = node.getParent();
    }
    return null;
  }

  /** Test-only hook that copies to {@code target}, so that tests leave the real clipboard alone. */
  void copySelectedBlockForTest(Consumer<ClipboardContent> target) {
    copyTarget = target;
    copySelectedBlock();
  }

  /** Test-only synchronous refresh, bypassing the debounce and background executor for determinism. */
  void refreshSynchronouslyForTest(VnsCodeEditor editor) {
    hasActiveFile = true;
    List<VnsCodeEditor.TimelineOutlineEntry> entries = editor.computeTimelineOutlineEntries();
    String text = editor.getText();
    lastText = text;
    List<OutlineRow> computed = new ArrayList<>();
    for (VnsCodeEditor.TimelineOutlineEntry entry : entries) {
      String block = safeSubstring(text, entry.startOffset(), entry.endOffset());
      computed.add(new OutlineRow(entry, VnsCodeEditor.formatTimelineOutlineDuration(block), preview(block)));
    }
    applyRows(computed);
  }

  /** Test-only hook to select a row by index before triggering the copy action. */
  void selectRowForTest(int index) {
    listView.getSelectionModel().select(index);
  }

  /** Copies the code of the selected timeline. */
  private void copySelectedBlock() {
    int selectedIndex = listView.getSelectionModel().getSelectedIndex();
    OutlineRow row = listView.getSelectionModel().getSelectedItem();
    if (row == null) return;
    VnsCodeEditor.TimelineOutlineEntry entry = row.entry();
    String block = safeSubstring(lastText, entry.startOffset(), entry.endOffset());
    ClipboardContent content = new ClipboardContent();
    content.putString(block);
    copyTarget.accept(content);
    showCopyFeedback(selectedIndex, entry.oneBasedStartLine(), entry.oneBasedEndLine());
  }

  /** Shows for a moment below an entry that it was copied. */
  private void showCopyFeedback(int rowIndex, int startLine, int endLine) {
    Window window = getScene() == null ? null : getScene().getWindow();
    if (window == null) return;
    OutlineCell cell = findCellAtIndex(rowIndex);
    javafx.geometry.Point2D anchor = cell != null
        ? cell.localToScreen(cell.getWidth() * 0.5, cell.getHeight())
        : listView.localToScreen(listView.getWidth() * 0.5, 24);
    if (anchor == null) return;
    Tooltip tip = new Tooltip("Copied L" + startLine + "–" + endLine + " to clipboard");
    tip.getStyleClass().add("vns-timeline-outline-copy-tooltip");
    tip.show(window, anchor.getX(), anchor.getY());
    PauseTransition hide = new PauseTransition(Duration.millis(1500));
    hide.setOnFinished(e -> tip.hide());
    hide.play();
  }

  /** Returns the visible entry at an index, or {@code null}. */
  private OutlineCell findCellAtIndex(int index) {
    for (javafx.scene.Node node : listView.lookupAll(".vns-timeline-outline-list-cell")) {
      if (node instanceof OutlineCell cell && cell.getIndex() == index) return cell;
    }
    return null;
  }

  /** Returns the first line of code within a timeline, without an opening brace at its end. */
  private static String preview(String block) {
    return block.substring(block.indexOf('{') + 1).lines().map(String::strip)
        .filter(line -> !line.isBlank() && !line.equals("}")).findFirst().orElse("")
        .replaceFirst("\\s*\\{$", "");
  }

  /**
   * An entry of the list.
   *
   * @param entry place of the timeline in the script
   * @param duration length as text, or {@code null} if it isn't known
   * @param preview first line of its code
   */
  private record OutlineRow(VnsCodeEditor.TimelineOutlineEntry entry, String duration, String preview) {}

  /** Shows an entry with lines, length and first action. */
  private static final class OutlineCell extends ListCell<OutlineRow> {
    private final Label locationLabel = new Label();
    private final Label durationLabel = new Label();
    private final Label action = new Label();
    private final VBox content = new VBox(3, new HBox(8, locationLabel, durationLabel), action);

    private OutlineCell() {
      locationLabel.getStyleClass().add("vns-timeline-outline-location");
      durationLabel.getStyleClass().add("vns-timeline-outline-duration");
      action.getStyleClass().add("sidebar-tool-subtitle");
      action.setMinWidth(0);
      content.maxWidthProperty().bind(widthProperty().subtract(24));
      content.setAlignment(Pos.CENTER_LEFT);
      content.getStyleClass().add("vns-timeline-outline-row");
      HBox.setHgrow(locationLabel, Priority.ALWAYS);
    }

    @Override
    protected void updateItem(OutlineRow item, boolean empty) {
      super.updateItem(item, empty);
      if (empty || item == null) {
        setText(null);
        setGraphic(null);
        getStyleClass().remove("vns-timeline-outline-list-cell");
        return;
      }
      if (!getStyleClass().contains("vns-timeline-outline-list-cell")) {
        getStyleClass().add("vns-timeline-outline-list-cell");
      }
      action.setText(item.preview());
      action.setManaged(!item.preview().isEmpty());
      locationLabel.setText("L" + item.entry().oneBasedStartLine() + "–" + item.entry().oneBasedEndLine());
      durationLabel.setText("~" + (item.duration() == null ? "duration unavailable" : item.duration()));
      setText(null);
      setGraphic(content);
    }
  }
}
