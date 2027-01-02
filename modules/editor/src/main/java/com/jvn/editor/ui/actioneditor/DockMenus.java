package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;

/**
 * The menus for moving, hiding and showing the panels and toolbars of a {@link DockingWorkspace}: one in the menu bar,
 * and those that open on containers, floating toolbars and the edge bar.
 *
 * <p>A menu shows what was possible when it was created. Create or fill it again each time it opens.
 */
final class DockMenus {
    private final DockingWorkspace docking;

    /** Creates menus that act on a workspace. It isn't used before the first menu is created. */
    DockMenus(DockingWorkspace docking) {
        this.docking = docking;
    }

    /** Replaces the entries of a menu with all panels and toolbars, each with its own submenu. */
    void fillDockersMenu(Menu menu) {
        Menu panels = new Menu("Main Dockers");
        Menu toolbars = new Menu("Floating Dockers");
        toolbars.getItems().addAll(createEdgeBarMenu(), new SeparatorMenuItem());
        for (DockItem item : docking.items()) {
            (item.isToolbar() ? toolbars : panels).getItems().add(createItemMenu(item));
        }
        menu.getItems().setAll(
            entry("Restore All Dockers", docking::showAll),
            entry("Reset Dock Arrangement", docking::reset),
            new SeparatorMenuItem(),
            panels,
            toolbars);
    }

    private Menu createItemMenu(DockItem item) {
        boolean shown = docking.isVisible(item);
        CheckMenuItem visible = new CheckMenuItem("Visible");
        visible.setSelected(shown);
        visible.setOnAction(event -> {
            if (visible.isSelected()) docking.show(item);
            else docking.hide(item);
        });
        Menu menu = new Menu(item.title());
        menu.getItems().addAll(
            visible,
            entry(shown ? "Bring Forward" : "Restore", () -> docking.show(item)),
            entry("Kill / Hide", shown, () -> docking.hide(item)),
            new SeparatorMenuItem());
        if (item.isToolbar()) {
            menu.getItems().addAll(
                createFloatEntry(item), createEdgeBarEntry(item), createReturnEntry(item), new SeparatorMenuItem());
        }
        menu.getItems().add(createMoveMenu(item));
        return menu;
    }

    private Menu createEdgeBarMenu() {
        CheckMenuItem enabled = new CheckMenuItem("Enabled");
        enabled.setSelected(docking.isEdgeBarEnabled());
        enabled.setOnAction(event -> docking.setEdgeBarEnabled(enabled.isSelected()));

        Menu side = new Menu("Side");
        ToggleGroup sides = new ToggleGroup();
        for (DockEdge edge : DockEdge.values()) {
            RadioMenuItem entry = new RadioMenuItem(edge.label());
            entry.setToggleGroup(sides);
            entry.setSelected(edge == docking.edgeBarEdge());
            entry.setOnAction(event -> docking.setEdgeBarEdge(edge));
            side.getItems().add(entry);
        }

        Menu add = new Menu("Add Docker");
        add.getItems().setAll(createAddToEdgeBarEntries());

        boolean filled = !docking.isEdgeBarEmpty();
        Menu menu = new Menu("Edge Bar");
        menu.getItems().addAll(
            enabled,
            side,
            add,
            new SeparatorMenuItem(),
            entry("Show Panel", docking.isEdgeBarEnabled(), docking::openEdgeBar),
            entry("Pop Out All", filled, docking::takeAllFromEdgeBar),
            entry("Kill / Hide All", filled, docking::hideAllInEdgeBar));
        return menu;
    }

    /** Creates the menu of the plus button on the edge bar, with all toolbars that aren't in the bar. */
    ContextMenu createAddToEdgeBarMenu() {
        ContextMenu menu = new ContextMenu();
        menu.getItems().setAll(createAddToEdgeBarEntries());
        return menu;
    }

    private List<MenuItem> createAddToEdgeBarEntries() {
        List<MenuItem> entries = new ArrayList<>();
        for (DockItem item : docking.items()) {
            if (item.isToolbar() && !docking.isInEdgeBar(item)) {
                entries.add(entry(item.title(), () -> docking.sendToEdgeBar(item)));
            }
        }
        if (entries.isEmpty()) entries.add(entry("No Available Floating Dockers", false, () -> {}));
        return entries;
    }

    /** Creates the menu that opens on a toolbar that floats or is in the edge bar. */
    ContextMenu createToolbarMenu(DockItem item) {
        boolean inEdgeBar = docking.isInEdgeBar(item);
        ContextMenu menu = new ContextMenu();
        menu.getItems().addAll(
            entry("Unsnap This Docker", !inEdgeBar && docking.isLinked(item), () -> docking.unlink(item)),
            entry("Unsnap Cluster", !inEdgeBar && docking.isInGroup(item), () -> docking.unlinkGroup(item)),
            new SeparatorMenuItem(),
            inEdgeBar
                ? entry("Pop Out From Edge Bar", () -> docking.takeFromEdgeBar(item))
                : entry("Send to Edge Bar", () -> docking.sendToEdgeBar(item)),
            entry("Kill / Hide " + item.title(), () -> docking.hide(item)),
            entry("Return to Toolbar Row", () -> docking.returnToRow(item)));
        return menu;
    }

    /** Creates the menu that opens on the header of a container, for the panel it shows and for all panels. */
    ContextMenu createSlotMenu(DockSlot slot) {
        ContextMenu menu = new ContextMenu();
        DockItem item = slot.active();
        if (item != null) {
            String move = slot.items().size() > 1 ? "Split " : "Move ";
            menu.getItems().addAll(
                entry("Kill / Hide " + item.title(), () -> docking.hide(item)),
                entry(move + item.title() + " to New Container",
                    () -> docking.moveToNewSlot(item, DockingWorkspace.GROUP_TOP)),
                createMoveMenu(item),
                new SeparatorMenuItem());
        }
        menu.getItems().addAll(
            entry("Restore All Dockers", docking::showAll),
            entry("Reset Dock Arrangement", docking::reset));
        return menu;
    }

    private Menu createMoveMenu(DockItem item) {
        Menu menu = new Menu("Move To");
        if (item.isToolbar()) {
            menu.getItems().addAll(
                createFloatEntry(item),
                createEdgeBarEntry(item),
                entry("Hide Floating", docking.isFloating(item), () -> docking.hide(item)),
                createReturnEntry(item));
            return menu;
        }
        menu.getItems().addAll(
            entry("New Top Container", () -> docking.moveToNewSlot(item, DockingWorkspace.GROUP_TOP)),
            entry("New Side Container", () -> docking.moveToNewSlot(item, DockingWorkspace.GROUP_MAIN)),
            entry("New Bottom Container", () -> docking.moveToNewSlot(item, DockingWorkspace.GROUP_BOTTOM)),
            new SeparatorMenuItem());
        for (DockSlot slot : docking.slots()) {
            menu.getItems().add(entry(describe(slot), () -> docking.moveToSlot(item, slot.id())));
        }
        return menu;
    }

    /** Returns a container's name and what is in it, such as "Timeline Area (Code +1)". */
    private String describe(DockSlot slot) {
        String ownTitle = docking.title(slot.id());
        DockItem active = slot.active();
        int others = slot.items().size() - 1;
        return (ownTitle == null ? slot.id() : ownTitle) + " Area ("
            + (active == null ? "Empty" : active.title() + (others > 0 ? " +" + others : "")) + ")";
    }

    private MenuItem createFloatEntry(DockItem item) {
        return entry(docking.isFloating(item) ? "Show Floating" : "Float", () -> docking.floatToolbar(item));
    }

    private MenuItem createEdgeBarEntry(DockItem item) {
        return docking.isInEdgeBar(item)
            ? entry("Show From Edge Bar", () -> docking.takeFromEdgeBar(item))
            : entry("Send to Edge Bar", () -> docking.sendToEdgeBar(item));
    }

    private MenuItem createReturnEntry(DockItem item) {
        return entry("Return to Toolbar Row", docking.isFloating(item), () -> docking.returnToRow(item));
    }

    private static MenuItem entry(String text, Runnable action) {
        return entry(text, true, action);
    }

    private static MenuItem entry(String text, boolean enabled, Runnable action) {
        MenuItem entry = new MenuItem(text);
        entry.setDisable(!enabled);
        entry.setOnAction(event -> action.run());
        return entry;
    }
}
