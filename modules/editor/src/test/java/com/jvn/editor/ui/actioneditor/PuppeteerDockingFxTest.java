package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.DockingTestWindow.SLOT_DRAG;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.TOOLBAR_DRAG;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.accepts;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.drag;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.drop;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.inEdgeBar;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.mouse;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.tabs;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Moving the panels and toolbars of a Puppeteer window, and what is saved and restored about their places. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerDockingFxTest {
    @TempDir Path root;

    @Test void dockersMenuOffersEveryPanelAndToolbar() throws Exception {
        withWindow(w -> {
            assertEquals(List.of("Restore All Dockers", "Reset Dock Arrangement", "---", "Main Dockers",
                "Floating Dockers"), texts(w.menu("Layout", "Dockers").getItems()));
            assertEquals(List.of("Scene Inspector", "Preview", "Expression Preview", "Keyframes", "Timeline", "Code"),
                texts(w.menu("Layout", "Dockers", "Main Dockers").getItems()));
            assertEquals(List.of("Edge Bar", "---", "Transport", "History", "Timeline", "Presets", "Track",
                "Keyframes", "Snap", "Preview", "Orbit", "Cues", "Register", "Export", "Diagnostics", "Help"),
                texts(w.menu("Layout", "Dockers", "Floating Dockers").getItems()));

            assertEquals(List.of("Visible", "Bring Forward", "Kill / Hide", "---", "Move To"),
                texts(w.menu("Layout", "Dockers", "Main Dockers", "Preview").getItems()));
            assertEquals(List.of("Visible", "Restore", "(Kill / Hide)", "---", "Move To"),
                texts(w.menu("Layout", "Dockers", "Main Dockers", "Code").getItems()));
            assertEquals(List.of("New Top Container", "New Side Container", "New Bottom Container", "---",
                "Scene Inspector Area (Scene Inspector)", "Preview Area (Preview)", "Expression Preview Area (Empty)",
                "Keyframes Area (Keyframes)", "Timeline Area (Timeline)", "Code Area (Empty)"),
                texts(w.menu("Layout", "Dockers", "Main Dockers", "Code", "Move To").getItems()));
            assertTrue(visible(w, "Main Dockers", "Preview"));
            assertFalse(visible(w, "Main Dockers", "Code"));
        });
    }

    @Test void toolbarEntriesFollowWhereTheToolbarIs() throws Exception {
        withWindow(w -> {
            String[] transport = {"Layout", "Dockers", "Floating Dockers", "Transport"};
            String[] move = {"Layout", "Dockers", "Floating Dockers", "Transport", "Move To"};
            assertEquals(List.of("Visible", "Restore", "(Kill / Hide)", "---", "Float", "Send to Edge Bar",
                "(Return to Toolbar Row)", "---", "Move To"), texts(w.menu(transport).getItems()));
            assertEquals(List.of("Float", "Send to Edge Bar", "(Hide Floating)", "(Return to Toolbar Row)"),
                texts(w.menu(move).getItems()));

            w.dockers("Floating Dockers", "Transport", "Float");
            assertEquals(List.of("Visible", "Bring Forward", "Kill / Hide", "---", "Show Floating",
                "Send to Edge Bar", "Return to Toolbar Row", "---", "Move To"), texts(w.menu(transport).getItems()));
            assertEquals(List.of("Show Floating", "Send to Edge Bar", "Hide Floating", "Return to Toolbar Row"),
                texts(w.menu(move).getItems()));

            w.dockers("Floating Dockers", "Transport", "Send to Edge Bar");
            assertEquals(List.of("Visible", "Restore", "(Kill / Hide)", "---", "Show Floating",
                "Show From Edge Bar", "Return to Toolbar Row", "---", "Move To"), texts(w.menu(transport).getItems()));
            assertEquals(List.of("Show Floating", "Show From Edge Bar", "Hide Floating", "Return to Toolbar Row"),
                texts(w.menu(move).getItems()));
        });
    }

    @Test void aHiddenPanelLeavesItsContainerAndReturnsToIt() throws Exception {
        withWindow(w -> {
            Region preview = w.slot("Preview").orElseThrow();
            SplitPane top = group(preview);
            assertEquals(List.of(w.slot("Scene Inspector").orElseThrow(), preview), top.getItems());

            w.dockers("Main Dockers", "Preview", "Visible");
            assertEquals(List.of(w.slot("Scene Inspector").orElseThrow()), top.getItems());
            assertEquals("dock.hiddenItems=expression-preview,code,preview\ndock.slot.preview=-\n", w.changes());

            ((Button) w.slot("Scene Inspector").orElseThrow().lookup(".puppeteer-dock-slot-close")).fire();
            assertTrue(top.getItems().isEmpty());
            assertFalse(top.isVisible());
            assertFalse(top.isManaged());

            w.dockers("Main Dockers", "Preview", "Restore");
            w.dockers("Main Dockers", "Scene Inspector", "Visible");
            assertEquals(List.of(w.slot("Scene Inspector").orElseThrow(), preview), top.getItems());
            assertTrue(top.isVisible());
            assertEquals("", w.changes());

            w.dockers("Restore All Dockers");
            assertEquals(3, top.getItems().size());
            assertTrue(w.window.isCodePaneVisible());
            assertEquals("dock.hiddenItems=\ndock.slot.code=code\ndock.slot.expression-preview=expression-preview\n",
                w.changes());
        });
    }

    @Test void panelsInOneContainerAreTabs() throws Exception {
        withWindow(w -> {
            w.dockers("Main Dockers", "Code", "Move To", "Timeline Area (Timeline)");
            Region slot = w.slot("Code").orElseThrow();
            assertEquals(List.of("Timeline", "[Code]"), tabs(slot));
            assertEquals("dock.hiddenItems=expression-preview\ndock.slot.timeline-panel=timeline-panel|code\n",
                w.changes());
            assertEquals("Timeline Area (Code +1)",
                w.menu("Layout", "Dockers", "Main Dockers", "Preview", "Move To").getItems().get(8).getText());

            ((ToggleButton) slot.lookup(".puppeteer-dock-slot-tab")).fire();
            assertSame(slot, w.slot("Timeline").orElseThrow());
            assertEquals(List.of("[Timeline]", "Code"), tabs(slot));
            assertTrue(w.window.timelinePanel.isVisible());

            ((Button) slot.lookup(".puppeteer-dock-slot-close")).fire();
            assertSame(slot, w.slot("Code").orElseThrow());
            assertEquals(List.of(), tabs(slot));
            assertEquals("dock.hiddenItems=expression-preview,timeline-panel\ndock.slot.timeline-panel=code\n",
                w.changes());

            // A shown panel goes back to its own container, next to what is there now.
            w.dockers("Main Dockers", "Timeline", "Visible");
            assertEquals(List.of("Code", "[Timeline]"), tabs(slot));
        });
    }

    @Test void aNewContainerDisappearsWithItsLastPanel() throws Exception {
        withWindow(w -> {
            SplitPane bottom = group(w.slot("Timeline").orElseThrow());
            w.dockers("Main Dockers", "Code", "Move To", "New Bottom Container");
            assertEquals(3, bottom.getItems().size());
            assertSame(w.slot("Code").orElseThrow(), bottom.getItems().get(2));
            String saved = "dock.dynamicSlots=custom-dock-1@workspace-bottom\n"
                + "dock.hiddenItems=expression-preview\ndock.slot.custom-dock-1=code\n";
            assertEquals(saved, w.changes());
            assertEquals("custom-dock-1 Area (Code)",
                w.menu("Layout", "Dockers", "Main Dockers", "Code", "Move To").getItems().get(10).getText());

            w.dockers("Main Dockers", "Code", "Move To", "New Top Container");
            assertEquals(2, bottom.getItems().size());
            assertSame(group(w.slot("Preview").orElseThrow()), group(w.slot("Code").orElseThrow()));
            assertEquals("custom-dock-2@workspace-top", w.saved("dock.dynamicSlots"));

            w.dockers("Main Dockers", "Code", "Move To", "New Side Container");
            assertEquals("custom-dock-3@workspace-main", w.saved("dock.dynamicSlots"));
            w.dockers("Main Dockers", "Code", "Kill / Hide");
            assertEquals("", w.saved("dock.dynamicSlots"));
            // The panel has a container of its own, which is used again.
            w.dockers("Main Dockers", "Code", "Restore");
            assertEquals("code", w.saved("dock.slot.code"));
        });
    }

    @Test void aDroppedPanelJoinsAContainerOrGetsANewOne() throws Exception {
        withWindow(w -> {
            Region inspector = w.slot("Scene Inspector").orElseThrow();
            assertTrue(accepts(inspector, SLOT_DRAG + "timeline-panel"));
            // The split pane behind a container takes its own panel, but dropping it changes nothing.
            assertTrue(accepts(inspector, SLOT_DRAG + "entities"));
            assertFalse(accepts(inspector, TOOLBAR_DRAG + "toolbar-snap"));
            assertFalse(accepts(inspector, "some text"));

            assertTrue(drop(inspector, SLOT_DRAG + "timeline-panel", 5, 5));
            assertEquals(List.of("Scene Inspector", "[Timeline]"), tabs(inspector));
            assertEquals("dock.slot.entities=entities|timeline-panel\ndock.slot.timeline-panel=-\n", w.changes());
            assertFalse(drop(inspector, SLOT_DRAG + "entities", 5, 5));
            assertFalse(drop(inspector, SLOT_DRAG + "gone", 5, 5));
            assertFalse(drop(inspector, TOOLBAR_DRAG + "toolbar-snap", 5, 5));

            SplitPane bottom = group(w.slot("Keyframes").orElseThrow());
            assertTrue(accepts(bottom, SLOT_DRAG + "entities"));
            assertFalse(accepts(bottom, TOOLBAR_DRAG + "toolbar-snap"));
            assertTrue(drop(bottom, SLOT_DRAG + "entities", 5, 5));
            assertEquals(List.of(w.slot("Keyframes").orElseThrow(), w.slot("Timeline").orElseThrow()),
                bottom.getItems());
            assertEquals("""
                dock.dynamicSlots=custom-dock-1@workspace-bottom
                dock.slot.custom-dock-1=timeline-panel
                dock.slot.timeline-panel=-
                """, w.changes());
        });
    }

    @Test void toolbarsFloatInRowsAndReturn() throws Exception {
        withWindow(w -> {
            for (String toolbar : List.of("Transport", "History", "Presets", "Track", "Snap")) {
                w.dockers("Floating Dockers", toolbar, "Float");
            }
            assertEquals("""
                floatingDocker.toolbar-history=238.0,18.0
                floatingDocker.toolbar-presets=458.0,18.0
                floatingDocker.toolbar-property=678.0,18.0
                floatingDocker.toolbar-snap=18.0,94.0
                floatingDocker.toolbar-transport=18.0,18.0
                """, w.changes());

            w.dockers("Floating Dockers", "History", "Move To", "Hide Floating");
            assertFalse(visible(w, "Floating Dockers", "History"));
            assertEquals("expression-preview,code,toolbar-history", w.saved("dock.hiddenItems"));
            w.dockers("Floating Dockers", "History", "Show Floating");
            assertTrue(visible(w, "Floating Dockers", "History"));
            assertEquals(238, w.floating("History").orElseThrow().getLayoutX());

            w.dockers("Floating Dockers", "Transport", "Return to Toolbar Row");
            w.dockers("Floating Dockers", "History", "Move To", "Return to Toolbar Row");
            assertTrue(w.floating("Transport").isEmpty());
            Node row = w.window.getScene().lookup("#puppeteer-toolbar-row");
            assertTrue(row.isVisible() && row.isManaged());
            var content = (AnimatedToolbarPane) ((javafx.scene.control.ScrollPane) row).getContent();
            assertEquals(2, content.getClustersSnapshot().size());
            assertEquals("""
                dock.toolbarOrder=toolbar-transport,toolbar-history
                floatingDocker.toolbar-presets=458.0,18.0
                floatingDocker.toolbar-property=678.0,18.0
                floatingDocker.toolbar-snap=18.0,94.0
                """, w.changes());

            w.dockers("Floating Dockers", "Transport", "Kill / Hide");
            assertEquals("toolbar-history", w.saved("dock.toolbarOrder"));
            w.dockers("Floating Dockers", "Transport", "Visible");
            assertEquals("toolbar-history,toolbar-transport", w.saved("dock.toolbarOrder"));
        });
    }

    @Test void aToolbarFloatsWhereItIsDropped() throws Exception {
        withWindow(w -> {
            Node layer = w.window.getScene().getRoot().lookup(".puppeteer-floating-docker-layer");
            assertTrue(accepts(layer, TOOLBAR_DRAG + "toolbar-snap"));
            assertFalse(accepts(layer, SLOT_DRAG + "preview"));
            assertFalse(drop(layer, SLOT_DRAG + "preview", 500, 400));

            assertTrue(drop(layer, TOOLBAR_DRAG + "toolbar-snap", 500, 400));
            assertEquals("floatingDocker.toolbar-snap=460.0,385.0\n", w.changes());
            assertTrue(drop(layer, TOOLBAR_DRAG + "toolbar-snap", 340, 215));
            assertEquals("floatingDocker.toolbar-snap=300.0,200.0\n", w.changes());
            assertEquals(1, w.window.getScene().getRoot().lookupAll(".puppeteer-floating-docker").size());
        });
    }

    @Test void edgeBarHoldsToolbars() throws Exception {
        withWindow(w -> {
            assertEquals(List.of("Enabled", "Side", "Add Docker", "---", "(Show Panel)", "(Pop Out All)",
                "(Kill / Hide All)"), texts(edgeBar(w).getItems()));
            assertEquals(List.of("Left", "Right", "Top", "Bottom"), texts(edgeBar(w, "Side").getItems()));
            assertEquals(14, edgeBar(w, "Add Docker").getItems().size());

            w.dockers("Floating Dockers", "Edge Bar", "Add Docker", "Snap");
            w.dockers("Floating Dockers", "Transport", "Float");
            w.dockers("Floating Dockers", "Transport", "Send to Edge Bar");
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Left");
            assertTrue(inEdgeBar(w.floating("Snap").orElseThrow()));
            assertTrue(inEdgeBar(w.floating("Transport").orElseThrow()));
            assertEquals(List.of("Enabled", "Side", "Add Docker", "---", "Show Panel", "Pop Out All",
                "Kill / Hide All"), texts(edgeBar(w).getItems()));
            assertEquals(12, edgeBar(w, "Add Docker").getItems().size());
            assertEquals("""
                edgeBar.edge=LEFT
                edgeBar.enabled=true
                edgeBar.items=toolbar-snap,toolbar-transport
                floatingDocker.toolbar-snap=0.0,0.0
                floatingDocker.toolbar-transport=0.0,0.0
                """, w.changes());

            // A toolbar that leaves the bar floats next to it, in the middle of the window.
            w.dockers("Floating Dockers", "Snap", "Show From Edge Bar");
            Region snap = w.floating("Snap").orElseThrow();
            assertFalse(inEdgeBar(snap));
            assertEquals(24, snap.getLayoutX());
            assertEquals("toolbar-transport", w.saved("edgeBar.items"));

            w.dockers("Floating Dockers", "Edge Bar", "Kill / Hide All");
            assertEquals("", w.saved("edgeBar.items"));
            assertEquals("expression-preview,code,toolbar-transport", w.saved("dock.hiddenItems"));
            w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Top");
            w.dockers("Floating Dockers", "Edge Bar", "Pop Out All");
            assertEquals("", w.saved("edgeBar.items"));
            assertEquals(24, w.floating("Snap").orElseThrow().getLayoutY(), 12.0);

            w.dockers("Floating Dockers", "Edge Bar", "Enabled");
            assertEquals("false", w.saved("edgeBar.enabled"));
        });
    }

    @Test void popOutAllSeparatesTheToolbarHeaders() throws Exception {
        withWindow(w -> {
            for (String title : List.of("Transport", "Snap", "History")) {
                w.dockers("Floating Dockers", title, "Send to Edge Bar");
            }
            w.dockers("Floating Dockers", "Edge Bar", "Pop Out All");
            var positions = Stream.of("Transport", "Snap", "History")
                .map(title -> w.floating(title).orElseThrow())
                .map(node -> List.of(node.getLayoutX(), node.getLayoutY())).distinct().count();
            assertEquals(3, positions);
        });
    }

    @Test void edgeBarIsMovedAndResizedWithTheMouse() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "Edge Bar", "Enabled");
            Region handle = (Region) control(w, "Edge Bar");
            assertEquals(new BoundingBox(1592, 290, 294, 420), area(handle.getParent()));

            handle.getOnMousePressed().handle(mouse(MouseEvent.MOUSE_PRESSED, 1595, 500));
            handle.getOnMouseDragged().handle(mouse(MouseEvent.MOUSE_DRAGGED, 400, 8));
            handle.getOnMouseReleased().handle(mouse(MouseEvent.MOUSE_RELEASED, 400, 8));
            assertEquals("TOP", w.saved("edgeBar.edge"));
            assertEquals((400 - 143) / (1600.0 - 286), Double.parseDouble(w.saved("edgeBar.offset")), 1e-4);
            assertEquals(new BoundingBox(257, 0, 286, 428), area(handle.getParent()));
            assertEquals(78, handle.getWidth());

            ((ToggleButton) control(w, "Resize edge bar")).fire();
            Region grip = handle.getParent().getChildrenUnmodifiable().stream()
                .filter(node -> node.getClass() == Region.class).map(Region.class::cast).findFirst().orElseThrow();
            assertTrue(grip.isVisible());
            grip.getOnMousePressed().handle(mouse(MouseEvent.MOUSE_PRESSED, 540, 410));
            grip.getOnMouseDragged().handle(mouse(MouseEvent.MOUSE_DRAGGED, 640, 110));
            grip.getOnMouseReleased().handle(mouse(MouseEvent.MOUSE_RELEASED, 640, 110));
            assertEquals("386.0000", w.saved("edgeBar.width"));
            assertEquals("180.0000", w.saved("edgeBar.height"));
            ((ToggleButton) control(w, "Resize edge bar")).fire();
            assertFalse(grip.isVisible());
        });
    }

    @Test void floatingToolbarsFollowTheDensityOfTheToolbar() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "History", "Float");
            Region button = w.floating("History").orElseThrow().lookupAll(".puppeteer-toolbar-icon-button").stream()
                .filter(node -> !node.getStyleClass().contains("puppeteer-dock-slot-close"))
                .map(Region.class::cast).findFirst().orElseThrow();
            assertEquals(30, button.getPrefWidth());
            assertEquals(24, button.getPrefHeight());
            w.window.setToolbarLayoutMode(AnimatedToolbarPane.LayoutMode.DYNAMIC);
            assertEquals(36, button.getPrefWidth());
            assertEquals(32, button.getPrefHeight());
            assertEquals("DYNAMIC", w.saved("toolbar.layoutMode"));
            w.window.setToolbarLayoutMode(AnimatedToolbarPane.LayoutMode.COMPACT);
            assertEquals(30, button.getPrefWidth());
        });
    }

    @Test void aToolbarDraggedOutOfTheWindowLeavesATabAtTheEdge() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "History", "Float");
            Region history = w.floating("History").orElseThrow();
            drag(history, 50, 30, 1595, 500);
            assertEquals("expression-preview,code,toolbar-history", w.saved("dock.hiddenItems"));
            Button tab = restoreTab(w, "< History");
            assertTrue(tab.isVisible());
            assertEquals(1600 - 3 - tab.getPrefWidth(), tab.getLayoutX(), 1e-6);

            tab.fire();
            assertTrue(tab.isMouseTransparent());
            assertTrue(history.isVisible());
            assertEquals("expression-preview,code", w.saved("dock.hiddenItems"));
            assertTrue(history.getLayoutX() < 1600 - 100, "It is back in view at " + history.getLayoutX());
        });
    }

    @Test void aToolbarDraggedToTheEdgeBarGoesIntoIt() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "Edge Bar", "Enabled");
            w.dockers("Floating Dockers", "History", "Float");
            Region history = w.floating("History").orElseThrow();
            drag(history, 50, 30, 1595, 500);
            assertTrue(inEdgeBar(history));
            assertEquals("toolbar-history", w.saved("edgeBar.items"));
            // It stays there when its header is dragged inside the bar.
            drag(history, 50, 30, 400, 300);
            assertEquals("toolbar-history", w.saved("edgeBar.items"));
            assertEquals(0, history.getLayoutX());
        });
    }

    @Test void theLayoutIsRestoredInANewWindow() throws Exception {
        String[] saved = {""};
        withWindow(w -> {
            w.dockers("Main Dockers", "Code", "Move To", "New Bottom Container");
            w.dockers("Main Dockers", "Keyframes", "Move To", "Timeline Area (Timeline)");
            w.dockers("Main Dockers", "Scene Inspector", "Kill / Hide");
            w.dockers("Floating Dockers", "Transport", "Float");
            w.dockers("Floating Dockers", "History", "Float");
            w.dockers("Floating Dockers", "Help", "Float");
            drag(w.floating("History").orElseThrow(), 300, 30, 600, 330);
            w.dockers("Floating Dockers", "Help", "Kill / Hide");
            w.dockers("Floating Dockers", "Presets", "Visible");
            w.dockers("Floating Dockers", "Presets", "Kill / Hide");
            w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Bottom");
            saved[0] = w.saved();
            assertEquals("""
                dock.dynamicSlots=custom-dock-1@workspace-bottom
                dock.hiddenItems=expression-preview,entities,toolbar-help,toolbar-presets
                dock.slot.custom-dock-1=code
                dock.slot.entities=-
                dock.slot.keyframes-panel=-
                dock.slot.timeline-panel=timeline-panel|keyframes-panel
                edgeBar.edge=BOTTOM
                edgeBar.enabled=true
                edgeBar.items=toolbar-snap
                floatingDocker.toolbar-help=458.0,18.0
                floatingDocker.toolbar-history=538.0,318.0
                floatingDocker.toolbar-snap=0.0,0.0
                floatingDocker.toolbar-transport=18.0,18.0
                """, w.changes());
        });
        withWindow(w -> {
            assertTrue(w.slot("Scene Inspector").isEmpty());
            assertEquals(List.of("[Timeline]", "Keyframes"), tabs(w.slot("Timeline").orElseThrow()));
            assertSame(group(w.slot("Timeline").orElseThrow()), group(w.slot("Code").orElseThrow()));
            assertEquals(538, w.floating("History").orElseThrow().getLayoutX());
            assertTrue(inEdgeBar(w.floating("Snap").orElseThrow()));
            assertFalse(w.floating("Help").orElseThrow().isVisible());
            assertFalse(visible(w, "Floating Dockers", "Presets"));
            // Choosing the same side saves the layout as the window sees it.
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Bottom");
            assertEquals(saved[0], w.saved());
            assertFalse(w.window.getScene().lookup("#puppeteer-toolbar-row").isManaged());

            // Ids of new containers go on after the restored one.
            w.dockers("Main Dockers", "Preview", "Move To", "New Side Container");
            assertEquals("custom-dock-1@workspace-bottom,custom-dock-2@workspace-main", w.saved("dock.dynamicSlots"));
        });
    }

    @Test void anOldOrDamagedLayoutKeepsEveryPanelReachable() throws Exception {
        write("""
            dock.dynamicSlots=custom-dock-7@workspace-top,custom-dock-8@gone,broken,@workspace-top
            dock.hiddenItems=gone,code
            dock.slot.custom-dock-7=toolbar-snap|preview
            dock.slot.entities=preview|gone
            dock.slot.timeline-panel=-
            edgeBar.edge=middle
            edgeBar.items=preview,gone
            edgeBar.offset=7
            edgeBar.width=3
            floatingDocker.toolbar-transport=here
            floatingDocker.toolbar-history=NaN,5
            floatingDocker.preview=1,2
            """);
        withWindow(w -> {
            assertEquals(List.of("Preview", "[Scene Inspector]"), tabs(w.slot("Scene Inspector").orElseThrow()));
            assertTrue(w.slot("Snap").isPresent());
            assertEquals(18, w.floating("Transport").orElseThrow().getLayoutX());
            assertEquals(18, w.floating("History").orElseThrow().getLayoutY());
            assertEquals(2, w.window.getScene().getRoot().lookupAll(".puppeteer-floating-docker").size());
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Right");
            assertEquals("""
                dock.dynamicSlots=custom-dock-7@workspace-top
                dock.hiddenItems=code
                dock.slot.custom-dock-7=toolbar-snap
                dock.slot.entities=preview|entities
                dock.slot.expression-preview=expression-preview
                dock.slot.preview=-
                edgeBar.enabled=true
                edgeBar.offset=1.0000
                edgeBar.width=220.0000
                floatingDocker.toolbar-history=18.0,18.0
                floatingDocker.toolbar-transport=18.0,18.0
                """, w.changes().replaceAll("dock.toolbarOrder=.*\n", ""));

            // A toolbar in a container, which the menus no longer offer, can be dropped anywhere to float.
            Node layer = w.window.getScene().getRoot().lookup(".puppeteer-floating-docker-layer");
            assertTrue(drop(layer, SLOT_DRAG + "custom-dock-7", 540, 415));
            assertEquals("", w.saved("dock.dynamicSlots"));
            assertEquals(500, w.floating("Snap").orElseThrow().getLayoutX());
        });
    }

    @Test void resetPutsPanelsBackAndKeepsFloatingToolbars() throws Exception {
        withWindow(w -> {
            w.dockers("Main Dockers", "Code", "Move To", "New Bottom Container");
            w.dockers("Main Dockers", "Keyframes", "Move To", "Timeline Area (Timeline)");
            w.dockers("Main Dockers", "Scene Inspector", "Kill / Hide");
            w.dockers("Floating Dockers", "Transport", "Float");
            w.dockers("Floating Dockers", "History", "Float");
            w.dockers("Floating Dockers", "History", "Kill / Hide");

            w.dockers("Reset Dock Arrangement");
            for (String panel : List.of("Scene Inspector", "Preview", "Expression Preview", "Keyframes", "Timeline",
                "Code")) {
                assertEquals(List.of(), tabs(w.slot(panel).orElseThrow()), panel);
            }
            assertTrue(w.slot("Code").orElseThrow().getParent().isVisible());
            assertEquals("""
                dock.hiddenItems=
                dock.slot.code=code
                dock.slot.expression-preview=expression-preview
                floatingDocker.toolbar-history=238.0,18.0
                floatingDocker.toolbar-transport=18.0,18.0
                """, w.changes().replaceAll("(dock.slot.custom-dock-1|dock.toolbarOrder)=.*\n", ""));
            assertTrue(w.floating("History").orElseThrow().isVisible());
            // Reset does not add unopened tools to the row.
            assertEquals("", w.saved("dock.toolbarOrder"));
        });
    }

    @Test void previewFocusBorrowsPanelsAndGivesThemBack() throws Exception {
        withWindow(w -> {
            w.window.setScene(new JesScene2D());
            w.dockers("Main Dockers", "Code", "Move To", "Timeline Area (Timeline)");
            w.dockers("Main Dockers", "Preview", "Move To", "New Bottom Container");
            Region shared = w.slot("Code").orElseThrow();
            Region preview = w.slot("Preview").orElseThrow();
            String before = w.saved();

            w.window.togglePreviewFocusMode();
            assertTrue(w.window.isPreviewFullscreenActive());
            assertFalse(isInside(w.window.timelinePanel, shared));
            assertFalse(isInside(w.window.animationPreview, preview));
            assertTrue(w.window.timelinePanel.isVisible());

            w.window.togglePreviewFocusMode();
            assertTrue(isInside(w.window.animationPreview, preview));
            assertEquals(List.of("Timeline", "[Code]"), tabs(shared));
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Right");
            assertEquals(before, w.saved());

            // Moving or hiding a borrowed panel ends the focus mode first.
            w.window.togglePreviewFocusMode();
            w.dockers("Main Dockers", "Timeline", "Kill / Hide");
            assertFalse(w.window.isPreviewFullscreenActive());
            assertEquals("code", w.saved("dock.slot.timeline-panel"));
            w.window.togglePreviewFocusMode();
            w.dockers("Main Dockers", "Preview", "Move To", "Preview Area (Empty)");
            assertFalse(w.window.isPreviewFullscreenActive());
            assertEquals("preview", w.saved("dock.slot.preview"));
            w.window.togglePreviewFocusMode();
            w.dockers("Main Dockers", "Code", "Kill / Hide");
            assertTrue(w.window.isPreviewFullscreenActive());
            w.dockers("Reset Dock Arrangement");
            assertFalse(w.window.isPreviewFullscreenActive());
        });
    }

    @Test void resetAndRestoreShowPanelsThatWereInALaterContainer() throws Exception {
        withWindow(w -> {
            w.dockers("Main Dockers", "Preview", "Move To", "Timeline Area (Timeline)");
            w.dockers("Main Dockers", "Scene Inspector", "Move To", "New Bottom Container");
            w.dockers("Reset Dock Arrangement");
            assertTrue(isFilled(w.slot("Preview").orElseThrow()));
            assertTrue(isFilled(w.slot("Scene Inspector").orElseThrow()));
            w.dockers("Main Dockers", "Preview", "Move To", "Scene Inspector Area (Scene Inspector)");
            w.dockers("Main Dockers", "Scene Inspector", "Kill / Hide");
            assertEquals("preview", w.saved("dock.slot.entities"));
        });
        withWindow(w -> assertTrue(isFilled(w.slot("Preview").orElseThrow())));
    }

    @Test void aToolbarInTheEdgeBarCanBeRestoredLikeAnyOther() throws Exception {
        withWindow(w -> {
            for (String entry : List.of("Visible", "Restore", "Restore All Dockers", "Reset Dock Arrangement")) {
                w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
                if (entry.contains(" ")) w.dockers(entry);
                else w.dockers("Floating Dockers", "Snap", entry);
                assertFalse(inEdgeBar(w.floating("Snap").orElseThrow()), entry);
                assertEquals("", w.saved("edgeBar.items"));
                // It stays when the edge bar is filled again.
                w.dockers("Floating Dockers", "Edge Bar", "Side", "Left");
                assertTrue(w.floating("Snap").orElseThrow().isVisible(), entry);
            }
        });
    }

    @Test void aToolbarCanBeDraggedOutOfTheEdgeBarByItsContent() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
            Node layer = w.window.getScene().getRoot().lookup(".puppeteer-floating-docker-layer");
            assertTrue(drop(layer, TOOLBAR_DRAG + "toolbar-snap", 540, 415));
            assertEquals("", w.saved("edgeBar.items"));
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Left");
            assertFalse(inEdgeBar(w.floating("Snap").orElseThrow()));
            assertEquals(1, w.window.getScene().getRoot().lookupAll(".puppeteer-floating-docker").size());
        });
    }

    @Test void aToolbarLeavesAContainerFromAnOldLayoutWhole() throws Exception {
        for (boolean dropped : List.of(true, false)) {
            write("dock.dynamicSlots=custom-dock-7@workspace-top\ndock.slot.custom-dock-7=toolbar-snap\n");
            withWindow(w -> {
                if (dropped) {
                    Node layer = w.window.getScene().getRoot().lookup(".puppeteer-floating-docker-layer");
                    assertTrue(drop(layer, SLOT_DRAG + "custom-dock-7", 540, 415));
                } else {
                    w.dockers("Floating Dockers", "Snap", "Float");
                }
                assertTrue(w.slot("Snap").isEmpty(), "dropped " + dropped);
                assertEquals("", w.saved("dock.dynamicSlots"));
                Region snap = w.floating("Snap").orElseThrow();
                assertTrue(((javafx.scene.layout.BorderPane) snap).getCenter().isVisible(), "dropped " + dropped);
            });
        }
    }

    @Test void panelsMoveWithoutAProject() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                assertFalse(window.isCodePaneVisible());
                window.setCodePaneVisible(true);
                assertTrue(window.isCodePaneVisible());
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
        });
    }

    private void withWindow(Consumer<DockingTestWindow> test) throws Exception {
        FxToolkit.runFx(() -> {
            try (var w = new DockingTestWindow(root)) {
                test.accept(w);
            }
        });
    }

    private void write(String layout) throws Exception {
        Path prefs = root.resolve("config/puppeteer/workspace.properties");
        Files.createDirectories(prefs.getParent());
        Files.writeString(prefs, layout);
    }

    private static boolean visible(DockingTestWindow w, String group, String title) {
        return ((CheckMenuItem) w.item("Layout", "Dockers", group, title, "Visible")).isSelected();
    }

    private static Menu edgeBar(DockingTestWindow w, String... path) {
        String[] full = new String[path.length + 4];
        System.arraycopy(new String[] {"Layout", "Dockers", "Floating Dockers", "Edge Bar"}, 0, full, 0, 4);
        System.arraycopy(path, 0, full, 4, path.length);
        return w.menu(full);
    }

    /** Returns the control of the edge bar with this description. */
    private static Node control(DockingTestWindow w, String description) {
        Parent root = w.window.getScene().getRoot();
        return Stream.concat(root.lookupAll(".button").stream(), root.lookupAll(".toggle-button").stream())
            .filter(node -> description.equals(node.getAccessibleText())).findFirst().orElseThrow();
    }

    /** Returns the place of a pane in whole pixels, without its shadow. */
    private static Bounds area(Parent pane) {
        return new BoundingBox(Math.round(pane.getLayoutX()), Math.round(pane.getLayoutY()),
            Math.round(((Region) pane).getWidth()), Math.round(((Region) pane).getHeight()));
    }

    private static Button restoreTab(DockingTestWindow w, String text) {
        return w.window.getScene().getRoot().lookupAll(".puppeteer-floating-docker-restore-tab").stream()
            .map(Button.class::cast).filter(tab -> text.equals(tab.getText())).findFirst().orElseThrow();
    }

    /** Returns the split pane that holds a container. */
    private static SplitPane group(Node slot) {
        for (Parent parent = slot.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof SplitPane split) return split;
        }
        throw new AssertionError("Not in a split pane");
    }

    /** Returns whether a container really shows the panel that its title names. */
    private static boolean isFilled(Region slot) {
        Parent body = (Parent) slot.lookup(".puppeteer-dock-slot-body");
        return body.getChildrenUnmodifiable().size() == 1 && body.getChildrenUnmodifiable().get(0).isVisible();
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current == ancestor) return true;
        }
        return false;
    }
}
