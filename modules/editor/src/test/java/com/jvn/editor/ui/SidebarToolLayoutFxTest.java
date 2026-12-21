package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.VBox;
import javafx.css.PseudoClass;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class SidebarToolLayoutFxTest {
  @Test
  void projectPathSearchUsesCurrentTreeUntilRefresh(@org.junit.jupiter.api.io.TempDir java.nio.file.Path root)
      throws Exception {
    var scripts = java.nio.file.Files.createDirectories(root.resolve("scripts"));
    var story = java.nio.file.Files.writeString(scripts.resolve("story.vns"), "@label start");
    FxToolkit.runFx(() -> {
      var project = new ProjectExplorerView();
      project.setRootDirectory(root.toFile());
      var opened = new java.util.concurrent.atomic.AtomicReference<java.io.File>();
      project.setOnOpenFile(opened::set);
      var search = (TextField) project.lookup(".project-explorer-filter");
      search.setText("SCRIPTS/story");
      search.fireEvent(new javafx.event.ActionEvent());
      assertEquals(story.toFile(), opened.get());
      var added = java.nio.file.Files.writeString(scripts.resolve("chapter.vns"), "@label new");
      search.setText("chapter");
      search.fireEvent(new javafx.event.ActionEvent());
      assertEquals(story.toFile(), opened.get());
      project.refresh();
      search.fireEvent(new javafx.event.ActionEvent());
      assertEquals(added.toFile(), opened.get());
      return null;
    });
  }

  @Test
  void inspectorUndoTargetsTheEntityThatWasEdited() throws Exception {
    FxToolkit.runFx(() -> {
      var a = new com.jvn.core.scene2d.Sprite2D("a.png", 100, 100);
      var b = new com.jvn.core.scene2d.Sprite2D("b.png", 100, 100);
      a.setPosition(5, 6);
      b.setPosition(90, 91);
      var stack = new com.jvn.editor.commands.CommandStack();
      var inspector = new InspectorView(null);
      inspector.setCommandStack(stack);
      inspector.setSelection(a);
      new javafx.scene.Scene(inspector, 320, 760);
      inspector.applyCss();
      var x = (TextField) inspector.lookupAll(".text-field").stream()
          .filter(field -> "X".equals(field.getAccessibleText())).findFirst().orElseThrow();
      x.setText("37");
      x.fireEvent(new javafx.event.ActionEvent());
      assertEquals(37, a.getX());
      inspector.setSelection(b);
      stack.undo();
      assertEquals(5, a.getX());
      assertEquals(90, b.getX());
      var filter = (TextField) inspector.lookup(".sidebar-tool-search-field");
      filter.setText("parallax");
      assertEquals(2, inspector.lookupAll(".text-field").stream()
          .filter(field -> field != filter && field.getParent().isManaged()).count());
      return null;
    });
  }

  @Test
  void missingJumpOpensItsSourceAndOutlineSearchOpensTheMatchingBlock() throws Exception {
    FxToolkit.runFx(() -> {
      var line = new java.util.concurrent.atomic.AtomicInteger();
      var flow = new VnsFlowMapView();
      flow.setOnOpenLine(line::set);
      flow.setAnalysis(new java.io.File("story.vns"), VnsScriptAnalyzer.analyze("@label start\n[goto missing]\n", null));
      ((TextField) flow.lookup(".sidebar-tool-search-field")).setText("undefined");
      var open = (ButtonBase) flow.lookupAll(".button").stream().filter(n -> n instanceof ButtonBase b
          && "Open".equals(b.getText())).findFirst().orElseThrow();
      open.fire();
      assertEquals(2, line.get());
      var editor = new VnsCodeEditor();
      editor.setText("@label start\ntimeline {\n  move \"hero\" {\n    x: 100\n  }\n}\n"
          + "timeline {\n  move \"rival\" {\n    x: 200\n  }\n}\n");
      var outline = new VnsTimelineOutlineView();
      outline.setOnOpenLine(line::set);
      outline.refreshSynchronouslyForTest(editor);
      var search = (TextField) outline.lookup(".sidebar-tool-search-field");
      search.setText("rival");
      search.fireEvent(new javafx.event.ActionEvent());
      assertEquals(7, line.get());
      outline.clear();
      assertEquals("", search.getText());
      return null;
    });
  }

  @Test
  void largeMapsOpenInFocusAndPreserveUnresolvedArcs(@org.junit.jupiter.api.io.TempDir java.nio.file.Path root)
      throws Exception {
    var text = new StringBuilder("arc Hub tags \"entry\" at 10,20\n");
    for (int i = 1; i <= 15; i++) {
      text.append("arc Lesson" + i + " script \"missing.vns\" at 300," + i * 80 + "\n");
      text.append("link Hub:choose_" + i + " -> Lesson" + i + ":start\n");
    }
    var file = java.nio.file.Files.writeString(root.resolve("story.storymap"), text);
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        var map = new StoryTimelineView();
        map.setProjectMap(root.toFile(), file.toFile());
        Scene scene = new Scene(map, 320, 740);
        scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
        map.applyCss();
        map.layout();
        var focus = map.lookupAll(".toggle-button").stream()
            .filter(javafx.scene.control.ToggleButton.class::isInstance)
            .map(javafx.scene.control.ToggleButton.class::cast)
            .filter(b -> "Show canvas".equals(b.getText())).findFirst().orElseThrow();
        assertTrue(focus.isSelected());
        var connections = (javafx.scene.control.ListView<?>) map.lookupAll(".timeline-list").stream()
            .filter(n -> "Arc connections".equals(n.getAccessibleText())).findFirst().orElseThrow();
        assertEquals(15, connections.getItems().size());
        var search = (TextField) map.lookup(".sidebar-tool-search-field");
        search.setText("Lesson15");
        assertEquals(1, connections.getItems().size());
        search.fireEvent(new javafx.event.ActionEvent());
        search.clear();
        assertEquals(1, connections.getItems().size());
        focus.fire();
        map.layout();
        assertTrue(map.lookup(".timeline-graph-pane").isVisible());
        assertEquals(16, map.getArcs().size());
        assertEquals(text.toString(), java.nio.file.Files.readString(file));
        scene.setRoot(new Region());
        return null;
      });
    }
  }

  @Test
  void everyToolUsesTheSameHeadingAndKeyboardHelpInBothThemes(@org.junit.jupiter.api.io.TempDir Path temp) throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        var vcs = new VersionControlView();
        var layered = new LayeredImageVisualizerView();
        var lighting = new ImageTintToolView();
        var attributes = new ImageAttributesToolView();
        var overlay = new StoryboardOverlayView();
        try {
          var project = new ProjectExplorerView();
          List<Region> tools = List.of(
              project, new AssetBrowserView(), new InspectorView(null), vcs,
              new StoryTimelineView(), new VnsFlowMapView(), new VnsTimelineOutlineView(), new VnsDiagnosticsView(),
              new LayoutEditorLauncherView(), new PuppeteerLauncherPanel(), overlay, new EditorSettingsView(
                  new EditorPreferencesStore(temp.resolve("settings.properties"))),
              layered, attributes, lighting, new ScriptEditorLauncherView());
          var remaining = new HashSet<String>();
          for (var panel : EditorSidebarPanel.values()) remaining.add(panel.displayName());
          remaining.add("Editor Settings");
          String export = System.getenv("JVN_SIDEBAR_PREVIEWS");
          var previews = new java.util.ArrayList<WritableImage>();
          for (Region tool : tools) {
            Scene scene = new Scene(tool, 320, 760);
            scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
            tool.applyCss();
            tool.layout();
            var name = tool.getClass().getSimpleName();
            if (tool == layered || tool == lighting) {
              var split = (SplitPane) tool.lookup(".image-tool-workspace");
              assertEquals(javafx.geometry.Orientation.VERTICAL, split.getOrientation(), name);
            }
            HBox heading = (HBox) tool.lookup(".sidebar-heading-row");
            assertNotNull(heading, name);
            assertEquals(2, heading.getChildren().size(), name);
            assertEquals(10, heading.localToScene(0, 0).getX(), 0.1, name);
            assertEquals(10, heading.localToScene(0, 0).getY(), 0.1, name);
            assertEquals(300, heading.getWidth(), 0.1, name);
            assertEquals(30, heading.getHeight(), 0.1, name);
            var header = (VBox) heading.getParent();
            var reference = (VBox) project.lookup(".sidebar-tool-header");
            assertEquals(reference.getInsets(), header.getInsets(), name);
            assertEquals(reference.getBackground(), header.getBackground(), name);
            assertEquals(reference.getBorder(), header.getBorder(), name);
            assertEquals(6, header.getSpacing(), name);
            Label title = (Label) heading.getChildren().getFirst();
            assertTrue(remaining.remove(title.getText()), name);
            var projectTitle = (Label) reference.lookup(".sidebar-tool-title");
            assertEquals(projectTitle.getFont(), title.getFont(), name);
            assertEquals(projectTitle.getTextFill(), title.getTextFill(), name);
            var search = (TextField) reference.lookup(".sidebar-tool-search-field");
            for (var node : tool.lookupAll(".sidebar-tool-search-field")) {
              var field = (TextField) node;
              if (field.getScene() == null || field.getWidth() == 0) continue;
              assertEquals(search.getFont(), field.getFont(), name);
              assertEquals(search.getPadding(), field.getPadding(), name);
              assertEquals(search.getBackground(), field.getBackground(), name);
              assertEquals(search.getBorder(), field.getBorder(), name);
            }
            var help = (ButtonBase) heading.getChildren().getLast();
            assertTrue(title.isWrapText(), name);
            assertEquals(14, title.getFont().getSize(), 0.01, name);
            assertTrue(help.isFocusTraversable(), name);
            assertEquals("Help: " + title.getText(), help.getAccessibleText(), name);
            assertEquals(30, help.getWidth(), 0.1, name);
            assertEquals(30, help.getHeight(), 0.1, name);
            assertEquals(280, help.localToScene(0, 0).getX(), 0.1, name);
            assertTrue(help.getStyleClass().contains("help-button"), name);
            assertEquals(((ButtonBase) reference.lookup(".help-button")).getBackground(), help.getBackground(), name);
            assertTrue(help.getLayoutX() >= title.getLayoutX() + title.getWidth() - 1, name);
            assertTrue(help.getLayoutX() + help.getWidth() <= heading.getWidth() + 1, name);
            if (export != null) {
              var preview = scene.snapshot(null);
              previews.add(preview);
              Files.createDirectories(Path.of(export));
              writePng(preview, Path.of(export, theme + "-" + name + ".png"));
            }
            for (int width : List.of(260, 520)) {
              tool.resize(width, 760);
              tool.layout();
              assertEquals(width - 40, help.localToScene(0, 0).getX(), 0.1, name);
              assertEquals(10, title.localToScene(0, 0).getX(), 0.1, name);
              assertFalse(title.isTextTruncated(), name);
            }
          }
          assertTrue(remaining.isEmpty(), "Missing sidebar previews: " + remaining);
          if (export != null) writeSheet(previews, Path.of(export,
              theme.equals("editor.css") ? "sidebar-dark.png" : "sidebar-light.png"));
        } finally {
          vcs.dispose();
          layered.dispose();
          lighting.dispose();
          attributes.dispose();
          overlay.dispose();
        }
        return null;
      });
    }
  }

  private static void writeSheet(List<WritableImage> previews, Path output) throws java.io.IOException {
    int width = (int) previews.getFirst().getWidth();
    int height = (int) previews.getFirst().getHeight();
    int gap = 16;
    int rows = (previews.size() + 3) / 4;
    var sheet = new WritableImage(4 * (width + gap) + gap, rows * (height + gap) + gap);
    var writer = sheet.getPixelWriter();
    for (int i = 0; i < previews.size(); i++) {
      writer.setPixels(gap + (i % 4) * (width + gap), gap + (i / 4) * (height + gap),
          width, height, previews.get(i).getPixelReader(), 0, 0);
    }
    writePng(sheet, output);
  }

  private static void writePng(WritableImage image, Path output) throws java.io.IOException {
    javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(image, null), "png", output.toFile());
  }

  @Test
  void resizingAFilterKeepsItsValueAndEscapeClearsOnlyANonemptySearch() throws Exception {
    FxToolkit.runFx(() -> {
      var field = new TextField("chapter");
      SidebarToolLayout.filter(field, "Filter files");
      var type = new javafx.scene.control.ComboBox<String>();
      type.getItems().add("Script");
      type.setValue("Script");
      type.setPrefWidth(145);
      var row = new SidebarToolLayout.FilterRow(field, type);
      new Scene(row, 230, 200);
      row.applyCss();
      row.resize(230, row.prefHeight(230));
      row.layout();
      assertEquals(230, field.getWidth(), 0.01);
      assertTrue(type.getLayoutY() >= field.getHeight());
      row.resize(500, row.prefHeight(500));
      row.layout();
      assertTrue(type.getLayoutX() >= field.getWidth());
      assertEquals("chapter", field.getText());
      assertEquals("Filter files", field.getAccessibleText());
      var escape = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false);
      field.getOnKeyPressed().handle(escape);
      assertTrue(escape.isConsumed());
      assertTrue(field.getText().isEmpty());
      var emptyEscape = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false);
      field.getOnKeyPressed().handle(emptyEscape);
      assertFalse(emptyEscape.isConsumed());
      assertEquals("Script", type.getValue());
      return null;
    });
  }

  @Test
  void workspaceDividersHaveAGripAndInteractiveBevelInBothThemes() throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        SplitPane workspace = new SplitPane(new Region(), new Region(), new Region());
        workspace.getStyleClass().add("editor-main-split-pane");
        workspace.setDividerPositions(0.2, 0.8);
        Scene scene = new Scene(workspace, 600, 360);
        scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
        workspace.applyCss();
        workspace.layout();

        var dividers = workspace.lookupAll(".split-pane-divider");
        assertEquals(2, dividers.size());
        for (var divider : dividers) {
          Region rail = (Region) divider;
          Region grip = (Region) rail.lookup(".horizontal-grabber");
          assertEquals(6, rail.getWidth(), 0.01);
          assertTrue(grip.getHeight() >= 20);
          var idlePaint = rail.getBackground();
          rail.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true);
          workspace.applyCss();
          assertNotEquals(idlePaint, rail.getBackground());
        }
        workspace.setDividerPositions(0.3, 0.7);
        workspace.layout();
        assertEquals(0.3, workspace.getDividerPositions()[0], 0.01);
        assertEquals(0.7, workspace.getDividerPositions()[1], 0.01);
        return null;
      });
    }
  }

  @Test
  void toolDividersMatchTheEditorAfterReorientation() throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        var hover = PseudoClass.getPseudoClass("hover");
        var pressed = PseudoClass.getPseudoClass("pressed");
        var reference = new java.util.EnumMap<javafx.geometry.Orientation, List<?>>(javafx.geometry.Orientation.class);
        for (String role : List.of("editor-main-split-pane", "puppeteer-split-pane", "sidebar-tool-split",
            "image-tool-workspace", "script-editor-launcher-split", "script-editor-window-split",
            "welcome-center-split", "asset-workspace", "split-pane")) {
          var split = new SplitPane(new Region(), new Region());
          if (!role.equals("split-pane")) split.getStyleClass().add(role);
          var host = new javafx.scene.layout.StackPane(split);
          if (role.equals("asset-workspace")) AssetInventoryRow.style(host);
          var scene = new Scene(host, 520, 360);
          scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
          for (var orientation : javafx.geometry.Orientation.values()) {
            split.setOrientation(orientation);
            host.applyCss();
            host.layout();
            boolean horizontal = orientation == javafx.geometry.Orientation.HORIZONTAL;
            var rail = (Region) split.lookup(".split-pane-divider");
            var grip = (Region) rail.lookup(horizontal ? ".horizontal-grabber" : ".vertical-grabber");
            String context = theme + " " + role + " " + orientation;
            assertNotNull(grip, context);
            assertEquals(6, horizontal ? rail.getWidth() : rail.getHeight(), 0.01, context);
            assertEquals(24, horizontal ? grip.getHeight() : grip.getWidth(), 0.01, context);
            var idle = rail.getBackground();
            var idleGrip = grip.getBackground();
            rail.pseudoClassStateChanged(hover, true);
            host.applyCss();
            var active = rail.getBackground();
            var activeGrip = grip.getBackground();
            assertNotEquals(idle, active, context);
            assertNotEquals(idleGrip, activeGrip, context);
            rail.pseudoClassStateChanged(hover, false);
            rail.pseudoClassStateChanged(pressed, true);
            host.applyCss();
            assertEquals(active, rail.getBackground(), context);
            assertEquals(activeGrip, grip.getBackground(), context);
            rail.pseudoClassStateChanged(pressed, false);
            host.applyCss();
            var paints = List.of(idle, idleGrip, active, activeGrip);
            reference.putIfAbsent(orientation, paints);
            assertEquals(reference.get(orientation), paints, context);
          }
        }
        return null;
      });
    }
  }

  @Test
  void storyMapKeepsLabeledActionsInViewAtDockWidthInBothThemes() throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        StoryTimelineView map = new StoryTimelineView();
        Scene scene = new Scene(map, 280, 680);
        scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
        map.applyCss();
        map.layout();

        Region header = (Region) map.getTop();
        List<ButtonBase> commands = java.util.stream.Stream.concat(
            header.lookupAll(".sidebar-tool-btn").stream(), header.lookupAll(".menu-button").stream())
            .map(ButtonBase.class::cast).toList();
        assertEquals(List.of("Add Arc", "Add Link", "Connections", "Map tools", "Open", "Run entry"),
            commands.stream().map(ButtonBase::getText).sorted().toList());
        MenuButton tools = commands.stream().filter(command -> command.getText().equals("Map tools"))
            .map(MenuButton.class::cast).findFirst().orElseThrow();
        assertEquals(List.of("Edit", "Copy Goto", "Auto Layout", "Fit", "Validate", "Refresh", "Delete"),
            tools.getItems().stream().map(MenuItem::getText).toList());
        for (ButtonBase command : commands) {
          assertEquals(ContentDisplay.LEFT, command.getContentDisplay());
          assertTrue(!command.getText().isBlank(), "Story Map command must have a visible label");
          assertTrue(command.localToScene(command.getLayoutBounds()).getMaxX() <= scene.getWidth(),
              command.getText() + " must fit the dock");
        }
        assertTrue(commands.stream().map(button -> button.localToScene(0, 0).getY()).distinct().count() > 1);
        assertTrue(map.getCenter().getLayoutBounds().getHeight() > 300);
        return null;
      });
    }
  }

  @Test
  void storyboardAndStoryMapUseTheSameHeaderInBothThemes() throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        StoryTimelineView map = new StoryTimelineView();
        StoryboardOverlayView overlay = new StoryboardOverlayView();
        for (Region tool : List.of(overlay, map)) {
          Scene scene = new Scene(tool, 520, 800);
          scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
          tool.applyCss();
          tool.layout();
        }

        Region mapHeader = (Region) map.getTop();
        Region overlayHeader = (Region) overlay.lookup(".sidebar-tool-header");
        assertEquals(overlayHeader.getInsets(), mapHeader.getInsets());
        assertEquals(overlayHeader.getBackground(), mapHeader.getBackground());
        Label mapTitle = (Label) mapHeader.lookup(".sidebar-tool-title");
        Label overlayTitle = (Label) overlayHeader.lookup(".sidebar-tool-title");
        assertEquals(overlayTitle.getFont(), mapTitle.getFont());
        assertEquals(overlayTitle.getTextFill(), mapTitle.getTextFill());
        return null;
      });
    }
  }
}
