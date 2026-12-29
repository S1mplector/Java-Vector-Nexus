package com.jvn.editor.ui;

import com.jvn.core.diagnostics.RunTelemetry;
import java.lang.ref.WeakReference;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * Shows speed and memory use of the game that was last started from the story map. It listens to the values
 * that {@link RunConsoleView} receives and doesn't ask the game itself. The console is only weakly referenced,
 * so its window can be released.
 */
final class StoryRuntimePane extends VBox {
  private final Label launch = new Label();
  private final Label frame = new Label();
  private final Label heap = new Label();
  private final Label images = new Label();
  private final Button inventory = new Button("Capture assets");
  private final Button inspector = new Button("Inspector");
  private final VBox caches = new VBox(6);
  private WeakReference<RunConsoleView> source = new WeakReference<>(null);
  /** Kept in a field, because {@link #observer} only refers to it weakly. */
  private final ChangeListener<RunTelemetry> listener = (obs, old, sample) -> render(sample);
  private final WeakChangeListener<RunTelemetry> observer = new WeakChangeListener<>(listener);

  /** Creates the panel without a game. */
  StoryRuntimePane() {
    var content = new VBox(5, launch, frame, heap, images, caches);
    content.setPadding(new Insets(6, 10, 6, 10));
    for (Label label : new Label[]{launch, frame, heap, images}) {
      label.setWrapText(true);
      label.getStyleClass().add(label == heap ? "sidebar-tool-section-title" : "sidebar-tool-summary");
    }
    var scroll = new ScrollPane(content);
    scroll.setFitToWidth(true);
    scroll.setMinHeight(0);
    scroll.getStyleClass().add("sidebar-tool-scroll");
    VBox.setVgrow(scroll, Priority.ALWAYS);
    inventory.setTooltip(new Tooltip("Capture all resident VN image keys and list project images outside the source caches"));
    images.setTooltip(new Tooltip("Estimated cache sizes may overlap with heap or each other. Entries include generated images."));
    inventory.setOnAction(e -> inspect(true));
    inspector.setOnAction(e -> inspect(false));
    var controls = new FlowPane(4, 4, inventory, inspector);
    controls.setPadding(new Insets(4, 8, 4, 8));
    getChildren().addAll(scroll, controls);
    detach();
  }

  /**
   * Shows the values of another game from now on.
   *
   * @param console console of the game
   * @param entry what was started, for the text
   */
  void observe(RunConsoleView console, String entry) {
    detach();
    source = new WeakReference<>(console);
    launch.setText("Launched from " + entry);
    console.gameSample().addListener(observer);
    render(console.gameSample().get());
  }

  /** Stops showing values. The panel then says how to start a game. */
  void detach() {
    var old = source.get();
    if (old != null) old.gameSample().removeListener(observer);
    source.clear();
    launch.setText("Run an arc or the project to inspect the game.");
    render(null);
  }

  /**
   * Opens the inspector of the console.
   *
   * @param capture whether to list the images that are in memory too
   */
  private void inspect(boolean capture) {
    var console = source.get();
    if (console != null) console.showInspector(capture);
  }

  /** Shows a set of values, or empties the panel for {@code null}. */
  private void render(RunTelemetry sample) {
    inventory.setDisable(sample == null);
    inspector.setDisable(sample == null);
    if (sample == null) {
      frame.setText(source.get() == null ? "" : "No live frame data");
      heap.setText("");
      images.setText("");
      caches.getChildren().clear();
      return;
    }
    var summary = StoryRuntimeSummary.of(sample);
    frame.setText(summary.frame());
    heap.setText(summary.heap());
    images.setText(summary.images());
    if (caches.getChildren().size() != sample.caches().size()) {
      caches.getChildren().clear();
      for (var cache : sample.caches()) {
        var row = new Label();
        row.setWrapText(true);
        row.setMinHeight(Region.USE_PREF_SIZE);
        row.getStyleClass().add("sidebar-tool-subtitle");
        caches.getChildren().add(row);
      }
    }
    int index = 0;
    for (var cache : sample.caches()) {
      var row = (Label) caches.getChildren().get(index++);
      String recent = cache.recentResident();
      row.setText(cache.name() + "  ·  " + StoryRuntimeSummary.size(cache.bytes())
          + "\n" + cache.entries() + " entries  ·  " + cache.hits() + " hits  ·  " + cache.misses() + " misses"
          + (recent == null || recent.isBlank() ? "" : "\nLatest   " + recent));
    }
  }
}
