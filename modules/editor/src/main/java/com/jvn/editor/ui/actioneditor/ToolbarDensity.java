package com.jvn.editor.ui.actioneditor;

import java.util.List;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Makes the contents of toolbars smaller for the compact toolbar mode, and gives them their original size back.
 *
 * <p>The original sizes are read when a node is handled for the first time and kept in the node's own properties.
 * So both directions can be applied in any order and any number of times, and this class has no state. Nodes must
 * therefore have their normal size when they are first handed over, and a later change of a size in code is undone
 * by the next call.
 */
final class ToolbarDensity {
    private static final String BASE_SPACING = "puppeteerToolbarBaseSpacing";
    private static final String BASE_PREF_WIDTH = "puppeteerToolbarBasePrefWidth";
    private static final String BASE_PREF_HEIGHT = "puppeteerToolbarBasePrefHeight";
    private static final String BASE_ICON_WIDTH = "puppeteerToolbarBaseIconWidth";
    private static final String BASE_ICON_HEIGHT = "puppeteerToolbarBaseIconHeight";

    /** Size in pixels of a button or icon that has neither a preferred nor a minimum size. */
    private static final double FALLBACK_SIZE = 16.0;

    private ToolbarDensity() {}

    /**
     * Sets the sizes of a node and everything inside it. This affects the gaps of {@link HBox} and {@link VBox},
     * buttons with one of the toolbar icon style classes and labels with {@code puppeteer-toolbar-icon}. Other
     * nodes are only searched.
     *
     * @param node the toolbar, or a pane with several
     * @param compact whether to use the small sizes; otherwise the original ones
     */
    static void apply(Node node, boolean compact) {
        if (node instanceof HBox box) {
            double base = remembered(box, BASE_SPACING, box.getSpacing());
            box.setSpacing(compact ? Math.max(0.0, base - 4.0) : base);
        } else if (node instanceof VBox box) {
            double base = remembered(box, BASE_SPACING, box.getSpacing());
            box.setSpacing(compact ? Math.max(0.0, base - 5.0) : base);
        }

        if (node instanceof ButtonBase button && isToolbarButton(button)) {
            applyToButton(button, compact);
        } else if (node instanceof Label label && label.getStyleClass().contains("puppeteer-toolbar-icon")) {
            applyToIcon(label, compact);
        }

        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                apply(child, compact);
            }
        }
    }

    private static void applyToButton(ButtonBase button, boolean compact) {
        double width = remembered(button, BASE_PREF_WIDTH, usable(button.getPrefWidth(), button.getMinWidth()));
        double height = remembered(button, BASE_PREF_HEIGHT, usable(button.getPrefHeight(), button.getMinHeight()));
        setFixedSize(button,
            compact ? Math.max(24.0, width - 6.0) : width,
            compact ? Math.max(17.0, height - 8.0) : height);
    }

    private static void applyToIcon(Label icon, boolean compact) {
        double width = remembered(icon, BASE_ICON_WIDTH, usable(icon.getPrefWidth(), FALLBACK_SIZE));
        double height = remembered(icon, BASE_ICON_HEIGHT, usable(icon.getPrefHeight(), FALLBACK_SIZE));
        setFixedSize(icon,
            compact ? Math.max(11.0, width - 3.0) : width,
            compact ? Math.max(11.0, height - 3.0) : height);
    }

    private static void setFixedSize(Region region, double width, double height) {
        region.setMinSize(width, height);
        region.setPrefSize(width, height);
        region.setMaxSize(width, height);
    }

    private static boolean isToolbarButton(ButtonBase button) {
        List<String> styles = button.getStyleClass();
        return styles.contains("puppeteer-toolbar-icon-button")
            || styles.contains("puppeteer-toolbar-icon-toggle")
            || styles.contains("puppeteer-toolbar-icon-menu");
    }

    /** Returns the size stored in a node under a key. If there is none yet, stores and returns {@code current}. */
    private static double remembered(Node node, String key, double current) {
        if (node.getProperties().get(key) instanceof Number number) return number.doubleValue();
        node.getProperties().put(key, current);
        return current;
    }

    /**
     * Returns the first of both sizes that is a real one, or {@link #FALLBACK_SIZE}. The constants of
     * {@link Region} for computed sizes are negative and so don't count.
     */
    private static double usable(double size, double alternative) {
        if (Double.isFinite(size) && size > 0.0) return size;
        if (Double.isFinite(alternative) && alternative > 0.0) return alternative;
        return FALLBACK_SIZE;
    }
}
