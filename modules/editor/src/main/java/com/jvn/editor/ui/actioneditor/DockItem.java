package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.PuppeteerAeroIcon;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import org.jspecify.annotations.Nullable;

/**
 * Something that the user can move around in the Puppeteer window: a <i>panel</i> such as the timeline, or a
 * <i>toolbar</i>, whose content is a {@link CollapsibleToolbarCluster}. Panels live in {@link DockSlot}s, toolbars in
 * the toolbar row, in a {@link FloatingDocker} or in the {@link DockEdgeBar}.
 *
 * <p>An item knows only what it is. Where it is, is known by the {@link DockingWorkspace}. There is one item per
 * content for the lifetime of a window, so items can be compared with {@code ==}.
 */
final class DockItem {
    private final String id;
    private final String title;
    private final Node content;

    /**
     * Creates an item.
     *
     * @param id names the item in the workspace preferences, so it must stay the same between versions. It must not
     *     contain the separators {@code , | ~ @}. For a panel it is also the id of the slot it belongs to.
     * @param title name shown in menus and headers
     * @param content what is moved around; a {@link CollapsibleToolbarCluster} makes the item a toolbar
     */
    DockItem(String id, String title, Node content) {
        this.id = id;
        this.title = title;
        this.content = content;
    }

    /** Returns the name of the item in the workspace preferences. */
    String id() {
        return id;
    }

    /** Returns the name shown to the user. */
    String title() {
        return title;
    }

    /** Returns what is moved around. It is always the same node, but its parent changes. */
    Node content() {
        return content;
    }

    /** Returns whether this is a toolbar and not a panel. */
    boolean isToolbar() {
        return cluster() != null;
    }

    /** Returns the content of a toolbar as a cluster, or {@code null} for a panel. */
    @Nullable CollapsibleToolbarCluster cluster() {
        return content instanceof CollapsibleToolbarCluster cluster ? cluster : null;
    }

    /**
     * Shows or hides the title inside the content, which only toolbars have. It is hidden wherever something around
     * the toolbar shows the title already.
     */
    void setOwnTitleShown(boolean shown) {
        CollapsibleToolbarCluster cluster = cluster();
        if (cluster != null) cluster.setDockedChromeVisible(shown);
    }

    /** Creates the small picture for the item's header. Returns {@code null} for toolbars, which have none. */
    @Nullable Region createIcon() {
        String icon = switch (id) {
            case "entities" -> "entities";
            case "preview" -> "scene";
            case "expression-preview" -> "character";
            case "keyframes-panel" -> "pose";
            case "timeline-panel" -> "timeline";
            case "code" -> "code";
            default -> null;
        };
        return icon == null ? null : PuppeteerAeroIcon.artwork(icon, 15);
    }
}
