package com.jvn.editor.ui;

import com.jvn.editor.ui.StoryTimelineView.Arc;
import com.jvn.editor.ui.StoryTimelineView.Link;
import java.util.*;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;

/**
 * Two lists beside the story map: {@link #focus} with the connections of the selected arc or the arcs that
 * match the search, and {@link #routes} with paths and other results of {@link StoryRoutes}. A click on an
 * entry, or Enter, moves the map to that arc. {@link StoryTimelineView} places both panels and calls
 * {@link #refresh} when the map changes.
 */
final class StoryExplorer {
  /**
   * An entry of a list.
   *
   * @param marker sign or number at the left
   * @param name name of the arc
   * @param detail text below the name
   */
  private record Row(String marker, String name, String detail) {}
  private final Label current = label("sidebar-tool-section-title");
  private final Label context = label("sidebar-tool-subtitle");
  private final Label summary = label("sidebar-tool-summary");
  private final ComboBox<String> start = new ComboBox<>();
  private final ComboBox<StoryRoutes.Mode> mode = new ComboBox<>();
  private final ListView<Row> neighbors = new ListView<>();
  private final ListView<Row> results = new ListView<>();
  /** Panel with the connections of the selected arc, or the matching arcs. */
  final VBox focus = new VBox(4, current, context, neighbors);
  /** Panel with the routes. */
  final VBox routes = new VBox(5);
  private final StoryGraphPane graph;
  private StoryRoutes model = new StoryRoutes(List.of(), List.of());
  /** Name of the selected arc, or {@code null}. */
  private String selected;
  private String query = "";
  /** Cluster whose arcs are shown, or {@code null} for all. */
  private String cluster;
  /** Whether the arcs are being replaced, so that changes in the start field don't cause a new analysis. */
  private boolean refreshing;
  /** Whether the map marks the result. */
  private boolean analyzing;

  /**
   * Creates the panels without arcs.
   *
   * @param graph the map, which knows the topics and marks the results
   * @param navigate receives the arc that the user has chosen
   */
  StoryExplorer(StoryGraphPane graph, Consumer<Arc> navigate) {
    this.graph = graph;
    focus.setPadding(new Insets(8, 10, 4, 10));
    routes.setPadding(new Insets(6, 10, 4, 10));
    for (ListView<Row> list : List.of(neighbors, results)) {
      list.getStyleClass().add("timeline-list");
      list.setMinSize(0, 0);
      VBox.setVgrow(list, Priority.ALWAYS);
      list.setCellFactory(view -> new ListCell<>() {
        private final Label marker = label("story-step");
        private final Label name = label("sidebar-tool-section-title");
        private final Label detail = label("sidebar-tool-subtitle");
        private final VBox body = new VBox(2, name, detail);
        private final HBox row = new HBox(8, marker, body);
        {
          row.setAlignment(Pos.CENTER_LEFT);
          body.setMinWidth(0);
          HBox.setHgrow(body, Priority.ALWAYS);
          row.prefWidthProperty().bind(view.widthProperty().subtract(36));
          setOnMouseClicked(e -> {
            if (!isEmpty() && e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 1)
              navigate.accept(model.nodes.get(getItem().name()));
          });
        }
        @Override protected void updateItem(Row item, boolean empty) {
          super.updateItem(item, empty);
          if (empty || item == null) { setGraphic(null); setTooltip(null); return; }
          var direction = switch (item.marker()) {
            case "←" -> CssIcon.arrowLeft();
            case "→", "›" -> CssIcon.arrowRight();
            default -> null;
          };
          marker.setGraphic(direction);
          marker.setText(direction == null ? item.marker() : "");
          marker.setAccessibleText(item.marker());
          name.setText(graph.topics.title(item.name()));
          detail.setText(list == neighbors ? graph.topics.details(item.name(), item.detail()) : item.detail());
          setTooltip(new Tooltip(item.name() + "\n" + item.detail()));
          setGraphic(row);
        }
      });
      list.setOnKeyPressed(e -> {
        Row row = list.getSelectionModel().getSelectedItem();
        if (row != null && e.getCode() == KeyCode.ENTER) navigate.accept(model.nodes.get(row.name()));
      });
    }
    start.setAccessibleText("Route start");
    mode.setAccessibleText("Map analysis");
    mode.getItems().setAll(StoryRoutes.Mode.values());
    mode.setValue(StoryRoutes.Mode.PATH);
    for (ComboBox<?> field : List.of(start, mode)) {
      field.setMinWidth(0);
      field.setMaxWidth(Double.MAX_VALUE);
      HBox.setHgrow(field, Priority.ALWAYS);
      field.setOnAction(e -> updateRoutes());
    }
    var from = new Label("From");
    from.setLabelFor(start);
    var controls = new HBox(5, from, start, mode);
    controls.setAlignment(Pos.CENTER_LEFT);
    routes.getChildren().addAll(controls, summary, results);
    results.setPlaceholder(new Label("No matching arcs"));
    summary.setWrapText(true);
    neighbors.setAccessibleText("Arc connections");
    results.setAccessibleText("Route results");
    current.setMinHeight(Region.USE_PREF_SIZE);
    context.setMinHeight(Region.USE_PREF_SIZE);
  }

  /** Creates a label that may get narrower than its text. */
  private static Label label(String style) {
    var label = new Label();
    label.getStyleClass().add(style);
    label.setMinWidth(0);
    return label;
  }

  /**
   * Returns the arc where the story starts, see {@link StoryRoutes#entry()}, or {@code null} if there are no
   * arcs.
   */
  Arc entry() { return model.nodes.get(model.entry()); }

  /** Goes back to the shortest path from the story's start, for a new project. */
  void reset() { start.setValue(null); mode.setValue(StoryRoutes.Mode.PATH); }

  /**
   * Shows the arcs and links of the map. The start of the route stays if that arc still exists.
   *
   * @param selection selected arc, or {@code null}
   */
  void refresh(List<Arc> arcs, List<Link> links, Arc selection) {
    refreshing = true;
    model = new StoryRoutes(arcs, links);
    String origin = start.getValue();
    start.getItems().setAll(model.nodes.keySet());
    start.setValue(model.nodes.containsKey(origin) ? origin : model.entry());
    refreshing = false;
    select(selection);
  }

  /**
   * Shows the connections of an arc and makes it the destination of the route.
   *
   * @param arc the arc, or {@code null} for none
   */
  void select(Arc arc) {
    selected = arc == null ? null : arc.name;
    updateNeighbors();
    updateRoutes();
  }

  /**
   * Lists the arcs that match a search instead of the connections of the selected one. A blank text without a
   * cluster ends this.
   *
   * @param text search text; may be {@code null}
   * @param cluster name of a cluster, or {@code null} for all
   */
  void filter(String text, String cluster) {
    this.query = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
    this.cluster = cluster;
    updateNeighbors();
  }

  /** Fills the list in {@link #focus}. If the selected arc is in it, it is marked there. */
  private void updateNeighbors() {
    Arc arc = model.nodes.get(selected);
    var rows = new ArrayList<Row>();
    boolean filtered = !query.isEmpty() || cluster != null || graph.topics.filtered();
    if (filtered || arc == null) {
      current.setText(filtered ? "Matching arcs" : "Choose an arc");
      for (Arc a : model.nodes.values()) {
        if (!graph.topics.includes(a.name)) continue;
        if (cluster != null && !cluster.equals(a.cluster)) continue;
        if (!query.isEmpty() && !graph.matchesHighlight(a)) continue;
        rows.add(new Row("›", a.name, script(a)));
      }
      context.setText(rows.size() + " of " + model.nodes.size() + " arcs");
    } else {
      var in = model.previous.get(selected);
      var out = model.next.get(selected);
      current.setText(selected + "   ·   " + in.size() + " in   /   " + out.size() + " out");
      context.setText(script(arc));
      for (Link link : out) rows.add(new Row("→", link.toArc, transition(link)));
      for (Link link : in) rows.add(new Row("←", link.fromArc, transition(link)));
    }
    current.setTooltip(new Tooltip(current.getText() + "\n" + context.getText()));
    neighbors.setPlaceholder(new Label(filtered ? "No matches" : "No mapped connections"));
    neighbors.getItems().setAll(rows);
    if (!rows.isEmpty()) {
      int index = 0;
      while (index < rows.size() && !rows.get(index).name().equals(selected)) index++;
      if (index < rows.size()) neighbors.getSelectionModel().select(index);
      neighbors.scrollTo(index < rows.size() ? index : 0);
    }
  }

  /** Returns the script of an arc and the label at which it starts. */
  private static String script(Arc arc) {
    return Objects.toString(arc.script, "") + (arc.entryLabel == null || arc.entryLabel.isBlank() ? "" : "  ·  @" + arc.entryLabel);
  }

  /** Returns the labels that a link connects. */
  private String transition(Link link) {
    String target = link.toLabel;
    if (target == null || target.isBlank()) target = model.nodes.get(link.toArc).entryLabel;
    return (link.fromLabel == null || link.fromLabel.isBlank() ? "Transition" : "@" + link.fromLabel)
        + " → " + (target == null || target.isBlank() ? "entry" : "@" + target);
  }

  /**
   * Analyzes the map from the chosen start and fills the list in {@link #routes}. The start field is disabled
   * for results that don't depend on it.
   */
  private void updateRoutes() {
    if (refreshing) return;
    var kind = mode.getValue();
    boolean path = kind == StoryRoutes.Mode.PATH;
    start.setDisable(!path && kind != StoryRoutes.Mode.UNREACHABLE && kind != StoryRoutes.Mode.TRAPPED);
    var result = model.analyze(kind, start.getValue(), selected);
    var rows = new ArrayList<Row>();
    for (String name : result.names()) {
      int i = rows.size();
      String detail = path && i > 0 ? transition(result.steps().get(i - 1)) : script(model.nodes.get(name));
      rows.add(new Row(path ? Integer.toString(i + 1) : "›", name, detail));
    }
    String message = switch (kind) {
      case PATH -> selected == null ? "Select a destination arc" : rows.isEmpty() ? "No mapped path to " + selected
          : result.steps().isEmpty() ? "Select another arc to trace a path" : result.steps().size() + (result.steps().size() == 1 ? " hop to " : " hops to ") + selected;
      case BRANCH -> "arcs with multiple outgoing links";
      case MERGE -> "arcs with multiple incoming links";
      case END -> "arcs without outgoing links";
      case UNREACHABLE -> "arcs outside the start’s reach";
      case TRAPPED -> "reachable arcs with no route to a map end";
    };
    summary.setText(path ? message : rows.size() + " " + message);
    results.getItems().setAll(rows);
    if (!rows.isEmpty()) results.scrollTo(0);
    graph.showRoute(analyzing && (!path || !result.steps().isEmpty()) ? result : null);
  }

  /** Sets whether the map marks the result. */
  void showAnalysis(boolean active) {
    analyzing = active;
    if (active) updateRoutes();
    else graph.showRoute(null);
  }
}
