package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.DockingTestWindow.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** A docking workspace without a Puppeteer window: two panels, two toolbars, and a host that writes down its calls. */
@ExtendWith(FxToolkitExtension.class)
class DockingWorkspaceFxTest {
    private final List<String> calls = new ArrayList<>();

    @Test void theHostHearsAboutEachChangeAfterwards() throws Exception {
        FxToolkit.runFx(() -> {
            var docking = workspace();
            assertEquals(List.of(), calls);
            docking.hide("a");
            assertEquals(List.of("moves a", "save", "changed"), calls);
            assertFalse(docking.isVisible("a"));
            calls.clear();
            docking.hide("a");
            docking.hide("unknown");
            docking.show("b");
            assertEquals(List.of(), calls);

            docking.reset();
            assertEquals("all move", calls.get(0));
            assertEquals(1, calls.stream().filter("save"::equals).count());
            assertTrue(docking.isVisible("a"));
            calls.clear();
            docking.restore(PuppeteerWorkspacePrefs.transientPrefs());
            assertEquals(List.of(), calls);
        });
    }

    @Test void aContainerOffersItsPanelAndAllPanels() throws Exception {
        FxToolkit.runFx(() -> {
            var docking = workspace();
            var menus = new DockMenus(docking);
            DockSlot slot = docking.slots().get(0);
            ContextMenu menu = menus.createSlotMenu(slot);
            assertEquals(List.of("Kill / Hide Panel A", "Move Panel A to New Container", "Move To", "---",
                "Restore All Dockers", "Reset Dock Arrangement"), texts(menu.getItems()));
            assertEquals(List.of("New Top Container", "New Side Container", "New Bottom Container", "---",
                "Panel A Area (Panel A)", "Panel B Area (Panel B)"), texts(((Menu) menu.getItems().get(2)).getItems()));

            assertTrue(docking.moveToSlot(slot.active(), "b"));
            assertFalse(docking.moveToSlot(docking.items().get(3), "unknown"));
            assertEquals(List.of("Restore All Dockers", "Reset Dock Arrangement"),
                texts(menus.createSlotMenu(slot).getItems()));
            assertEquals("Split Panel A to New Container",
                menus.createSlotMenu(docking.slots().get(1)).getItems().get(1).getText());
        });
    }

    @Test void aToolbarOffersWhatIsPossibleWhereItIs() throws Exception {
        FxToolkit.runFx(() -> {
            var docking = workspace();
            var menus = new DockMenus(docking);
            DockItem one = docking.items().get(0);
            DockItem two = docking.items().get(1);
            docking.floatToolbar(one);
            docking.floatToolbar(two);
            assertEquals(List.of("(Unsnap This Docker)", "(Unsnap Cluster)", "---", "Send to Edge Bar",
                "Kill / Hide One", "Return to Toolbar Row"), texts(menus.createToolbarMenu(one).getItems()));

            var prefs = PuppeteerWorkspacePrefs.transientPrefs();
            docking.save(prefs);
            prefs.setString(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_SNAP_LINKS, "toolbar-one~toolbar-two");
            docking.restore(prefs);
            ContextMenu menu = menus.createToolbarMenu(one);
            assertEquals("Unsnap This Docker", texts(menu.getItems()).get(0));
            assertEquals("Unsnap Cluster", texts(menu.getItems()).get(1));
            menu.getItems().get(1).fire();
            assertFalse(docking.isLinked(two));

            docking.sendToEdgeBar(one);
            assertEquals(List.of("(Unsnap This Docker)", "(Unsnap Cluster)", "---", "Pop Out From Edge Bar",
                "Kill / Hide One", "Return to Toolbar Row"), texts(menus.createToolbarMenu(one).getItems()));
            assertEquals(List.of("Two"), texts(menus.createAddToEdgeBarMenu().getItems()));
            docking.sendToEdgeBar(two);
            assertEquals(List.of("(No Available Floating Dockers)"),
                texts(menus.createAddToEdgeBarMenu().getItems()));
        });
    }

    @Test void borrowedPanelsReturnEvenIfTheirContainerIsGone() throws Exception {
        FxToolkit.runFx(() -> {
            var docking = workspace();
            DockItem a = docking.items().get(2);
            docking.moveToNewSlot(a, DockingWorkspace.GROUP_TOP);
            DockSlot made = docking.slots().get(2);
            BorrowedPanels borrowed = docking.borrow("a", "unknown");
            assertFalse(a.content().isVisible());
            made.clear();
            assertEquals(2, docking.slots().size());
            borrowed.giveBack();
            assertSame(a, docking.slots().get(0).active());
            assertTrue(a.content().isVisible());
        });
    }

    private DockingWorkspace workspace() {
        var docking = new DockingWorkspace(new DockingWorkspace.Host() {
            @Override public void beforePanelMoves(DockItem panel) {
                calls.add("moves " + panel.id());
            }

            @Override public void beforeAllPanelsMove() {
                calls.add("all move");
            }

            @Override public void arrangementChanged() {
                calls.add("changed");
            }

            @Override public void saveArrangement() {
                calls.add("save");
            }
        });
        docking.addToolbar(new CollapsibleToolbarCluster("toolbar-one", "One", new Label("one")));
        docking.addToolbar(new CollapsibleToolbarCluster("toolbar-two", "Two", new Label("two")));
        var split = new SplitPane();
        docking.addGroup(DockingWorkspace.GROUP_TOP, split);
        docking.addPanel("a", "Panel A", new Label("a"), DockingWorkspace.GROUP_TOP);
        docking.addPanel("b", "Panel B", new Label("b"), DockingWorkspace.GROUP_TOP);
        new Scene(new StackPane(split, docking.layer()), 1200, 800);
        return docking;
    }
}
