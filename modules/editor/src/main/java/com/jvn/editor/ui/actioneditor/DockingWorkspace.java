package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.SplitPane;
import javafx.scene.input.DragEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import org.jspecify.annotations.Nullable;

/**
 * Where the panels and toolbars of a Puppeteer window are. It moves them on behalf of the user, and saves and restores
 * their arrangement.
 *
 * <p>Each {@link DockItem} is in one place, and the classes for these places do the displaying:
 * <ul>
 *   <li>a panel is in a container of {@link DockSlots},</li>
 *   <li>a toolbar floats in {@link FloatingDockers}, is an entry of the {@link DockEdgeBar}, or is in the
 *       {@link DockToolbarRow},</li>
 *   <li>and either can be hidden.</li>
 * </ul>
 * This class keeps them consistent: every change goes through it, so that an item never is in two places, and the
 * {@link Host} hears about it afterwards. {@link DockMenus} offers the same changes as menus.
 *
 * <p>To set it up, register the toolbars with {@link #addToolbar}, the split panes with {@link #addGroup} and the
 * panels with {@link #addPanel}, and put {@link #layer()} over the content of the window. Everything must be called on
 * the JavaFX thread. The object lives as long as its window.
 */
final class DockingWorkspace {
    /** Id of the upper split pane, next to the preview. */
    static final String GROUP_TOP = "workspace-top";
    /** Id of the lower split pane, next to the timeline. */
    static final String GROUP_BOTTOM = "workspace-bottom";
    /** Id of the split pane around the other two, next to the code. */
    static final String GROUP_MAIN = "workspace-main";

    /** Position in pixels at which a toolbar starts to float if it has no better one. */
    private static final double DEFAULT_FLOAT_POSITION = 18.0;

    /** The window around the panels. */
    interface Host {
        /**
         * Called before a panel is moved or hidden. The window must give back the panel if it is showing it somewhere
         * else, see {@link #borrow}.
         */
        void beforePanelMoves(DockItem panel);

        /**
         * Called before all panels are put back into their own containers or those of a saved arrangement, like
         * {@link #beforePanelMoves} for each.
         */
        void beforeAllPanelsMove();

        /** Called after something was moved, shown or hidden. This can happen several times for one action. */
        void arrangementChanged();

        /** Saves the arrangement with {@link #save} if the window has a place for it. */
        void saveArrangement();
    }

    private final Host host;
    private final DockMenus menus = new DockMenus(this);
    /** Everything that can be moved, in the order of the menus. */
    private final Map<String, DockItem> items = new LinkedHashMap<>();
    private final DockSlots slots = new DockSlots(new SlotActions());
    private final DockToolbarRow row = new DockToolbarRow();
    private final FloatingDockers floating = new FloatingDockers(this::isParked, new FloatingActions());
    private final DockEdgeBar edgeBar = new DockEdgeBar(menus::createAddToEdgeBarMenu, this::saveArrangement);
    /** Toolbars in the edge bar from top to bottom. They stay in it while it is switched off. */
    private final Set<String> edgeBarIds = new LinkedHashSet<>();
    /** Items that the user has hidden. It can contain ids from the preferences that no longer exist. */
    private final Set<String> hiddenIds = new LinkedHashSet<>();
    private boolean restoring;

    /** Creates a workspace without panels and toolbars. {@code host} isn't called before something is moved. */
    DockingWorkspace(Host host) {
        this.host = host;
        layer().getChildren().add(edgeBar);
        layer().setOnDragOver(event -> {
            DockItem item = draggedItem(DockDrag.from(event.getDragboard()));
            if (item == null || !item.isToolbar()) return;
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
        });
        layer().setOnDragDropped(event -> {
            DockItem item = draggedItem(DockDrag.from(event.getDragboard()));
            if (item != null && item.isToolbar()) {
                floatToolbar(item, event.getSceneX() - 40, event.getSceneY() - 15);
                finishDrop(event, true);
            } else {
                finishDrop(event, false);
            }
        });
        refreshEdgeBar();
    }

    // ---- Setup

    /**
     * Registers a toolbar, initially available through the Dockers menu. Its
     * {@link DockItem} has the key of the cluster as its id.
     */
    void addToolbar(CollapsibleToolbarCluster cluster) {
        DockItem item = new DockItem(cluster.getClusterKey(), cluster.getTitle(), cluster);
        DockDrag own = new DockDrag(DockDrag.Source.TOOLBAR, item.id());
        items.put(item.id(), item);
        cluster.setOnDragDetected(event -> {
            if (event.getButton() != MouseButton.PRIMARY) return;
            own.start(cluster);
            layer().setCatchingDrops(true);
            event.consume();
        });
        cluster.setOnDragDone(event -> layer().setCatchingDrops(false));
        // What is dropped on another toolbar stays where it was, instead of reaching the layer behind the toolbar.
        cluster.setOnDragOver(event -> {
            DockDrag drag = DockDrag.from(event.getDragboard());
            if (drag == null || drag.equals(own)) return;
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
        });
        cluster.setOnDragDropped(event -> finishDrop(event, false));
    }

    /**
     * Makes a split pane a place for panels. The user can drop panels on it to get a new container.
     *
     * @param id one of the constants of this class; it is saved with the containers
     * @param group the split pane, which can have other content before the panels
     */
    void addGroup(String id, SplitPane group) {
        slots.addGroup(id, group);
    }

    /**
     * Adds a panel in a container of its own at the end of a split pane. The panel always returns to this container
     * when it is shown again.
     *
     * @param id name of the panel and its container in the workspace preferences
     * @param title name shown to the user
     * @param content the panel
     * @param groupId id of a split pane given to {@link #addGroup}
     */
    void addPanel(String id, String title, Node content, String groupId) {
        DockItem item = new DockItem(id, title, content);
        items.put(id, item);
        slots.createFixed(item, slots.group(groupId));
    }

    /** Returns the layer with floating toolbars and the edge bar, to be put over the content of the window. */
    FloatingDockerLayer layer() {
        return floating.layer();
    }

    /** Keeps the edge bar and the tabs of stashed toolbars at the edges. Call it when the window was resized. */
    void relayout() {
        floating.refreshRestoreTabs();
        edgeBar.relayout();
    }

    /** Fills the menu that lists all panels and toolbars with what is possible now, replacing its entries. */
    void fillMenu(Menu menu) {
        menus.fillDockersMenu(menu);
    }

    // ---- What is where

    /** Returns a copy of everything that can be moved, in the order of the menus. */
    List<DockItem> items() {
        return List.copyOf(items.values());
    }

    /** Returns the title of the item with this id, or {@code null} if there is none. */
    @Nullable String title(String id) {
        DockItem item = items.get(id);
        return item == null ? null : item.title();
    }

    /** Returns the containers for panels, including empty ones that aren't shown. */
    List<DockSlot> slots() {
        return slots.all();
    }

    /** Returns {@link #isVisible(DockItem)} for the item with this id, or false if there is none. */
    boolean isVisible(String id) {
        DockItem item = items.get(id);
        return item != null && isVisible(item);
    }

    /**
     * Returns whether an item is shown outside the edge bar, including panels behind another tab.
     */
    boolean isVisible(DockItem item) {
        if (edgeBarIds.contains(item.id())) return false;
        FloatingDocker docker = floating.get(item.id());
        if (docker != null) return docker.isVisible() && docker.isManaged() && !hiddenIds.contains(item.id());
        if (slots.containing(item) != null) return true;
        CollapsibleToolbarCluster cluster = item.cluster();
        return cluster != null && row.contains(cluster);
    }

    /** Returns whether a toolbar has left the toolbar row. It can also be hidden or in the edge bar. */
    boolean isFloating(DockItem item) {
        return floating.contains(item.id());
    }

    /** Returns whether a toolbar is in the edge bar, even if that is switched off. */
    boolean isInEdgeBar(DockItem item) {
        return edgeBarIds.contains(item.id());
    }

    private boolean isParked(String id) {
        return edgeBarIds.contains(id) || hiddenIds.contains(id);
    }

    // ---- Showing and hiding

    /** Shows the item with this id like {@link #show(DockItem)}. Nothing happens if there is none. */
    void show(String id) {
        DockItem item = items.get(id);
        if (item != null) show(item);
    }

    /**
     * Shows an item that isn't visible. A panel returns to its own container, a toolbar to where it floated or else to
     * the toolbar row, and one from the edge bar floats next to it. Nothing happens if the item is visible already,
     * even behind another tab.
     */
    void show(DockItem item) {
        if (isInEdgeBar(item)) {
            takeFromEdgeBar(item);
            return;
        }
        if (isVisible(item)) return;
        hiddenIds.remove(item.id());
        FloatingDocker docker = floating.get(item.id());
        if (docker != null) {
            attach(docker);
            docker.showSmoothly();
        } else if (item.isToolbar()) {
            DockNodes.setShown(item.content(), true);
            addToRow(item);
        } else {
            DockNodes.setShown(item.content(), true);
            slots.add(item, ownSlot(item));
        }
        arrangementChanged();
    }

    /** Restore hidden items without filling the window with tools the user has never opened. */
    void showAll() {
        for (var item : items()) {
            if (!item.isToolbar() || isFloating(item) || hiddenIds.contains(item.id())) show(item);
        }
    }

    /** Shows the panel with this id, and brings it in front of the other tabs of its container. */
    void bringToFront(String id) {
        DockItem item = items.get(id);
        if (item == null) return;
        show(item);
        DockSlot slot = slots.containing(item);
        if (slot != null) slot.activate(item);
    }

    /** Hides the item with this id like {@link #hide(DockItem)}. Nothing happens if there is none. */
    void hide(String id) {
        DockItem item = items.get(id);
        if (item != null) hide(item);
    }

    /** Hides an item wherever it is. A floating toolbar no longer sticks to others afterwards. */
    void hide(DockItem item) {
        edgeBarIds.remove(item.id());
        if (!hiddenIds.add(item.id())) {
            refreshEdgeBar();
            return;
        }
        FloatingDocker docker = floating.get(item.id());
        if (docker != null) {
            floating.unlink(item.id());
            docker.hideSmoothly();
        } else {
            host.beforePanelMoves(item);
            slots.remove(item);
            if (item.cluster() != null) row.remove(item.cluster());
            DockNodes.setShown(item.content(), false);
        }
        refreshEdgeBar();
        arrangementChanged();
    }

    // ---- Panels

    /** Moves a panel into the container with this id and shows it there. Returns whether there is such a container. */
    boolean moveToSlot(DockItem item, String slotId) {
        DockSlot target = slots.get(slotId);
        if (target == null) return false;
        prepareMove(item);
        slots.add(item, target);
        arrangementChanged();
        return true;
    }

    /** Moves a panel into a new container at the end of the split pane with this id. */
    void moveToNewSlot(DockItem item, String groupId) {
        moveToNewSlot(item, slots.group(groupId));
    }

    private void moveToNewSlot(DockItem item, SplitPane group) {
        prepareMove(item);
        slots.remove(item);
        slots.createDynamic(item, group);
        arrangementChanged();
    }

    private void prepareMove(DockItem item) {
        host.beforePanelMoves(item);
        hiddenIds.remove(item.id());
        DockNodes.setShown(item.content(), true);
    }

    /** Returns the container that was made for a panel by {@link #addPanel}. */
    private DockSlot ownSlot(DockItem panel) {
        DockSlot slot = slots.get(panel.id());
        if (slot == null) throw new IllegalStateException(panel.id() + " has no container");
        return slot;
    }

    /**
     * Takes the contents of panels out of their containers, so that the window can show them somewhere else. The panels
     * keep their places; give them back with {@link BorrowedPanels#giveBack()}.
     *
     * @param ids ids of the panels; unknown ones are skipped
     */
    BorrowedPanels borrow(String... ids) {
        List<DockItem> panels = new ArrayList<>();
        for (String id : ids) {
            DockItem item = items.get(id);
            if (item != null) panels.add(item);
        }
        return new BorrowedPanels(slots, panels);
    }

    // ---- Floating toolbars

    /**
     * Lets a toolbar float and brings it to the front. If it has floated before, it returns to its old position, and
     * otherwise it gets the next one in a grid.
     */
    void floatToolbar(DockItem item) {
        FloatingDocker existing = floating.get(item.id());
        if (existing == null) {
            int count = floating.all().size();
            floatToolbar(item,
                DEFAULT_FLOAT_POSITION + (count % 4) * 220.0, DEFAULT_FLOAT_POSITION + (count / 4) * 76.0);
            return;
        }
        showFloating(existing);
        existing.toFront();
        arrangementChanged();
    }

    /** Lets the toolbar with this id float at a position in pixels. Nothing happens if there is none. */
    void floatToolbar(String id, double x, double y) {
        DockItem item = items.get(id);
        if (item != null && item.isToolbar()) floatToolbar(item, x, y);
    }

    private void floatToolbar(DockItem item, double x, double y) {
        FloatingDocker docker = ensureFloating(item, x, y);
        docker.setPosition(x, y);
        showFloating(docker);
        arrangementChanged();
    }

    private void showFloating(FloatingDocker docker) {
        hiddenIds.remove(docker.item().id());
        edgeBarIds.remove(docker.item().id());
        attach(docker);
        docker.showSmoothly();
        refreshEdgeBar();
    }

    /**
     * Hides the floating toolbars that aren't named here. Those in the toolbar row stay there. The {@link Host} isn't
     * told about it, so that this can be one step of a larger change.
     */
    void hideFloatingExcept(Set<String> ids) {
        for (DockItem item : items()) {
            FloatingDocker docker = floating.get(item.id());
            if (docker == null || ids.contains(item.id())) continue;
            edgeBarIds.remove(item.id());
            hiddenIds.add(item.id());
            floating.unlink(item.id());
            docker.hideSmoothly();
            refreshEdgeBar();
        }
    }

    /** Puts a floating toolbar back at the end of the toolbar row. */
    void returnToRow(DockItem item) {
        floating.remove(item.id());
        floating.unlink(item.id());
        edgeBarIds.remove(item.id());
        hiddenIds.remove(item.id());
        item.setOwnTitleShown(true);
        DockNodes.setShown(item.content(), true);
        addToRow(item);
        arrangementChanged();
    }

    private void addToRow(DockItem toolbar) {
        if (toolbar.cluster() == null) return;
        DockNodes.detach(toolbar.content());
        row.add(toolbar.cluster());
    }

    /** Returns whether a toolbar sticks to others, so that they move together. */
    boolean isLinked(DockItem item) {
        return floating.isLinked(item.id());
    }

    /** Returns whether a toolbar sticks to others that have left the toolbar row too. */
    boolean isInGroup(DockItem item) {
        return floating.isInGroup(item.id());
    }

    /** Lets a toolbar move without the others again. */
    void unlink(DockItem item) {
        floating.unlink(item.id());
        saveArrangement();
    }

    /** Lets all toolbars that stick together with this one move on their own again. */
    void unlinkGroup(DockItem item) {
        floating.unlinkGroup(item.id());
        saveArrangement();
    }

    /**
     * Returns the frame of a toolbar. If it has none, one is created and the toolbar leaves the row. Layouts of older
     * versions can also have toolbars in the containers for panels.
     */
    private FloatingDocker ensureFloating(DockItem item, double x, double y) {
        FloatingDocker existing = floating.get(item.id());
        if (existing != null) return existing;
        slots.remove(item);
        if (item.cluster() != null) row.remove(item.cluster());
        DockNodes.setShown(item.content(), true);
        FloatingDocker docker = floating.create(item, x, y);
        ToolbarDensity.apply(docker, toolbarMode() == AnimatedToolbarPane.LayoutMode.COMPACT);
        edgeBar.toFront();
        return docker;
    }

    private void attach(FloatingDocker docker) {
        floating.attach(docker);
        edgeBar.toFront();
    }

    // ---- Edge bar

    /** Returns whether the edge bar is switched on. */
    boolean isEdgeBarEnabled() {
        return edgeBar.isEnabled();
    }

    /** Switches the edge bar on or off. Its toolbars stay in it. */
    void setEdgeBarEnabled(boolean enabled) {
        edgeBar.setEnabled(enabled);
        refreshEdgeBar();
        saveArrangement();
    }

    /** Returns the side of the window where the edge bar is. */
    DockEdge edgeBarEdge() {
        return edgeBar.edge();
    }

    /** Moves the edge bar to another side of the window. */
    void setEdgeBarEdge(DockEdge edge) {
        edgeBar.setEdge(edge);
        refreshEdgeBar();
        saveArrangement();
    }

    /** Opens the edge bar if it is switched on. */
    void openEdgeBar() {
        edgeBar.setExpanded(true, true);
    }

    /** Returns whether there is no toolbar in the edge bar. */
    boolean isEdgeBarEmpty() {
        return edgeBarIds.isEmpty();
    }

    /** Moves a toolbar into the edge bar, which is switched on and opened for it. */
    void sendToEdgeBar(DockItem item) {
        FloatingDocker docker = ensureFloating(item, DEFAULT_FLOAT_POSITION, DEFAULT_FLOAT_POSITION);
        edgeBar.setEnabled(true);
        hiddenIds.remove(item.id());
        floating.unlink(item.id());
        edgeBarIds.add(item.id());
        docker.hideNow();
        refreshEdgeBar();
        openEdgeBar();
        arrangementChanged();
    }

    /** Lets a toolbar from the edge bar float next to it. */
    void takeFromEdgeBar(DockItem item) {
        edgeBarIds.remove(item.id());
        hiddenIds.remove(item.id());
        FloatingDocker docker = ensureFloating(item, DEFAULT_FLOAT_POSITION, DEFAULT_FLOAT_POSITION);
        attach(docker);
        edgeBar.placeNextTo(docker);
        docker.showSmoothly();
        refreshEdgeBar();
        arrangementChanged();
    }

    /** Open all tools together and save their final positions as one arrangement. */
    void takeAllFromEdgeBar() {
        var items = edgeBarItems();
        if (items.isEmpty()) return;
        edgeBarIds.clear();
        List<FloatingDocker> popped = new ArrayList<>();
        for (var item : items) {
            hiddenIds.remove(item.id());
            var docker = ensureFloating(item, DEFAULT_FLOAT_POSITION, DEFAULT_FLOAT_POSITION);
            attach(docker);
            docker.applyCss();
            docker.autosize();
            popped.add(docker);
        }
        edgeBar.arrange(popped);
        popped.forEach(FloatingDocker::showSmoothly);
        refreshEdgeBar();
        arrangementChanged();
    }

    /** Hides all toolbars in the edge bar, which is empty afterwards. */
    void hideAllInEdgeBar() {
        edgeBarItems().forEach(this::hide);
    }

    private List<DockItem> edgeBarItems() {
        return edgeBarIds.stream().map(items::get).filter(Objects::nonNull).toList();
    }

    /** Shows the toolbars in the edge bar that belong there, and forgets ids that aren't those of a toolbar. */
    private void refreshEdgeBar() {
        edgeBarIds.removeIf(id -> {
            DockItem item = items.get(id);
            return item == null || !item.isToolbar();
        });
        edgeBar.showToolbars(edgeBarItems().stream()
            .map(item -> ensureFloating(item, DEFAULT_FLOAT_POSITION, DEFAULT_FLOAT_POSITION)).toList());
        edgeBar.relayout();
    }

    Node toolbarRow() { return row.view(); }

    // ---- Toolbar size

    /** Returns whether toolbars are shown normally or in the compact size. */
    AnimatedToolbarPane.LayoutMode toolbarMode() {
        return row.mode();
    }

    /** Changes the size of all toolbars, wherever they are. */
    void setToolbarMode(AnimatedToolbarPane.LayoutMode mode) {
        row.setMode(mode);
        for (FloatingDocker docker : floating.all()) {
            ToolbarDensity.apply(docker, mode == AnimatedToolbarPane.LayoutMode.COMPACT);
            docker.requestLayout();
        }
    }

    // ---- Saving, restoring and resetting

    /** Writes the places of all panels and toolbars into the preferences. This doesn't write their file. */
    void save(PuppeteerWorkspacePrefs prefs) {
        floating.save(prefs);
        edgeBar.save(prefs);
        prefs.setString(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ITEMS, DockLayoutFormat.formatDockIdList(edgeBarIds));
        slots.save(prefs);
        prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_TOOLBAR_ORDER,
            DockLayoutFormat.formatDockIdList(row.movedIds()));
        prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_HIDDEN_ITEMS, DockLayoutFormat.formatDockIdList(
            hiddenIds.stream().filter(id -> !edgeBarIds.contains(id)).toList()));
    }

    /**
     * Moves everything to the places written by {@link #save}. Panels and toolbars that aren't mentioned go to their
     * own container or the Dockers menu. If nothing was ever saved about panels, they stay where they are.
     *
     * <p>The {@link Host} is told about the change, but isn't asked to save it.
     */
    void restore(PuppeteerWorkspacePrefs prefs) {
        boolean saved = prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_TOOLBAR_ORDER).isPresent()
            || prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_HIDDEN_ITEMS).isPresent()
            || prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_DYNAMIC_SLOTS).isPresent()
            || slots.hasSaved(prefs);
        if (saved) host.beforeAllPanelsMove();
        withoutSaving(() -> {
            if (saved) {
                for (var docker : List.copyOf(floating.all())) floating.remove(docker.item().id());
                edgeBarIds.clear();
                restoreItems(prefs);
            }
            restoreToolbars(prefs);
            if (saved) arrangementChanged();
        });
    }

    /**
     * Restores the containers, the toolbar row and what is hidden. Floating toolbars are restored separately.
     */
    private void restoreItems(PuppeteerWorkspacePrefs prefs) {
        slots.restoreDynamic(prefs);
        hiddenIds.clear();
        hiddenIds.addAll(DockLayoutFormat.parseDockIdList(
            prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_HIDDEN_ITEMS).orElse("")));
        row.clear();

        Set<DockItem> placed = new LinkedHashSet<>();
        for (DockSlot slot : slots.all()) {
            List<DockItem> slotItems = new ArrayList<>();
            String saved = prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_SLOT_PREFIX + slot.id()).orElse(null);
            for (String id : DockLayoutFormat.parseDockSlotItemList(saved)) {
                DockItem item = items.get(id);
                if (item != null && !hiddenIds.contains(id) && placed.add(item)) slotItems.add(item);
            }
            if (slotItems.isEmpty()) slot.clear();
            else slot.setItems(slotItems);
        }

        List<DockItem> rest = new ArrayList<>();
        for (String id : DockLayoutFormat.parseDockIdList(
            prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_TOOLBAR_ORDER).orElse(""))) {
            if (items.containsKey(id)) rest.add(items.get(id));
        }
        // Unplaced toolbars stay in the menu. Restoring an empty row must not reveal every tool.
        rest.addAll(items().stream().filter(item -> !item.isToolbar()).toList());
        for (DockItem item : rest) {
            if (hiddenIds.contains(item.id()) || !placed.add(item)) continue;
            if (item.isToolbar()) returnToRow(item);
            else show(item);
        }
    }

    /** Restores the edge bar and the floating toolbars, whose frames are created if they don't exist yet. */
    private void restoreToolbars(PuppeteerWorkspacePrefs prefs) {
        edgeBarIds.clear();
        edgeBarIds.addAll(DockLayoutFormat.parseDockIdList(
            prefs.getString(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ITEMS).orElse("")));
        edgeBar.restore(prefs, !edgeBarIds.isEmpty());
        hiddenIds.removeAll(edgeBarIds);

        List<String> ids = new ArrayList<>(edgeBarIds);
        ids.addAll(FloatingDockers.savedIds(prefs));
        for (String id : ids) {
            DockItem item = items.get(id);
            if (item != null && item.isToolbar()) {
                ensureFloating(item, DEFAULT_FLOAT_POSITION, DEFAULT_FLOAT_POSITION);
            }
        }
        floating.restore(prefs);
        refreshEdgeBar();
    }

    /**
     * Shows every panel in its own container and restores hidden toolbars. Toolbars that float already stay
     * where they are, and those in the edge bar float.
     */
    void reset() {
        host.beforeAllPanelsMove();
        withoutSaving(() -> {
            for (DockSlot slot : slots.all()) {
                DockItem own = items.get(slot.id());
                if (own != null) slot.setItems(List.of(own));
                else slot.clear();
            }
            showAll();
            hiddenIds.clear();
        });
        arrangementChanged();
    }

    /** Runs a change that moves several things, of which none needs to be saved on its own. */
    private void withoutSaving(Runnable change) {
        restoring = true;
        try {
            change.run();
        } finally {
            restoring = false;
        }
    }

    private void arrangementChanged() {
        hiddenIds.removeIf(id -> {
            DockItem item = items.get(id);
            return item != null && !item.isToolbar() && isVisible(item);
        });
        saveArrangement();
        host.arrangementChanged();
    }

    private void saveArrangement() {
        if (!restoring) host.saveArrangement();
    }

    // ---- Drag and drop

    /** Returns what is dragged, or {@code null} if it isn't a panel or toolbar of this window. */
    private @Nullable DockItem draggedItem(@Nullable DockDrag drag) {
        if (drag == null) return null;
        if (drag.source() == DockDrag.Source.TOOLBAR) return items.get(drag.id());
        DockSlot slot = slots.get(drag.id());
        return slot == null ? null : slot.active();
    }

    /** Ends a drag and drop on any target. */
    private void finishDrop(DragEvent event, boolean moved) {
        event.setDropCompleted(moved);
        layer().setCatchingDrops(false);
        event.consume();
    }

    /** Carries out what the user does with containers of panels. */
    private final class SlotActions implements DockSlots.Actions {
        @Override public void hide(DockItem item) {
            DockingWorkspace.this.hide(item);
        }

        @Override public void tabChosen() {
            arrangementChanged();
        }

        @Override public ContextMenu createMenu(DockSlot slot) {
            return menus.createSlotMenu(slot);
        }

        @Override public void dragStarted(DockItem item) {
            layer().setCatchingDrops(item.isToolbar());
        }

        @Override public void dragEnded() {
            layer().setCatchingDrops(false);
        }

        /** Toolbars can't be put into containers; the layer above takes them. */
        @Override public boolean accepts(DockDrag drag) {
            DockItem item = draggedItem(drag);
            return item == null || !item.isToolbar();
        }

        @Override public boolean drop(DockDrag drag, DockSlot target) {
            DockItem item = draggedItem(drag);
            if (item == null || item.isToolbar() || drag.id().equals(target.id())) return false;
            return moveToSlot(item, target.id());
        }

        @Override public boolean dropIntoNewSlot(DockDrag drag, SplitPane group) {
            DockItem item = draggedItem(drag);
            if (item == null || item.isToolbar()) return false;
            moveToNewSlot(item, group);
            return true;
        }
    }

    /** Carries out what the user does with floating toolbars. */
    private final class FloatingActions implements FloatingDocker.Actions {
        @Override public void show(DockItem item) {
            DockingWorkspace.this.show(item);
        }

        @Override public void hide(DockItem item) {
            DockingWorkspace.this.hide(item);
        }

        @Override public ContextMenu createMenu(FloatingDocker docker) {
            return menus.createToolbarMenu(docker.item());
        }

        @Override public List<FloatingDocker> dragGroup(FloatingDocker docker) {
            return floating.groupOf(docker);
        }

        @Override public FloatingDockerSnapping.Adjustment snap(List<FloatingDocker> group) {
            return floating.snap(group);
        }

        /** Moves the toolbars into the edge bar or to the edge of the window, or lets them stick to what they touch. */
        @Override public void released(FloatingDocker docker, List<FloatingDocker> group, MouseEvent event) {
            if (edgeBar.takesDropAt(event.getSceneX(), event.getSceneY())) {
                for (FloatingDocker member : group) sendToEdgeBar(member.item());
            } else if (docker.isDraggedOutside(event)) {
                for (FloatingDocker member : group) stash(member);
            } else {
                floating.linkTouching(group);
                saveArrangement();
            }
        }

        private void stash(FloatingDocker docker) {
            hiddenIds.add(docker.item().id());
            docker.stashSmoothly();
            refreshEdgeBar();
            arrangementChanged();
        }
    }
}
