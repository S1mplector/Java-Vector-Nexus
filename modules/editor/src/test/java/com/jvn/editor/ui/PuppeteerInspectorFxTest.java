package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.editor.ui.actioneditor.AnimationProject;
import com.jvn.editor.ui.actioneditor.EntitySelector;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.image.ImageView;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class PuppeteerInspectorFxTest {
    @Test
    void allFourLabelsAndSvgIconsFitBeforeAndAfterResizing() throws Exception {
        FxToolkit.runFx(() -> {
            var pages = List.of(new Pane(), new Pane(), new Pane(), new Pane());
            var inspector = new PuppeteerInspector(pages.get(0), pages.get(1), pages.get(2), pages.get(3));
            var root = new Pane(inspector);
            inspector.setManaged(false);
            EditorTheme.apply(new Scene(root, 500, 480));
            root.applyCss();
            var tabs = List.of("entities", "selection", "scene", "anchors").stream()
                .map(name -> (ToggleButton) inspector.lookup("#inspector-" + name)).toList();
            for (var width : new int[] {329, 245, 440}) {
                inspector.resize(width, 480);
                inspector.applyCss();
                inspector.layout();
                assertEquals(width == 245 ? 2 : 1, tabs.stream().map(Region::getLayoutY).distinct().count());
                for (int i = 0; i < tabs.size(); i++) {
                    var tab = tabs.get(i);
                    assertEquals(tab.getText(), ((Text) tab.lookup(".text")).getText());
                    assertTrue(tab.getGraphic().lookupAll("ImageView").stream().anyMatch(ImageView.class::isInstance));
                    assertTrue(tab.getBoundsInParent().getMaxX() <= width);
                    for (int j = 0; j < i; j++) {
                        assertFalse(tab.getBoundsInParent().intersects(tabs.get(j).getBoundsInParent()));
                    }
                    tab.fire();
                    assertTrue(pages.get(i).isVisible());
                    assertEquals(1, pages.stream().filter(Region::isManaged).count());
                }
            }
            return null;
        });
    }

    @Test
    void keyboardNavigationPreservesStateAndEscapeClearsTheEntityFilter() throws Exception {
        FxToolkit.runFx(() -> {
            var entities = new EntitySelector();
            var project = new AnimationProject();
            project.getOrCreateTrack("ginger");
            entities.refresh(project);
            var field = new TextField("0");
            var anchors = new Pane();
            var inspector = new PuppeteerInspector(entities, field, new Pane(), anchors);
            EditorTheme.apply(new Scene(inspector, 329, 480));
            inspector.applyCss();
            inspector.layout();
            var filter = (TextField) entities.lookup(".text-field");
            var tree = (TreeView<?>) entities.lookup(".tree-view");
            filter.setText("no match");
            assertFalse(tree.isVisible());
            filter.fireEvent(pressed(KeyCode.ESCAPE, false));
            assertTrue(filter.getText().isEmpty());
            assertTrue(tree.isVisible());
            inspector.lookup("#inspector-entities").fireEvent(pressed(KeyCode.RIGHT, false));
            assertTrue(field.isVisible());
            field.setText("23.5");
            field.fireEvent(pressed(KeyCode.TAB, true));
            assertFalse(field.isVisible());
            inspector.showAnchors();
            assertTrue(anchors.isVisible());
            inspector.lookup("#inspector-anchors").fireEvent(pressed(KeyCode.RIGHT, false));
            assertTrue(entities.isVisible());
            ((ToggleButton) inspector.lookup("#inspector-selection")).fire();
            assertTrue(field.isVisible());
            assertEquals("23.5", field.getText());
            return null;
        });
    }

    private static KeyEvent pressed(KeyCode code, boolean ctrl) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, ctrl, false, false);
    }
}
