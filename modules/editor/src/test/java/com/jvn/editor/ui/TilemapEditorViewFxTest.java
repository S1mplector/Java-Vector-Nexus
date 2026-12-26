package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToolBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class TilemapEditorViewFxTest {
  private static final double CELL = 24;

  @TempDir Path project;
  private Path scene;

  @BeforeEach
  void writeScene() throws Exception {
    scene = Files.writeString(project.resolve("room.jes"), """
        scene "Room" {
          map "room" {
            width: 3 height: 2
            layer "floor" { data: "floor.csv" }
            layer "walls" { data: "walls.csv" }
          }
        }
        """);
    Files.writeString(project.resolve("walls.csv"), "1,1,1\n1,1,1\n");
  }

  @Test
  void erasedColumnsAndRowsCanStillBePaintedAfterReopening() throws Exception {
    Files.writeString(project.resolve("floor.csv"), "7,,\n");

    FxToolkit.runFx(() -> {
      TilemapEditorView view = open();
      assertEquals(3 * CELL, grid(view).getWidth());
      assertEquals(2 * CELL, grid(view).getHeight());
      paint(view, 2, 1);
      button(view, "Save Layer").fire();
      return null;
    });

    assertEquals("7,,\n,,0\n", Files.readString(project.resolve("floor.csv")));
  }

  @Test
  void savingKeepsTheFirstTileOfAFileWithAByteOrderMark() throws Exception {
    Files.writeString(project.resolve("floor.csv"), "\uFEFF5,7,7\n7,7,7\n");

    FxToolkit.runFx(() -> {
      button(open(), "Save Layer").fire();
      return null;
    });

    assertTrue(Files.readString(project.resolve("floor.csv")).endsWith("5,7,7\n7,7,7\n"));
  }

  private TilemapEditorView open() {
    TilemapEditorView view = new TilemapEditorView();
    new Scene(view, 1200, 600);
    view.setContext(project.toFile(), scene.toFile());
    view.applyCss(); // A list without its skin doesn't report that another layer was chosen.
    view.layout();
    return view;
  }

  private static void paint(TilemapEditorView view, int column, int row) {
    double x = (column + 0.5) * CELL;
    double y = (row + 0.5) * CELL;
    grid(view).getOnMousePressed().handle(new MouseEvent(MouseEvent.MOUSE_PRESSED, x, y, x, y, MouseButton.PRIMARY, 1,
        false, false, false, false, true, false, false, false, false, false, null));
  }

  private static Canvas grid(TilemapEditorView view) {
    return (Canvas) ((ScrollPane) ((Parent) view.getCenter()).getChildrenUnmodifiable().get(1)).getContent();
  }

  private static List<Node> tools(TilemapEditorView view) {
    return ((Parent) ((ToolBar) view.getTop()).getItems().get(0)).getChildrenUnmodifiable();
  }

  private static ComboBox<?> layers(TilemapEditorView view) {
    return tools(view).stream().filter(ComboBox.class::isInstance).map(ComboBox.class::cast).toList().get(1);
  }

  private static Button button(TilemapEditorView view, String text) {
    return tools(view).stream().filter(Button.class::isInstance).map(Button.class::cast)
        .filter(button -> button.getText().equals(text)).findFirst().orElseThrow();
  }

  @Test
  void paintingIsKeptWhileAnotherLayerIsShown() throws Exception {
    Files.writeString(project.resolve("floor.csv"), "7,7,7\n7,7,7\n");

    FxToolkit.runFx(() -> {
      TilemapEditorView view = open();
      paint(view, 1, 0);
      layers(view).getSelectionModel().select(1);
      layers(view).getSelectionModel().select(0);
      button(view, "Save Layer").fire();
      return null;
    });

    assertEquals("7,0,7\n7,7,7\n", Files.readString(project.resolve("floor.csv")));
  }

  @Test
  void reloadingDropsPaintingThatWasNotSaved() throws Exception {
    Files.writeString(project.resolve("floor.csv"), "7,7,7\n7,7,7\n");

    FxToolkit.runFx(() -> {
      TilemapEditorView view = open();
      paint(view, 1, 0);
      button(view, "Reload").fire();
      button(view, "Save Layer").fire();
      return null;
    });

    assertEquals("7,7,7\n7,7,7\n", Files.readString(project.resolve("floor.csv")));
  }
}
