package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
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
  void everyToolUsesTheSameHeadingAndKeyboardHelpInBothThemes() throws Exception {
    for (String theme : List.of("editor.css", "editor-light.css")) {
      FxToolkit.runFx(() -> {
        var trash = new TrashmanView();
        var vcs = new VersionControlView();
        var layered = new LayeredImageVisualizerView();
        var lighting = new ImageTintToolView();
        var attributes = new ImageAttributesToolView();
        var overlay = new StoryboardOverlayView();
        try {
          List<Region> tools = List.of(new ProjectExplorerView(), new AssetBrowserView(), new InspectorView(null),
              new StoryTimelineView(), new VnsDiagnosticsView(), new VnsTimelineOutlineView(), new VnsFlowMapView(),
              new LayoutEditorLauncherView(), new PuppeteerLauncherPanel(), new ScriptEditorLauncherView(),
              vcs, trash, layered, lighting, attributes, overlay);
          for (Region tool : tools) {
            Scene scene = new Scene(tool, 320, 760);
            scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/" + theme).toExternalForm());
            tool.applyCss();
            tool.layout();
            var name = tool.getClass().getSimpleName();
            HBox heading = (HBox) tool.lookup(".sidebar-heading-row");
            assertNotNull(heading, name);
            if (tool instanceof ProjectExplorerView || tool instanceof VnsDiagnosticsView || tool instanceof StoryTimelineView) {
              assertEquals(10, heading.localToScene(0, 0).getX(), 0.1, name);
            }
            Label title = (Label) heading.getChildren().getFirst();
            var help = (ButtonBase) heading.getChildren().getLast();
            assertTrue(title.isWrapText(), name);
            assertEquals(14, title.getFont().getSize(), 0.01, name);
            assertTrue(help.isFocusTraversable(), name);
            assertTrue(help.getAccessibleText().startsWith("Help"), name);
            assertTrue(help.getLayoutX() >= title.getLayoutX() + title.getWidth() - 1, name);
            assertTrue(help.getLayoutX() + help.getWidth() <= heading.getWidth() + 1, name);
            String export = System.getenv("JVN_SIDEBAR_PREVIEWS");
            if (export != null && List.of("ProjectExplorerView", "VnsDiagnosticsView", "StoryTimelineView").contains(name)) {
              var png = java.nio.file.Path.of(export, theme + "-" + name + ".png");
              javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(tool.snapshot(null, null), null),
                  "png", png.toFile());
            }
          }
        } finally {
          trash.dispose();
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
