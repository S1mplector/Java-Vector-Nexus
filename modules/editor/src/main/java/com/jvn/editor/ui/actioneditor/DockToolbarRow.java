package com.jvn.editor.ui.actioneditor;

import java.util.List;
import javafx.geometry.Insets;
import javafx.scene.layout.Region;
import javafx.scene.control.ScrollPane;

/**
 * The place of toolbars that neither float nor are in the edge bar: an {@link AnimatedToolbarPane} with their clusters.
 *
 * <p>Only explicitly docked tools occupy space. A long row can scroll without squeezing out the stage.
 */
final class DockToolbarRow {
    private static final Insets PADDING = new Insets(8, 10, 8, 10);
    private static final Insets COMPACT_PADDING = new Insets(1, 4, 1, 4);

    private final AnimatedToolbarPane pane = new AnimatedToolbarPane(8, 5);
    private final ScrollPane viewport = new ScrollPane(pane);

    /** Creates an empty row in the normal size. */
    DockToolbarRow() {
        pane.setId("puppeteer-toolbar");
        pane.setPadding(PADDING);
        pane.setMinHeight(Region.USE_PREF_SIZE);
        pane.setMaxWidth(Double.MAX_VALUE);
        viewport.setId("puppeteer-toolbar-row");
        viewport.setFitToWidth(true);
        viewport.setMinWidth(0);
        viewport.setMaxHeight(144);
        viewport.setManaged(false);
        viewport.visibleProperty().bind(viewport.managedProperty());
    }

    ScrollPane view() { return viewport; }

    /** Moves a toolbar to the end of the row. If it is there already, it keeps its position. */
    void add(CollapsibleToolbarCluster cluster) {
        pane.addCluster(cluster);
        viewport.setManaged(true);
    }

    /** Takes a toolbar out of the row. Nothing happens if it isn't there. */
    void remove(CollapsibleToolbarCluster cluster) {
        pane.removeCluster(cluster);
        viewport.setManaged(!pane.getClustersSnapshot().isEmpty());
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
            .toList();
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
