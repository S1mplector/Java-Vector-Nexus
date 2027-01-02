package com.jvn.fx.vn;

import com.jvn.fx.ui.PaintedIcons;
import com.jvn.core.assets.AssetType;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.ui.AeroGlass;
import com.jvn.fx.ui.ProjectFontResolver;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.CubicCurve;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import org.slf4j.LoggerFactory;

/**
 * Shows a project-authored choice map over the VN canvas. Routes still run through VNS.
 *
 * <p>The player and the editor's preview place this above the canvas and call {@link #sync} regularly. It
 * appears by itself while the story is at a choice that the map contains, and hides otherwise. The map can be
 * moved and zoomed, has a search field and shows which lessons are done.
 *
 * <p>The lessons are at the outer edges and the title is in the middle. The first half of the branches is on
 * the left and the other one on the right. See {@link VnTopicMap} for the contents.
 */
public final class VnTopicMapView extends StackPane {
  /** Width of the map before zooming, in pixels. Maps with more levels are wider. */
  private double mapWidth;
  private static final double GROUP_WIDTH = 192;
  private static final double GROUP_HEIGHT = 64;
  private static final double BRANCH_HEIGHT = 72;
  private static final double GROUP_GAP = 18;
  private static final double TOPIC_HEIGHT = 60;
  private static final double ROW_STEP = 70;
  private static final double TOPIC_WIDTH = 238;
  private static final double MIN_ZOOM = 0.26;
  private static final double MAX_ZOOM = 2.4;
  private static final double ZOOM_STEP = 1.24;
  private static final PseudoClass SEARCH_MATCH = PseudoClass.getPseudoClass("search-match");
  private static final PseudoClass SEARCH_EXCLUDED = PseudoClass.getPseudoClass("search-excluded");
  private final BorderPane board = new BorderPane();
  private final ScrollPane scroll = new ScrollPane();
  private final Pane graph = new Pane();
  private final Scale zoom = new Scale(1, 1);
  private final Button fit = new Button("Fit map");
  private final Label help = new Label();
  private boolean painted;
  private static final Map<Color, String> WASHES = Map.of(
      Color.web("#C67562"), "clay", Color.web("#BD8C3E"), "honey",
      Color.web("#398F95"), "tide", Color.web("#598454"), "fern",
      Color.web("#577CAE"), "sky", Color.web("#9071B1"), "iris");
  private final Label title = new Label();
  private final Label progress = new Label();
  private final Label zoomLabel = new Label();
  private final TextField search = new TextField();
  private final MenuButton searchResults = new MenuButton("Matches");
  private final Map<String, Image> images = new HashMap<>();
  private final Map<VnTopicMap.Lesson, Button> topicButtons = new HashMap<>();
  private final Map<VnTopicMap.Branch, Button> branchButtons = new HashMap<>();
  private final Map<String, Button> groupButtons = new HashMap<>();
  /** Called after the player has chosen something. */
  private final Runnable onSelect;
  private final Button manual = new Button("Engine reference", PaintedIcons.view("external-link", 14));
  private final MenuButton branchPicker = new MenuButton("Focus a branch");
  private final Button fullscreen = new Button("Full screen");
  private final Button options = new Button("Progress and motion");
  private final Button exit = new Button("Return to title");
  private File project;
  private String mapPath;
  private VnTopicMap map;
  private VnScene activeScene;
  private VnNode activeNode;
  private MenuTheme theme = MenuTheme.defaults();

  /**
   * Creates a hidden view.
   *
   * @param onSelect run after the player has chosen something and the story has moved on
   */
  public VnTopicMapView(Runnable onSelect) {
    this.onSelect = onSelect;
    setVisible(false);
    managedProperty().bind(visibleProperty());
    setMinSize(0, 0);
    board.getStyleClass().add("vn-topic-map");
    getChildren().add(board);
    fullscreen.textProperty().bind(sceneProperty().flatMap(Scene::windowProperty)
        .flatMap(window -> window instanceof Stage stage ? stage.fullScreenProperty().asObject() : null)
        .map(full -> full ? "Exit full screen" : "Full screen").orElse("Full screen"));

    Group world = new Group(graph);
    world.getTransforms().add(zoom);
    Group content = new Group(world);
    scroll.setContent(content);
    // A tall branch can fit vertically before it fills the width of the window.
    content.translateXProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
        () -> painted ? Math.max(0, (scroll.getViewportBounds().getWidth()
            - content.getLayoutBounds().getWidth()) / 2) : 0,
        scroll.viewportBoundsProperty(), content.layoutBoundsProperty()));
    scroll.setPannable(true);
    graph.setPickOnBounds(true);
    scroll.setMinSize(0, 0);
    scroll.setFocusTraversable(false);
    scroll.addEventFilter(ScrollEvent.SCROLL, event -> {
      if (event.getDeltaY() == 0 || (painted && !event.isShortcutDown())) return;
      if (!event.isInertia()) {
        zoomAtPointer(zoom.getX() * Math.exp(event.getDeltaY() * 0.003), event.getSceneX(), event.getSceneY());
      }
      event.consume();
    });
    scroll.addEventFilter(ZoomEvent.ZOOM, event -> {
      zoomAtPointer(zoom.getX() * event.getZoomFactor(), event.getSceneX(), event.getSceneY());
      event.consume();
    });
    board.setCenter(scroll);

    title.getStyleClass().add("topic-map-title");
    progress.getStyleClass().add("topic-map-progress");
    search.setPromptText("Find a lesson");
    search.setAccessibleText("Find a lesson on the topic map");
    search.getStyleClass().add("topic-map-search");
    search.setPrefColumnCount(22);
    search.textProperty().addListener((obs, previous, current) -> updateSearch());
    search.setOnAction(event -> {
      var matches = searchResults.getItems();
      if (matches.size() == 1) matches.getFirst().fire();
      else if (!matches.isEmpty()) searchResults.show();
    });
    searchResults.getStyleClass().add("topic-map-search-results");
    searchResults.setDisable(true);
    FlowPane searchRow = new FlowPane(8, 6, search, searchResults);
    VBox heading = new VBox(5, title, progress, searchRow);
    heading.getStyleClass().add("topic-map-heading");
    board.setTop(heading);

    Button out = new Button("−", PaintedIcons.view("zoom-out", 16));
    out.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
    out.setAccessibleText("Zoom out");
    out.disableProperty().bind(board.centerProperty().isNotEqualTo(scroll));
    out.setOnAction(event -> zoomCentered(zoom.getX() / ZOOM_STEP));
    Button in = new Button("+", PaintedIcons.view("zoom-in", 16));
    in.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
    in.setAccessibleText("Zoom in");
    in.disableProperty().bind(out.disableProperty());
    zoomLabel.visibleProperty().bind(out.disableProperty().not());
    in.setOnAction(event -> zoomCentered(zoom.getX() * ZOOM_STEP));

    fit.setOnAction(event -> fit());
    fullscreen.setOnAction(event -> toggleFullScreen());
    options.setOnAction(event -> select("options"));
    exit.setOnAction(event -> select("goodbye"));
    manual.setContentDisplay(ContentDisplay.RIGHT);
    manual.setOnAction(event -> {
      if (project == null) return;
      File file = new File(project, "assets/tutorial/engine-reference.html");
      try {
        java.awt.Desktop.getDesktop().browse(file.toURI());
      } catch (IOException | UnsupportedOperationException | SecurityException ex) {
        var alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
            "Open this file in your browser:\n" + file.getAbsolutePath());
        alert.setGraphic(PaintedIcons.view("external-link", 48));
        alert.initOwner(getScene().getWindow());
        alert.show();
      }
    });
    FlowPane controls = new FlowPane(8, 6, out, zoomLabel, in, fit, branchPicker, manual, fullscreen, options, exit);
    controls.setAlignment(Pos.CENTER);
    controls.getStyleClass().add("topic-map-controls");

    help.setWrapText(true);
    help.getStyleClass().add("topic-map-help");
    VBox footer = new VBox(6, controls, help);
    footer.setAlignment(Pos.CENTER);
    footer.getStyleClass().add("topic-map-footer");
    board.setBottom(footer);
    board.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
      if (event.getCode() == KeyCode.F && event.isShortcutDown()) {
        search.requestFocus();
        search.selectAll();
      } else if (event.getCode() == KeyCode.F11) toggleFullScreen();
      else if (event.getCode() == KeyCode.ESCAPE && search.isFocused() && !search.getText().isEmpty()) search.clear();
      else if (search.isFocused()) return;
      else if (event.getCode() == KeyCode.HOME) fit();
      else if (event.getCode() == KeyCode.ADD || event.getCode() == KeyCode.PLUS || event.getCode() == KeyCode.EQUALS) {
        zoomCentered(zoom.getX() * ZOOM_STEP);
      } else if (event.getCode() == KeyCode.SUBTRACT || event.getCode() == KeyCode.MINUS) {
        zoomCentered(zoom.getX() / ZOOM_STEP);
      } else return;
      event.consume();
    });
    setZoom(1);
  }

  /** Returns whether a map is shown. The player should then leave mouse and keyboard to it. */
  public boolean isActive() {
    return activeScene != null;
  }

  /**
   * Shows, updates or hides the map according to the story. The player and the editor's preview call this as
   * their active scene changes; calling it without a change is cheap.
   *
   * <p>The story variable {@code ui.topicMap} holds the path of the map. It is shown while the story is at a
   * choice that leads to an entry of the map, unless an error or an overlay screen is open. When it appears,
   * the group is centered that the player comes from or, on the first visit, the one that the map names as its
   * start.
   *
   * <p>A map that can't be read is logged and not shown, so that the normal choices can be used.
   *
   * @param scene active story, or {@code null} for none
   * @param root project folder, or {@code null} for the running game
   */
  public void sync(VnScene scene, File root) {
    Object pathValue = scene == null ? null : scene.getState().getVariable(VnTopicMap.VARIABLE);
    if (!(pathValue instanceof String path) || path.isBlank()
        || scene.getActiveError() != null || scene.getState().getTopOverlayScreen() != null
        || scene.getState().getCurrentNode() == null
        || scene.getState().getCurrentNode().getType() != VnNodeType.CHOICE) {
      deactivate();
      return;
    }
    boolean changedMap = !Objects.equals(project, root) || !path.equals(mapPath);
    if (changedMap) {
      project = root;
      mapPath = path;
      boolean hasManual = root != null && new File(root, "assets/tutorial/engine-reference.html").isFile();
      manual.setVisible(hasManual);
      manual.setManaged(hasManual);
      images.clear();
      try {
        map = VnTopicMap.load(root, path);
        var assets = VnTopicMap.assets(root);
        theme = MenuTheme.fromAssets(assets, MenuProfileLoader.load(assets));
        applyMenuStyle(theme);
        if (board.getStylesheets().isEmpty()) {
          board.getStylesheets().add(VnTopicMapView.class.getResource("topic-map.css").toExternalForm());
        }
        buildGraph();
        requestLayout();
      } catch (IOException | IllegalArgumentException ex) {
        LoggerFactory.getLogger(VnTopicMapView.class).warn("Unable to open VN topic map {}", path, ex);
        map = null;
      }
    }
    var node = scene.getState().getCurrentNode();
    boolean category = VnTopicMap.choiceIndex(node, "topics") >= 0;
    if (map == null || map.branches().stream().noneMatch(branch ->
        VnTopicMap.choiceIndex(node, branch.target()) >= 0 || category && branch.groups().stream()
            .anyMatch(group -> VnTopicMap.choiceIndex(node, group.target()) >= 0 || group.sections().stream()
                .anyMatch(section -> VnTopicMap.choiceIndex(node, section.target()) >= 0 || section.lessons().stream()
                    .anyMatch(lesson -> VnTopicMap.choiceIndex(node, lesson.target()) >= 0))))) {
      deactivate();
      return;
    }
    if (!changedMap && activeScene == scene && activeNode == node) return;

    activeScene = scene;
    activeNode = node;
    setVisible(true);
    options.setVisible(category || VnTopicMap.choiceIndex(node, "options") >= 0);
    options.setManaged(options.isVisible());
    exit.setVisible(category || VnTopicMap.choiceIndex(node, "goodbye") >= 0);
    exit.setManaged(exit.isVisible());
    title.setText(map.title());
    int completed = 0;
    for (var entry : topicButtons.entrySet()) {
      var lesson = entry.getKey();
      Button button = entry.getValue();
      boolean done = lesson.completed(scene);
      if (done) completed++;
      Node icon = graphic(lesson.icon(), 26);
      if (done) {
        var check = PaintedIcons.view("check", icon == null ? 16 : 14);
        StackPane.setAlignment(check, Pos.BOTTOM_RIGHT);
        icon = icon == null ? check : new StackPane(icon, check);
      }
      button.setGraphic(icon);
      button.setAccessibleText(lesson.title() + (done ? ", completed" : ""));
    }
    progress.setText(completed + " of " + topicButtons.size() + " lessons completed");
    Platform.runLater(() -> {
      if (activeScene != scene || activeNode != node) return;
      if (changedMap) {
        board.applyCss();
        board.layout();
        if (!painted) {
          fit();
          if (zoom.getX() < 0.62) zoomCentered(0.62);
        }
      }
      for (var branch : map.branches()) {
        for (var group : branch.groups()) {
          if (group.target().isEmpty()) continue;
          for (var section : group.sections()) {
            boolean returning = category && section.lessons().stream()
                .anyMatch(lesson -> VnTopicMap.choiceIndex(node, lesson.target()) >= 0);
            if (returning || changedMap && !category && group.target().equals(map.startGroup())) {
              var id = returning && !section.target().isEmpty() ? section.target() : group.target();
              Button heading = groupButtons.get(id);
              heading.requestFocus();
              centerOnSide(heading.getLayoutX() < mapWidth / 2, heading.getLayoutY() + GROUP_HEIGHT / 2);
              return;
            }
          }
        }
      }
      fullscreen.requestFocus();
    });
  }

  /** Hides the map. The graph is kept for the next time. */
  private void deactivate() {
    if (activeScene == null) return;
    activeScene = null;
    activeNode = null;
    setVisible(false);
  }

  /**
   * Goes to an entry in the story, hides the map and reports the choice. Nothing happens if the entry can't be
   * reached.
   *
   * @param route labels from the branch to the lesson
   */
  private void select(String... route) {
    if (activeScene == null || !VnTopicMap.open(activeScene, route)) return;
    deactivate();
    onSelect.run();
  }

  /**
   * Creates all cards and lines of the map. The width follows from the number of levels, and the height from
   * the side with more lessons.
   */
  private void buildGraph() {
    graph.getChildren().clear();
    topicButtons.clear();
    branchButtons.clear();
    groupButtons.clear();
    branchPicker.getItems().clear();
    painted = theme.isWoodlandTitle() && "config/ui/tutorial-topics.properties".equals(mapPath);
    board.setCenter(scroll);
    board.getStyleClass().remove("painted-map");
    title.setGraphic(painted ? graphic(map.portrait(), 40) : null);
    fit.setText(painted ? "All branches" : "Fit map");
    help.setText(painted ? "Scroll to browse. Pinch to zoom. Select a lesson to play."
        : "Drag the map to pan. Scroll or pinch to zoom. Select a lesson to play.");
    if (painted) {
      board.getStyleClass().add("painted-map");
      // Each branch reads from left to right, even when it has an extra level.
      mapWidth = 1120;
      double height = sideHeight(map.branches()) + 40;
      graph.setMinSize(mapWidth, height);
      graph.setPrefSize(mapWidth, height);
      graph.setMaxSize(mapWidth, height);
      buildSide(map.branches(), false, height);
      search.clear();
      updateSearch();
      return;
    }
    boolean nested = map.branches().stream().flatMap(branch -> branch.groups().stream())
        .anyMatch(group -> !group.target().isEmpty());
    boolean deep = map.branches().stream().flatMap(branch -> branch.groups().stream())
        .flatMap(group -> group.sections().stream()).anyMatch(section -> !section.target().isEmpty());
    mapWidth = deep ? 2560 : nested ? 2040 : 1520;
    int split = (map.branches().size() + 1) / 2;
    var left = map.branches().subList(0, split);
    var right = map.branches().subList(split, map.branches().size());
    double height = Math.max(360, Math.max(sideHeight(left), sideHeight(right)) + 40);
    graph.setMinSize(mapWidth, height);
    graph.setPrefSize(mapWidth, height);
    graph.setMaxSize(mapWidth, height);

    buildSide(left, true, height);
    buildSide(right, false, height);
    Label mapTitle = new Label(map.title());
    mapTitle.setWrapText(true);
    mapTitle.setAlignment(Pos.CENTER);
    var portrait = graphic(map.portrait(), 88);
    VBox hub = portrait == null ? new VBox(mapTitle) : new VBox(6, portrait, mapTitle);
    hub.setAlignment(Pos.CENTER);
    hub.getStyleClass().add("topic-map-hub");
    place(hub, mapWidth / 2 - 102, height / 2 - 84, 204, 168);
    search.clear();
    updateSearch();
  }

  /**
   * Marks the lessons that match the search field and lists them in the menu next to it. All words have to be
   * in the title of a lesson or in those of the entries above it.
   */
  private void updateSearch() {
    searchResults.hide();
    var matches = searchResults.getItems();
    matches.clear();
    String query = search.getText().strip().toLowerCase(Locale.ROOT);
    if (map != null) {
      var terms = query.split("\\s+");
      for (var branch : map.branches()) {
        for (var group : branch.groups()) {
          String path = group.target().isEmpty() ? branch.title() : branch.title() + " · " + group.title();
          for (var section : group.sections()) {
            String sectionPath = section.target().isEmpty() ? path : path + " · " + section.title();
            for (var lesson : section.lessons()) {
              Button card = topicButtons.get(lesson);
              String titleAndBranch = (lesson.title() + " " + sectionPath).toLowerCase(Locale.ROOT);
              boolean match = !query.isEmpty() && java.util.Arrays.stream(terms).allMatch(titleAndBranch::contains);
              card.pseudoClassStateChanged(SEARCH_MATCH, match);
              card.pseudoClassStateChanged(SEARCH_EXCLUDED, !query.isEmpty() && !match);
              if (match) {
                MenuItem item = new MenuItem(lesson.title() + " · " + sectionPath);
                item.setOnAction(event -> {
                  restoreMap();
                  card.requestFocus();
                  showCard(card.getLayoutX(), card.getLayoutY());
                });
                matches.add(item);
              }
            }
          }
        }
      }
    }
    searchResults.setDisable(matches.isEmpty());
    searchResults.setText(query.isEmpty() ? "Matches" : matches.isEmpty() ? "No matches" :
        matches.size() == 1 ? "1 match" : matches.size() + " matches");
  }

  /** Returns the height that the branches of one side need, in pixels before zooming. */
  private double sideHeight(java.util.List<VnTopicMap.Branch> branches) {
    return branches.stream().mapToDouble(branch -> branchHeight(branch) + 24).sum();
  }

  /** Returns the height of a branch with its groups. */
  private double branchHeight(VnTopicMap.Branch branch) {
    double rows = branch.groups().stream().mapToDouble(this::groupHeight).sum();
    return Math.max(TOPIC_HEIGHT, rows + Math.max(0, branch.groups().size() - 1) * GROUP_GAP);
  }

  /** Returns the height of a group with its sections. */
  private double groupHeight(VnTopicMap.Group group) {
    return group.sections().stream().mapToDouble(this::sectionHeight).sum()
        + Math.max(0, group.sections().size() - 1) * GROUP_GAP;
  }

  /** Returns the height of a section, which has at least one row. */
  private double sectionHeight(VnTopicMap.Section section) {
    return Math.max(1, section.lessons().size()) * ROW_STEP;
  }

  /**
   * Creates the branches of one side with everything below them. A card is centered vertically on its children
   * and connected with them by lines. Levels that a branch doesn't have are skipped.
   *
   * @param branches branches of this side
   * @param left whether this is the left side
   * @param height height of the map
   */
  private void buildSide(java.util.List<VnTopicMap.Branch> branches, boolean left, double height) {
    double top = (height - sideHeight(branches)) / 2;
    double branchX = painted ? 24 : left ? mapWidth / 2 - 404 : mapWidth / 2 + 184;
    double sectionX = painted ? 600 : left ? 340 : mapWidth - 340 - GROUP_WIDTH;
    double defaultGroupX = sectionX + (mapWidth > 2040 ? (left ? 250 : -250) : 0);
    double topicX = left ? 34 : mapWidth - 34 - TOPIC_WIDTH;
    for (var branch : branches) {
      boolean hasSections = branch.groups().stream().flatMap(group -> group.sections().stream())
          .anyMatch(section -> !section.target().isEmpty());
      double groupX = painted ? (hasSections ? 325 : 452) : defaultGroupX;
      double branchY = top + (branchHeight(branch) - ROW_STEP) / 2 + TOPIC_HEIGHT / 2;
      Color accent = branchAccent(branch);
      Color color = accent == null ? theme.getAccentColor() : accent;
      if (!painted) connect(mapWidth / 2 + (left ? -102 : 102), height / 2, left ? branchX + 220 : branchX, branchY, color, 3.5);

      double groupTop = top;
      for (var group : branch.groups()) {
        boolean nested = !group.target().isEmpty();
        double groupY = groupTop + (groupHeight(group) - ROW_STEP + TOPIC_HEIGHT) / 2;
        double sourceX = left ? branchX : branchX + 220;
        double sourceY = branchY;
        if (nested) {
          connect(sourceX, sourceY, left ? groupX + GROUP_WIDTH : groupX, groupY, color, 2.4);
          Button subgroup = new Button(group.title());
          subgroup.setWrapText(true);
          subgroup.getStyleClass().add("topic-map-group");
          tintCard(subgroup, accent, 0.21);
          subgroup.setOnAction(event -> centerOnSide(left, groupY));
          groupButtons.put(group.target(), subgroup);
          place(subgroup, groupX, groupY - GROUP_HEIGHT / 2, GROUP_WIDTH, GROUP_HEIGHT);
          sourceX = left ? groupX : groupX + GROUP_WIDTH;
          sourceY = groupY;
        }
        double sectionTop = groupTop;
        for (var section : group.sections()) {
          double lessonX = sourceX;
          double lessonY = sourceY;
          if (!section.target().isEmpty()) {
            lessonY = sectionTop + (sectionHeight(section) - ROW_STEP + TOPIC_HEIGHT) / 2;
            connect(sourceX, sourceY, left ? sectionX + GROUP_WIDTH : sectionX, lessonY, color, 2);
            Button heading = new Button(section.title());
            heading.setWrapText(true);
            heading.getStyleClass().add("topic-map-section");
            tintCard(heading, accent, 0.16);
            double center = lessonY;
            heading.setOnAction(event -> centerOnSide(left, center));
            groupButtons.put(section.target(), heading);
            place(heading, sectionX, center - GROUP_HEIGHT / 2, GROUP_WIDTH, GROUP_HEIGHT);
            lessonX = left ? sectionX : sectionX + GROUP_WIDTH;
          }
          for (int i = 0; i < section.lessons().size(); i++) {
            var lesson = section.lessons().get(i);
            double topicY = sectionTop + i * ROW_STEP;
            connect(lessonX, lessonY, left ? topicX + TOPIC_WIDTH : topicX,
                topicY + TOPIC_HEIGHT / 2, color, 1.8);
            Button button = new Button(lesson.title());
            if (lesson.icon() == null || lesson.icon().isBlank()) button.setContentDisplay(ContentDisplay.RIGHT);
            button.setWrapText(true);
            button.getStyleClass().add("topic-map-lesson");
            tintCard(button, accent, 0.11);
            button.setOnAction(event -> select(branch.target(), group.target(), section.target(), lesson.target()));
            button.focusedProperty().addListener((obs, before, focused) -> {
              if (focused && !button.isHover()) showCard(topicX, topicY);
            });
            topicButtons.put(lesson, button);
            place(button, topicX, topicY, TOPIC_WIDTH, TOPIC_HEIGHT);
          }
          sectionTop += sectionHeight(section) + GROUP_GAP;
        }
        groupTop += groupHeight(group) + GROUP_GAP;
      }

      Button category = new Button(branch.title(), graphic(branch.icon(), 32));
      category.setWrapText(true);
      category.getStyleClass().add("topic-map-branch");
      tintCard(category, accent, 0.34);
      category.setOnAction(event -> centerOnSide(left, branchY, branchHeight(branch) + 24));
      branchButtons.put(branch, category);
      MenuItem focus = new MenuItem(branch.title(), graphic(branch.icon(), 20));
      focus.setOnAction(event -> {
        category.fire();
        if (painted) category.requestFocus();
      });
      branchPicker.getItems().add(focus);
      place(category, branchX, branchY - BRANCH_HEIGHT / 2, 220, BRANCH_HEIGHT);
      top += branchHeight(branch) + 24;
    }
  }

  /** Returns the color of a branch, or {@code null} if it has none or it can't be read. */
  private Color branchAccent(VnTopicMap.Branch branch) {
    if (branch.color().isBlank()) return null;
    try {
      return Color.web(branch.color());
    } catch (IllegalArgumentException ex) {
      LoggerFactory.getLogger(VnTopicMapView.class).warn("Invalid topic color on {}", branch.target());
      return null;
    }
  }

  /**
   * Colors a card in a mixture of the theme's background and the branch's color.
   *
   * @param accent color of the branch, or {@code null} to keep the normal look
   * @param tint share of the color, 0 through 1
   */
  private void tintCard(Button card, Color accent, double tint) {
    if (accent == null) return;
    card.getStyleClass().add("topic-map-tinted");
    if (painted && WASHES.containsKey(accent)) {
      int level = card.getStyleClass().contains("topic-map-lesson") ? 3
          : card.getStyleClass().contains("topic-map-section") ? 2
          : card.getStyleClass().contains("topic-map-group") ? 1 : 0;
      card.getStyleClass().add("wash");
      card.setStyle("-fx-background-image: url('" + washUrl(accent, level) + "');");
      return;
    }
    Color paper = theme.getBackgroundColor().interpolate(accent, tint);
    card.setStyle("-topic-edge: " + cssColor(accent) + "; -topic-paper: " + cssColor(paper) + ";");
  }

  private String washUrl(Color color, int level) {
    return VnTopicMapView.class.getResource("washes/" + WASHES.get(color) + "-" + level + ".png").toExternalForm();
  }

  /** Draws a curved line between two cards, behind everything else. */
  private void connect(double x, double y, double endX, double endY, Color color, double width) {
    if (painted && WASHES.containsKey(color)) {
      // Let the pigment overlap the transparent margins on both cards.
      var edge = new ImageView(images.computeIfAbsent(washUrl(color, 4), Image::new));
      double h = Math.abs(endY - y) * 1.2;
      if (h < 12) {
        // The first stretch of the brushstroke is level. Use it for the middle fork.
        edge.setViewport(new javafx.geometry.Rectangle2D(18, 0, 55, 25));
        h = 7;
      }
      edge.setFitWidth(endX - x + 32);
      edge.setFitHeight(h);
      edge.setScaleY(endY < y ? -1 : 1);
      edge.relocate(x - 17, (y + endY - h) / 2);
      edge.setMouseTransparent(true);
      graph.getChildren().add(0, edge);
      return;
    }
    double mid = (x + endX) / 2;
    CubicCurve edge = new CubicCurve(x, y, mid, y, mid, endY, endX, endY);
    edge.setStroke(color);
    edge.setStrokeWidth(width);
    edge.setFill(null);
    edge.setMouseTransparent(true);
    graph.getChildren().add(0, edge);
  }

  /** Adds a card to the map at a fixed place. */
  private void place(javafx.scene.layout.Region node, double x, double y, double width, double height) {
    node.setLayoutX(x);
    node.setLayoutY(y);
    node.setPrefSize(width, height);
    graph.getChildren().add(node);
  }

  /**
   * Loads a picture for a card. Each file is only read once.
   *
   * @param path path of the picture; blank for none
   * @param size largest width and height in pixels
   * @return a new view of the picture, or {@code null} if there is none or it can't be read
   */
  private Node graphic(String path, int size) {
    if (path == null || path.isBlank()) return null;
    Image image = images.computeIfAbsent(path, key -> {
      try (var stream = VnTopicMap.assets(project).open(AssetType.IMAGE, key)) {
        return new Image(stream, 192, 192, true, true);
      } catch (IOException ex) {
        return null;
      }
    });
    if (image == null || image.isError()) return null;
    ImageView view = new ImageView(image);
    view.setPreserveRatio(true);
    view.setFitWidth(size);
    view.setFitHeight(size);
    view.setMouseTransparent(true);
    return view;
  }

  /** A readable index replaces the miniature view of all 100 lessons. */
  private void showOverview() {
    FlowPane tiles = new FlowPane(12, 8);
    tiles.setAlignment(Pos.TOP_CENTER);
    for (var branch : map.branches()) {
      var lessons = branch.groups().stream().flatMap(group -> group.sections().stream())
          .flatMap(section -> section.lessons().stream()).toList();
      long done = lessons.stream().filter(lesson -> lesson.completed(activeScene)).count();
      var tile = new Button(branch.title() + "\n" + done + " of " + lessons.size() + " completed");
      tile.getStyleClass().add("topic-map-index");
      tile.setGraphic(graphic(branch.icon(), 38));
      tile.setPrefSize(288, 82);
      tile.setWrapText(true);
      tintCard(tile, branchAccent(branch), 0.34);
      tile.setOnAction(event -> {
        var category = branchButtons.get(branch);
        category.fire();
        category.requestFocus();
      });
      tiles.getChildren().add(tile);
    }
    var index = new ScrollPane(tiles);
    index.setFitToWidth(true);
    index.setMinHeight(0);
    board.setCenter(index);
    fit.setText("Back to map");
    help.setText("Choose a branch to see its lessons.");
    tiles.getChildren().getFirst().requestFocus();
  }

  private void restoreMap() {
    if (board.getCenter() == scroll) return;
    board.setCenter(scroll);
    fit.setText("All branches");
    help.setText("Scroll to browse. Pinch to zoom. Select a lesson to play.");
    board.applyCss();
    board.layout();
  }

  /**
   * Zooms out until the whole map is visible, as far as the limits of {@link #setZoom} allow, and centers it.
   * It is never enlarged.
   */
  private void fit() {
    if (painted) {
      if (board.getCenter() == scroll) showOverview();
      else restoreMap();
      return;
    }
    double fitScale = Math.min(scroll.getViewportBounds().getWidth() / mapWidth,
        scroll.getViewportBounds().getHeight() / graph.getPrefHeight());
    if (!(fitScale > 0)) return;
    setZoom(Math.min(1, fitScale));
    scroll.setHvalue(0.5);
    scroll.setVvalue(0.5);
  }

  /**
   * Sets the zoom factor and shows it. It is limited, but always allows the whole height of the map to be
   * visible.
   */
  private void setZoom(double scale) {
    double fitHeight = scroll.getViewportBounds().getHeight() / Math.max(1, graph.getPrefHeight());
    double minimum = fitHeight > 0 ? Math.min(MIN_ZOOM, fitHeight) : MIN_ZOOM;
    double value = Math.clamp(scale, minimum, MAX_ZOOM);
    zoom.setX(value);
    zoom.setY(value);
    scroll.layout();
    zoomLabel.setText(Math.round(value * 100) + "%");
  }

  /** Changes the zoom and keeps the middle of the visible area in place. */
  private void zoomCentered(double scale) {
    restoreMap();
    var area = scroll.getViewportBounds();
    zoomAround(scale, area.getWidth() / 2, area.getHeight() / 2);
  }

  /**
   * Changes the zoom and keeps the point under the mouse in place.
   *
   * @param sceneX horizontal position in the JavaFX scene
   * @param sceneY vertical position in the JavaFX scene
   */
  private void zoomAtPointer(double scale, double sceneX, double sceneY) {
    Node viewport = scroll.lookup(".viewport");
    if (viewport == null) return;
    var pivot = viewport.sceneToLocal(sceneX, sceneY);
    zoomAround(scale, pivot.getX(), pivot.getY());
  }

  /**
   * Changes the zoom and keeps a point in place.
   *
   * @param x horizontal position in the visible area
   * @param y vertical position in the visible area
   */
  private void zoomAround(double scale, double x, double y) {
    var area = scroll.getViewportBounds();
    double previous = zoom.getX();
    double worldX = (scroll.getHvalue() * overflow(mapWidth, area.getWidth()) + x) / previous;
    double worldY = (scroll.getVvalue() * overflow(graph.getPrefHeight(), area.getHeight()) + y) / previous;
    setZoom(scale);
    scrollTo(worldX * zoom.getX() - x, worldY * zoom.getX() - y);
  }

  /**
   * Shows one side of the map at a readable size.
   *
   * @param left whether to show the left side
   * @param y vertical position to center, in pixels before zooming
   */
  private void centerOnSide(boolean left, double y) {
    centerOnSide(left, y, 0);
  }

  private void centerOnSide(boolean left, double y, double branchSpan) {
    restoreMap();
    var area = scroll.getViewportBounds();
    if (painted) {
      double scale = (area.getWidth() - 8) / mapWidth;
      if (branchSpan > 0) scale = Math.min(scale, area.getHeight() / branchSpan);
      setZoom(Math.clamp(scale, 0.7, MAX_ZOOM));
      scrollTo(0, y * zoom.getX() - area.getHeight() / 2);
      return;
    }
    double span = mapWidth > 2040 ? 1120 : mapWidth > 1520 ? 860 : 610;
    setZoom(Math.min(1, area.getWidth() / span));
    scrollTo((left ? span / 2 : mapWidth - span / 2) * zoom.getX() - area.getWidth() / 2,
        y * zoom.getX() - area.getHeight() / 2);
  }

  /**
   * Moves the map so that a lesson is in the middle, and enlarges it if it is too small to read.
   *
   * @param x left edge of the card, in pixels before zooming
   * @param y top edge of the card, in pixels before zooming
   */
  private void showCard(double x, double y) {
    var area = scroll.getViewportBounds();
    double scale = Math.max(0.90, zoom.getX());
    setZoom(scale);
    scrollTo((x + TOPIC_WIDTH / 2) * scale - area.getWidth() / 2,
        (y + TOPIC_HEIGHT / 2) * scale - area.getHeight() / 2);
  }

  /** Returns by how many pixels the zoomed map is larger than the visible area, at least 0. */
  private double overflow(double dimension, double viewport) {
    return Math.max(0, dimension * zoom.getX() - viewport);
  }

  /** Scrolls to a position in pixels of the zoomed map. A direction in which everything is visible is centered. */
  private void scrollTo(double x, double y) {
    var area = scroll.getViewportBounds();
    double width = overflow(mapWidth, area.getWidth());
    double height = overflow(graph.getPrefHeight(), area.getHeight());
    scroll.setHvalue(width > 0 ? Math.clamp(x / width, 0, 1) : 0.5);
    scroll.setVvalue(height > 0 ? Math.clamp(y / height, 0, 1) : 0.5);
  }

  /** Gives the map the fonts and colors of the project's menus. */
  private void applyMenuStyle(MenuTheme theme) {
    String family = ProjectFontResolver.resolve(project, theme.getItemFont().getFamily(),
        null, 14, "SansSerif").getFamily();
    title.setFont(ProjectFontResolver.resolve(project, theme.interfaceFontFamily(theme.getTitleFontFamily()),
        null, 26, family));
    String colors = "-fx-background-color: " + cssColor(theme.getBackgroundColor()) + ";"
        + "-map-ink: " + cssColor(theme.getItemColor()) + ";"
        + "-map-title: " + cssColor(theme.getTitleColor()) + ";"
        + "-map-hint: " + cssColor(theme.getHintColor()) + ";"
        + "-map-selected: " + cssColor(theme.getItemSelectedColor()) + ";";
    String surfaces;
    if (theme.usesAeroGlass()) {
      surfaces = AeroGlass.BUTTON.cssPalette("-map-button") + AeroGlass.FOCUSED.cssPalette("-map-focus")
          + AeroGlass.TRAY.cssPalette("-map-tray");
    } else {
      String base = cssColor(theme.getBackgroundColor());
      String accent = cssColor(theme.getAccentColor());
      surfaces = "-map-button-fill: " + base + "; -map-button-rim: -map-hint;"
          + "-map-focus-fill: " + base + "; -map-focus-rim: " + accent + ";"
          + "-map-tray-fill: " + base + "; -map-tray-rim: -map-hint;";
    }
    board.setStyle(colors + surfaces + "-fx-font-family: \"" + family.replace("\"", "") + "\";");
  }

  /** Returns a color as CSS text. */
  private static String cssColor(Color color) {
    return color.toString().replace("0x", "#");
  }

  /** Turns the full screen mode of the window on or off. */
  private void toggleFullScreen() {
    if (getScene() != null && getScene().getWindow() instanceof Stage stage) {
      stage.setFullScreen(!stage.isFullScreen());
    }
  }
}
