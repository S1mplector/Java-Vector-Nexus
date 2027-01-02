package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.makeToolbarIconButton;

import com.jvn.editor.ui.CssIcon;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * A container for panels in one of the split panes of the Puppeteer window. It shows one {@link DockItem} under a
 * header, and tabs for choosing between several.
 *
 * <p>A slot without items takes itself out of its split pane, and comes back at its old position when it gets one.
 * It doesn't know the other slots: {@link DockSlots} creates slots, and makes sure that an item is in only one. What
 * the user does with the header, tabs and drag and drop is passed on to {@link Actions}.
 */
final class DockSlot extends BorderPane {
    /** What the user can do with a slot, carried out by the owner of the panels. */
    interface Actions {
        /** Hides the item whose close button was pressed. */
        void hide(DockItem item);

        /** Called after another tab was chosen with the mouse. */
        void tabChosen();

        /** Creates the menu that opens on the header of a slot. */
        ContextMenu createMenu(DockSlot slot);

        /** Called when a drag of this item starts. */
        void dragStarted(DockItem item);

        /** Called when any drag of a panel or toolbar has ended, whether something was dropped or not. */
        void dragEnded();

        /** Returns whether what is dragged could be dropped on a slot. The slot it came from is asked too. */
        boolean accepts(DockDrag drag);

        /**
         * Moves what was dropped into a slot.
         *
         * @return whether anything was moved
         */
        boolean drop(DockDrag drag, DockSlot target);
    }

    private final String id;
    private final Actions actions;
    private final Consumer<DockSlot> onRemoved;
    private final Label title = new Label();
    private final StackPane body = new StackPane();
    private final HBox tabBar = new HBox(3);
    private final Button close;
    private final List<DockItem> items = new ArrayList<>();
    private @Nullable DockItem active;
    private @Nullable SplitPane group;
    private int index;

    /**
     * Creates an empty slot. It appears only after {@link #setHome} and with an item in it.
     *
     * @param id names the slot in the workspace preferences
     * @param actions carries out what the user does
     * @param onRemoved called each time the slot has left its split pane because it is empty
     */
    DockSlot(String id, Actions actions, Consumer<DockSlot> onRemoved) {
        this.id = id;
        this.actions = actions;
        this.onRemoved = onRemoved;
        getStyleClass().add("puppeteer-dock-slot");
        setMinSize(0, 0);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        body.getStyleClass().add("puppeteer-dock-slot-body");
        body.setMinSize(0, 0);
        tabBar.getStyleClass().add("puppeteer-dock-slot-tab-bar");
        tabBar.setAlignment(Pos.CENTER_LEFT);

        Label grip = new Label("", com.jvn.editor.ui.WatercolorIcon.view("grip", 11));
        grip.getStyleClass().add("puppeteer-dock-slot-grip");
        title.getStyleClass().add("puppeteer-dock-slot-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        close = makeToolbarIconButton(CssIcon.clearX("#b9a489"), "Hide this dock");
        close.getStyleClass().add("puppeteer-dock-slot-close");
        close.setMinSize(22, 22);
        close.setPrefSize(22, 22);
        close.setMaxSize(22, 22);
        close.setOnAction(event -> {
            if (active != null) actions.hide(active);
            event.consume();
        });
        HBox header = new HBox(7, grip, title, spacer, close);
        header.getStyleClass().add("puppeteer-dock-slot-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMinHeight(26);
        header.setPrefHeight(26);
        Tooltip.install(header, new Tooltip("Drag the active docker. Drop onto another container to group."));
        installDrag(header);
        installDrop(header);
        header.setOnContextMenuRequested(event -> {
            actions.createMenu(this).show(header, event.getScreenX(), event.getScreenY());
            event.consume();
        });

        setTop(new VBox(header, tabBar));
        setCenter(body);
        installDrop(this);
        showAsEmpty();
    }

    /** Returns the name of the slot in the workspace preferences. */
    String id() {
        return id;
    }

    /** Returns the item that is shown, or {@code null} if the slot is empty. */
    @Nullable DockItem active() {
        return active;
    }

    /** Returns a copy of the items in the order of their tabs. */
    List<DockItem> items() {
        return List.copyOf(items);
    }

    /** Returns whether there is nothing in the slot, so that it isn't shown. */
    boolean isEmpty() {
        return items.isEmpty();
    }

    /** Returns whether an item is in the slot, whether it is shown or only has a tab. */
    boolean contains(DockItem item) {
        return items.contains(item);
    }

    /** Returns the split pane in which the slot appears, or {@code null} before {@link #setHome}. */
    @Nullable SplitPane group() {
        return group;
    }

    /**
     * Sets where the slot appears. This doesn't move a slot that is already shown.
     *
     * @param group the split pane. It is hidden while it has no content.
     * @param index position in it, counted from 0. If there are fewer others at that time, the slot goes to the end.
     */
    void setHome(SplitPane group, int index) {
        this.group = group;
        this.index = index;
    }

    /**
     * Replaces everything in the slot and shows the first of the new items. The previous ones are hidden and belong
     * to no slot afterwards.
     *
     * @param next the new items, which must not be in another slot; with none, the slot disappears
     */
    void setItems(List<DockItem> next) {
        body.getChildren().clear();
        for (DockItem previous : items) release(previous);
        items.clear();
        active = null;
        for (DockItem item : next) {
            if (!items.contains(item)) items.add(item);
        }
        if (items.isEmpty()) {
            showAsEmpty();
            leaveGroup();
        } else {
            activate(items.get(0));
        }
    }

    /** Adds an item as the last tab, unless it is there already, and shows it. */
    void add(DockItem item) {
        if (!items.contains(item)) items.add(item);
        activate(item);
    }

    /**
     * Takes an item out of the slot and hides it. Another tab takes its place, or the slot disappears. Nothing
     * happens if the item isn't here.
     */
    void remove(DockItem item) {
        int position = items.indexOf(item);
        if (position < 0) return;
        items.remove(position);
        release(item);
        item.setOwnTitleShown(true);
        if (items.isEmpty()) {
            active = null;
            body.getChildren().clear();
            showAsEmpty();
            leaveGroup();
        } else {
            activate(items.get(Math.min(position, items.size() - 1)));
        }
    }

    /**
     * Takes out everything like {@link #setItems} without items, and lets toolbars show their own title again for
     * their next place.
     */
    void clear() {
        List<DockItem> previous = items();
        setItems(List.of());
        for (DockItem item : previous) item.setOwnTitleShown(true);
    }

    /**
     * Takes the content of an item out of the slot, which keeps the item and its tab. Use it to show the content
     * somewhere else for a while, and {@link #activate} to get it back. Nothing happens if the item isn't here.
     */
    void lend(DockItem item) {
        if (!items.contains(item)) return;
        release(item);
        item.setOwnTitleShown(true);
    }

    /** Shows one of the slot's items and hides the others. Nothing happens if the item isn't here. */
    void activate(DockItem item) {
        if (!items.contains(item)) return;
        active = item;
        joinGroup();
        title.setText(item.title());
        title.setGraphic(item.createIcon());
        DockNodes.setShown(close, true);
        body.getChildren().clear();
        for (DockItem other : items) {
            DockNodes.detach(other.content());
            DockNodes.setShown(other.content(), other == item);
            other.setOwnTitleShown(false);
        }
        body.getChildren().setAll(item.content());
        refreshTabs();
    }

    /**
     * Takes the content of an item out of the slot and hides it. If the content is somewhere else already, it is left
     * alone: when all slots are filled anew, another one may have got the item before this one gives it up.
     */
    private void release(DockItem item) {
        Parent parent = item.content().getParent();
        if (parent != null && parent != body) return;
        DockNodes.detach(item.content());
        DockNodes.setShown(item.content(), false);
    }

    private void joinGroup() {
        if (group == null || group.getItems().contains(this)) return;
        group.getItems().add(Math.min(index, group.getItems().size()), this);
        SplitPane.setResizableWithParent(this, Boolean.TRUE);
        DockNodes.setShown(group, true);
    }

    private void leaveGroup() {
        if (group == null) return;
        group.getItems().remove(this);
        DockNodes.setShown(group, !group.getItems().isEmpty());
        onRemoved.accept(this);
    }

    private void showAsEmpty() {
        title.setText("Empty");
        title.setGraphic(null);
        DockNodes.setShown(close, false);
        tabBar.getChildren().clear();
        DockNodes.setShown(tabBar, false);
    }

    /** Creates a tab for each item, or hides the tabs if there is only one. */
    private void refreshTabs() {
        tabBar.getChildren().clear();
        boolean several = items.size() > 1;
        DockNodes.setShown(tabBar, several);
        if (!several) return;
        for (DockItem item : items) {
            ToggleButton tab = new ToggleButton(item.title());
            tab.getStyleClass().add("puppeteer-dock-slot-tab");
            tab.setSelected(item == active);
            tab.setFocusTraversable(false);
            tab.setMinHeight(22);
            tab.setPrefHeight(22);
            tab.setMaxHeight(22);
            tab.setOnAction(event -> {
                activate(item);
                actions.tabChosen();
                event.consume();
            });
            // A drag moves the active item, so the tab under the mouse must become active before it starts.
            tab.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (event.getButton() == MouseButton.PRIMARY) activate(item);
            });
            installDrag(tab);
            installDrop(tab);
            tabBar.getChildren().add(tab);
        }
    }

    /** Lets the user drag the active item by this node. */
    private void installDrag(Node node) {
        node.setOnDragDetected(event -> {
            if (event.getButton() != MouseButton.PRIMARY || active == null) return;
            new DockDrag(DockDrag.Source.SLOT, id).start(this);
            actions.dragStarted(active);
            event.consume();
        });
    }

    /** Lets the user drop panels on this node, and highlights the slot meanwhile. */
    private void installDrop(Node node) {
        node.setOnDragDone(event -> {
            getStyleClass().remove("drop-target");
            actions.dragEnded();
        });
        node.setOnDragOver(event -> {
            if (!canTake(DockDrag.from(event.getDragboard()))) return;
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
        });
        node.setOnDragEntered(event -> {
            if (canTake(DockDrag.from(event.getDragboard())) && !getStyleClass().contains("drop-target")) {
                getStyleClass().add("drop-target");
            }
        });
        node.setOnDragExited(event -> getStyleClass().remove("drop-target"));
        node.setOnDragDropped(event -> {
            getStyleClass().remove("drop-target");
            DockDrag drag = DockDrag.from(event.getDragboard());
            event.setDropCompleted(drag != null && actions.drop(drag, this));
            actions.dragEnded();
            event.consume();
        });
    }

    private boolean canTake(@Nullable DockDrag drag) {
        boolean own = drag != null && drag.source() == DockDrag.Source.SLOT && drag.id().equals(id);
        return drag != null && !own && actions.accepts(drag);
    }
}
