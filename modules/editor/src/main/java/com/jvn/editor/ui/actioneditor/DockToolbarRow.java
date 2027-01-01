package com.jvn.editor.ui.actioneditor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javafx.geometry.Insets;
import javafx.scene.layout.Region;

/**
 * The place of toolbars that neither float nor are in the edge bar: an {@link AnimatedToolbarPane} with their clusters.
 *
 * <p>The row is no longer part of the window's content since toolbars can float. A toolbar in it is therefore not
 * visible, but counts as shown and can be brought out again from the menus.
 *
 * <p>The order of the row is saved only for toolbars that were moved here with {@link #add}. Those that are here from
 * the start need no entry, because every toolbar without a place goes into the row.
 */
final class DockToolbarRow {
    private static final Insets PADDING = new Insets(8, 10, 8, 10);
    private static final Insets COMPACT_PADDING = new Insets(1, 4, 1, 4);

    private final AnimatedToolbarPane pane = new AnimatedToolbarPane(8, 5);
    /** Keys of the clusters that were moved here. They are also the ids of their items. */
    private final Set<String> moved = new HashSet<>();

    /** Creates an empty row in the normal size. */
    DockToolbarRow() {
        pane.setId("puppeteer-toolbar");
        pane.setPadding(PADDING);
        pane.setMinHeight(Region.USE_PREF_SIZE);
        pane.setMaxWidth(Double.MAX_VALUE);
    }

    /** Puts a toolbar that was just created at the end of the row. */
    void addInitial(CollapsibleToolbarCluster cluster) {
        pane.addCluster(cluster);
    }

    /** Moves a toolbar to the end of the row. If it is there already, it keeps its position. */
    void add(CollapsibleToolbarCluster cluster) {
        pane.addCluster(cluster);
        moved.add(cluster.getClusterKey());
    }

    /** Takes a toolbar out of the row. Nothing happens if it isn't there. */
    void remove(CollapsibleToolbarCluster cluster) {
        pane.removeCluster(cluster);
        moved.remove(cluster.getClusterKey());
    }

    /** Takes everything out of the row. */
    void clear() {
        pane.getClustersSnapshot().forEach(this::remove);
    }

    /** Returns whether a toolbar is in the row. */
    boolean contains(CollapsibleToolbarCluster cluster) {
        return pane.getClustersSnapshot().contains(cluster);
    }

    /** Returns the ids of the toolbars that were moved here, in the order of the row. */
    List<String> movedIds() {
        return pane.getClustersSnapshot().stream().map(CollapsibleToolbarCluster::getClusterKey)
            .filter(moved::contains).toList();
    }

    /** Returns whether toolbars are shown normally or in the compact size. */
    AnimatedToolbarPane.LayoutMode mode() {
        return pane.getLayoutMode();
    }

    /** Changes the size of the row and of everything in it. */
    void setMode(AnimatedToolbarPane.LayoutMode mode) {
        boolean compact = mode == AnimatedToolbarPane.LayoutMode.COMPACT;
        pane.setLayoutMode(mode);
        pane.setPadding(compact ? COMPACT_PADDING : PADDING);
        ToolbarDensity.apply(pane, compact);
        pane.requestLayout();
    }
}
