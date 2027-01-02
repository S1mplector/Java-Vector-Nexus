package com.jvn.editor.ui.actioneditor;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import org.jspecify.annotations.Nullable;

/** Helpers for nodes that move between the places of a {@link DockingWorkspace}. */
final class DockNodes {
    private DockNodes() {}

    /**
     * Takes a node out of its parent, so that it can be put somewhere else or be without a place.
     *
     * @param node the node; nothing happens if it is {@code null}, has no parent or has one of another kind than
     *     {@link SplitPane}, {@link BorderPane} and {@link Pane}
     */
    static void detach(@Nullable Node node) {
        if (node == null) return;
        Parent parent = node.getParent();
        if (parent instanceof SplitPane split) {
            split.getItems().remove(node);
        } else if (parent instanceof BorderPane border) {
            if (border.getTop() == node) border.setTop(null);
            else if (border.getBottom() == node) border.setBottom(null);
            else if (border.getLeft() == node) border.setLeft(null);
            else if (border.getRight() == node) border.setRight(null);
            else if (border.getCenter() == node) border.setCenter(null);
        } else if (parent instanceof Pane pane) {
            pane.getChildren().remove(node);
        }
    }

    /** Shows or hides a node. A hidden one takes no space either. */
    static void setShown(Node node, boolean shown) {
        node.setManaged(shown);
        node.setVisible(shown);
    }
}
