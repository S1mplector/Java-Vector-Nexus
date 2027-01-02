package com.jvn.editor.ui.actioneditor;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/**
 * The Workspace Presets menu of the Puppeteer window. Its first entries arrange the floating toolbars for a kind of
 * work, and the others save, apply and delete the user's own layouts, see {@link SavedWorkspaces}.
 */
final class WorkspacePresets {
    /** The window whose layout is changed. */
    interface Host {
        /** Returns the preferences with the saved layouts, or {@code null} if the window has no project. */
        @Nullable PuppeteerWorkspacePrefs prefs();

        /** Writes everything that the window remembers about itself into these preferences, but not into a file. */
        void describeLayout(PuppeteerWorkspacePrefs target);

        /** Called after the layout in {@link #prefs()} was replaced. The window must change to it. */
        void savedLayoutChanged();

        /** Called after the floating toolbars were arranged. The window should save its layout. */
        void toolbarsArranged();
    }

    /** Where a toolbar floats, in pixels from the top left of the window. */
    private record Place(String toolbar, double x, double y) {}

    /**
     * An arrangement that comes with Puppeteer.
     *
     * @param title name in the menu
     * @param places the toolbars it shows; others are hidden if they float, and otherwise stay in the toolbar row
     */
    private record Arrangement(String title, List<Place> places) {}

    private static final List<Arrangement> ARRANGEMENTS = List.of(
        new Arrangement("Balanced Floating Tools", List.of(
            new Place("toolbar-transport", 14, 14),
            new Place("toolbar-history", 260, 14),
            new Place("toolbar-duration", 410, 14),
            new Place("toolbar-register", 620, 14),
            new Place("toolbar-export", 880, 14),
            new Place("toolbar-presets", 14, 92),
            new Place("toolbar-property", 180, 92),
            new Place("toolbar-keyframes", 360, 92),
            new Place("toolbar-snap", 660, 92),
            new Place("toolbar-preview", 800, 92),
            new Place("toolbar-orbit", 14, 170),
            new Place("toolbar-audio", 170, 170),
            new Place("toolbar-diagnostics", 430, 170),
            new Place("toolbar-help", 560, 170))),
        new Arrangement("Animation Controls", List.of(
            new Place("toolbar-transport", 14, 14),
            new Place("toolbar-duration", 260, 14),
            new Place("toolbar-property", 14, 92),
            new Place("toolbar-keyframes", 220, 92),
            new Place("toolbar-snap", 560, 92),
            new Place("toolbar-preview", 700, 92),
            new Place("toolbar-orbit", 14, 170))),
        new Arrangement("Clean Preview", List.of(
            new Place("toolbar-transport", 14, 14),
            new Place("toolbar-preview", 260, 14),
            new Place("toolbar-snap", 620, 14),
            new Place("toolbar-orbit", 14, 92))),
        new Arrangement("Register & Export", List.of(
            new Place("toolbar-register", 14, 14),
            new Place("toolbar-export", 310, 14),
            new Place("toolbar-diagnostics", 470, 14),
            new Place("toolbar-help", 610, 14),
            new Place("toolbar-transport", 14, 92))));

    private final DockingWorkspace docking;
    private final Host host;
    private final Window owner;

    /**
     * Creates the presets of a window.
     *
     * @param docking the window's toolbars
     * @param host reads and applies the window's layout
     * @param owner the window, over which the dialog for a name opens
     */
    WorkspacePresets(DockingWorkspace docking, Host host, Window owner) {
        this.docking = docking;
        this.host = host;
        this.owner = owner;
    }

    /** Creates the menu. It is filled again each time it opens, so that it has the layouts of the current project. */
    Menu createMenu() {
        Menu menu = new Menu("Workspace Presets");
        menu.setOnShowing(event -> fill(menu));
        fill(menu);
        return menu;
    }

    private void fill(Menu menu) {
        PuppeteerWorkspacePrefs prefs = host.prefs();
        menu.getItems().clear();
        for (Arrangement arrangement : ARRANGEMENTS) {
            menu.getItems().add(entry(arrangement.title(), () -> apply(arrangement)));
        }
        MenuItem saveCurrent = entry("Save Current Workspace...", this::askForNameAndSave);
        saveCurrent.setDisable(prefs == null);
        Menu saved = new Menu("Saved Workspaces");
        Menu delete = new Menu("Delete Saved Workspace");
        if (prefs != null) {
            SavedWorkspaces workspaces = new SavedWorkspaces(prefs);
            for (SavedWorkspaces.Entry workspace : workspaces.list()) {
                saved.getItems().add(entry(workspace.name(), () -> {
                    if (workspaces.makeCurrent(workspace.id())) host.savedLayoutChanged();
                }));
                delete.getItems().add(entry("Delete " + workspace.name(), () -> workspaces.delete(workspace.id())));
            }
        }
        for (Menu list : List.of(saved, delete)) {
            if (!list.getItems().isEmpty()) continue;
            MenuItem none = new MenuItem("No Saved Workspaces");
            none.setDisable(true);
            list.getItems().add(none);
        }
        menu.getItems().addAll(new SeparatorMenuItem(), saveCurrent, saved, delete);
    }

    private void apply(Arrangement arrangement) {
        for (Place place : arrangement.places()) docking.floatToolbar(place.toolbar(), place.x(), place.y());
        Set<String> shown = arrangement.places().stream().map(Place::toolbar).collect(Collectors.toSet());
        docking.hideFloatingExcept(shown);
        host.toolbarsArranged();
    }

    private void askForNameAndSave() {
        TextInputDialog dialog = new TextInputDialog("My Workspace");
        dialog.setGraphic(com.jvn.editor.ui.WatercolorIcon.view("save", 48));
        dialog.initOwner(owner);
        dialog.setTitle("Save Workspace Preset");
        dialog.setHeaderText("Save Current Workspace");
        dialog.setContentText("Name:");
        dialog.showAndWait().ifPresent(this::save);
    }

    /** Saves the current layout under a name. Nothing happens if the name is blank or the window has no project. */
    void save(String name) {
        PuppeteerWorkspacePrefs prefs = host.prefs();
        if (prefs == null) return;
        PuppeteerWorkspacePrefs layout = PuppeteerWorkspacePrefs.transientPrefs();
        host.describeLayout(layout);
        new SavedWorkspaces(prefs).save(name, layout);
    }

    private static MenuItem entry(String text, Runnable action) {
        MenuItem entry = new MenuItem(text);
        entry.setOnAction(event -> action.run());
        return entry;
    }
}
