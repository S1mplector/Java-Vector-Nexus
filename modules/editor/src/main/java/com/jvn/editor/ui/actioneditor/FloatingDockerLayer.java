package com.jvn.editor.ui.actioneditor;

import javafx.scene.Node;
import javafx.scene.layout.Pane;

/**
 * The transparent layer over the Puppeteer window that holds the floating toolbars and the edge bar. The mouse goes
 * through it to the panels below, except on what it holds. While a toolbar is dragged from elsewhere, it takes the
 * mouse everywhere, so that the toolbar can be dropped at any position.
 */
final class FloatingDockerLayer extends Pane {
    private boolean catchingDrops;

    /** Creates an empty layer, which can have any size. */
    FloatingDockerLayer() {
        getStyleClass().add("puppeteer-floating-docker-layer");
        setPickOnBounds(false);
        setMinSize(0, 0);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /**
     * Sets whether the layer takes the mouse everywhere. Turn it off again after the drag, or the panels below can't
     * be used.
     */
    void setCatchingDrops(boolean catchingDrops) {
        this.catchingDrops = catchingDrops;
    }

    /**
     * Returns whether a point belongs to the layer, which decides where the mouse goes: everywhere in its area while it
     * catches drops, and otherwise only on visible children that react to the mouse.
     */
    @Override
    public boolean contains(double localX, double localY) {
        if (catchingDrops) {
            return localX >= 0.0 && localY >= 0.0 && localX <= getWidth() && localY <= getHeight();
        }
        return getChildren().stream().anyMatch(child -> isHit(child, localX, localY));
    }

    /**
     * Returns whether a point is on a child that is visible and reacts to the mouse.
     *
     * @param child the child
     * @param x horizontal position in the coordinates of the child's parent
     * @param y vertical position in the coordinates of the child's parent
     */
    static boolean isHit(Node child, double x, double y) {
        return child.isVisible() && !child.isMouseTransparent()
            && child.getBoundsInParent().contains(x, y)
            && child.contains(child.parentToLocal(x, y));
    }
}
