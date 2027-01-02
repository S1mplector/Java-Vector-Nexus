package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.installToolbarTooltip;

import com.jvn.core.math.Scalars;
import com.jvn.editor.ui.CssIcon;
import java.util.List;
import java.util.function.Supplier;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * The edge bar: a panel with toolbars that slides out of one side of the Puppeteer window when the mouse is over its
 * handle. The user can drag the handle to another side and change the size of the panel.
 *
 * <p>It is a child of the {@link FloatingDockerLayer} and places itself, so call {@link #relayout()} when the window
 * was resized. While it is switched off it is invisible but keeps its settings. It shows the toolbars it is given and
 * doesn't decide which ones belong to it; that is done by the {@link DockingWorkspace}.
 *
 * <p>All sizes are in pixels. The panel lies outside the window while it is closed and is moved into it when it opens.
 */
final class DockEdgeBar extends Pane {
    private static final double HANDLE_THICKNESS = 8.0;
    private static final double HANDLE_LENGTH = 78.0;
    private static final double DEFAULT_WIDTH = 286.0;
    private static final double DEFAULT_HEIGHT = 420.0;
    /** Smallest width at the left and right, and the smallest one that is read from the preferences. */
    private static final double MIN_WIDTH = 220.0;
    /** Smallest height at the top and bottom, and the smallest one that is read from the preferences. */
    private static final double MIN_HEIGHT = 180.0;
    /** Smallest width at the top and bottom, where toolbars have more room next to each other. */
    private static final double MIN_LONG_WIDTH = 260.0;
    /** Smallest height at the left and right. */
    private static final double MIN_LONG_HEIGHT = 220.0;
    /** How close to the edge a toolbar has to be dropped to go into the bar. */
    private static final double DROP_DISTANCE = 28.0;
    private static final double RESIZE_GRIP_SIZE = 20.0;

    private final Runnable onChanged;
    private final VBox panel = new VBox(8);
    private final VBox entries = new VBox(8);
    private final ToggleButton resizeButton = new ToggleButton();
    private final Button handle = new Button();
    private final Rectangle panelClip = new Rectangle();
    private final Region resizeGrip = new Region();

    private boolean enabled;
    private DockEdge edge = DockEdge.RIGHT;
    /** Position along the edge, from 0 at the left or top to 1. */
    private double offset = 0.5;
    /** The size the user chose. The panel is smaller while the window is too small for it. */
    private double preferredWidth = DEFAULT_WIDTH;
    private double preferredHeight = DEFAULT_HEIGHT;

    private double panelWidth = DEFAULT_WIDTH;
    private double panelHeight = DEFAULT_HEIGHT;
    private boolean expanded;
    private boolean resizing;
    private boolean handleHovered;
    private double handlePressX;
    private double handlePressY;
    private boolean handleDragged;
    private boolean ignoreNextClick;
    private double resizePressX;
    private double resizePressY;
    private double resizeStartWidth;
    private double resizeStartHeight;

    /**
     * Creates an edge bar that is switched off and would be in the middle of the right side.
     *
     * @param addMenu creates the menu with the toolbars that can be added, each time it is opened
     * @param onChanged called after the user has moved or resized the bar
     */
    DockEdgeBar(Supplier<ContextMenu> addMenu, Runnable onChanged) {
        this.onChanged = onChanged;
        setPickOnBounds(false);
        setManaged(false);
        setVisible(false);
        setMouseTransparent(true);

        createPanel(addMenu);
        prepareResizeGrip();
        prepareHandle();
        getChildren().addAll(panel, resizeGrip, handle);
        setOnMouseEntered(event -> setExpanded(true, true));
        setOnMouseExited(event -> {
            if (!resizing && !isHit(event.getSceneX(), event.getSceneY())) setExpanded(false, true);
        });
    }

    private void createPanel(Supplier<ContextMenu> addMenu) {
        Button addButton = new Button();
        prepareButton(addButton, CssIcon.plus("#ffffff"), "Add docker to edge bar");
        addButton.setOnAction(event -> {
            addMenu.get().show(addButton, Side.BOTTOM, 0, 4);
            event.consume();
        });
        prepareButton(resizeButton, CssIcon.openInFull("#f0c36a"), "Resize edge bar");
        resizeButton.setOnAction(event -> {
            resizing = resizeButton.isSelected();
            updatePanelStyle();
            resizeButton.setStyle(buttonStyle(resizing));
            updateResizeGrip();
            if (resizing) setExpanded(true, true);
            event.consume();
        });

        HBox controls = new HBox(6, resizeButton, addButton);
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setPadding(new Insets(0, 0, 2, 0));

        ScrollPane scroll = new ScrollPane(entries);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        panel.getChildren().addAll(controls, scroll);
        panel.setPadding(new Insets(10));
        panelClip.setArcWidth(26);
        panelClip.setArcHeight(26);
        panel.setClip(panelClip);
        updatePanelStyle();
    }

    private void prepareResizeGrip() {
        resizeGrip.setManaged(false);
        resizeGrip.setVisible(false);
        resizeGrip.setMouseTransparent(true);
        Tooltip.install(resizeGrip, new Tooltip("Drag to resize edge bar"));
        resizeGrip.setOnMousePressed(event -> {
            resizePressX = event.getSceneX();
            resizePressY = event.getSceneY();
            resizeStartWidth = panelWidth;
            resizeStartHeight = panelHeight;
            event.consume();
        });
        resizeGrip.setOnMouseDragged(event -> {
            resizeTo(event.getSceneX(), event.getSceneY());
            event.consume();
        });
        resizeGrip.setOnMouseReleased(event -> {
            onChanged.run();
            event.consume();
        });
    }

    private void prepareHandle() {
        handle.setMnemonicParsing(false);
        handle.setFocusTraversable(false);
        handle.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        installToolbarTooltip(handle, "Edge Bar");
        handle.getTooltip().setText("Edge Bar - drag to reposition");
        handle.setOnAction(event -> {
            // The button also fires at the end of a drag, which must not open the bar.
            if (ignoreNextClick) ignoreNextClick = false;
            else setExpanded(!expanded, true);
            event.consume();
        });
        handle.setOnMousePressed(event -> {
            handlePressX = event.getSceneX();
            handlePressY = event.getSceneY();
            handleDragged = false;
            ignoreNextClick = false;
            event.consume();
        });
        handle.setOnMouseDragged(this::dragHandle);
        handle.setOnMouseReleased(event -> {
            if (!handleDragged) return;
            moveTo(event.getSceneX(), event.getSceneY());
            onChanged.run();
            handleDragged = false;
            updateHandle();
            event.consume();
        });
        handle.setOnMouseEntered(event -> {
            handleHovered = true;
            updateHandle();
        });
        handle.setOnMouseExited(event -> {
            handleHovered = false;
            updateHandle();
        });
    }

    private void dragHandle(MouseEvent event) {
        double distance = Math.hypot(event.getSceneX() - handlePressX, event.getSceneY() - handlePressY);
        if (!handleDragged && distance < 4.0) return;
        handleDragged = true;
        ignoreNextClick = true;
        setExpanded(false, false);
        moveTo(event.getSceneX(), event.getSceneY());
        event.consume();
    }

    /** Returns whether the bar is switched on. */
    boolean isEnabled() {
        return enabled;
    }

    /** Switches the bar on or off. Call {@link #showToolbars} and {@link #relayout()} afterwards to see it. */
    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Returns the side of the window where the bar is. */
    DockEdge edge() {
        return edge;
    }

    /** Sets the side of the window. Call {@link #relayout()} afterwards to move the bar there. */
    void setEdge(DockEdge edge) {
        this.edge = edge;
    }

    /**
     * Replaces the toolbars in the bar. They are taken out of their parents and get the look of entries. Those that
     * were in the bar before are taken out of it and have no parent afterwards.
     *
     * @param toolbars the new toolbars from top to bottom; they are also kept in the bar while it is switched off
     */
    void showToolbars(List<FloatingDocker> toolbars) {
        setManaged(enabled);
        setVisible(enabled);
        setMouseTransparent(!enabled);
        entries.getChildren().clear();
        for (FloatingDocker toolbar : toolbars) {
            DockNodes.detach(toolbar);
            DockNodes.detach(toolbar.restoreTab());
            toolbar.setInEdgeBar(true);
            entries.getChildren().add(toolbar);
            VBox.setVgrow(toolbar, Priority.NEVER);
        }
        updateHandle();
        if (enabled) toFront();
        else expanded = false;
    }

    /** Opens or closes the panel. Nothing happens while the bar is switched off. */
    void setExpanded(boolean expanded, boolean animate) {
        if (!enabled) return;
        this.expanded = expanded;
        panel.setMouseTransparent(!expanded);
        toFront();
        updateHandle();
        updateResizeGrip();
        slidePanel(animate);
    }

    /** Places the bar at its edge, with the size the user chose if the window is large enough. */
    void relayout() {
        if (!enabled) {
            setManaged(false);
            setVisible(false);
            setMouseTransparent(true);
            return;
        }
        double sceneWidth = sceneWidth();
        double sceneHeight = sceneHeight();
        panelWidth = Scalars.clampFinite(preferredWidth, minWidth(), maxWidth());
        panelHeight = Scalars.clampFinite(preferredHeight, minHeight(), maxHeight());
        double x = Math.max(0.0, sceneWidth - panelWidth) * offset;
        double y = Math.max(0.0, sceneHeight - panelHeight) * offset;
        double handleX = handleOffset(panelWidth);
        double handleY = handleOffset(panelHeight);
        switch (edge) {
            case LEFT -> {
                resizeRelocate(0.0, y, panelWidth + HANDLE_THICKNESS, panelHeight);
                panel.resizeRelocate(-panelWidth, 0.0, panelWidth, panelHeight);
                handle.resizeRelocate(0.0, handleY, HANDLE_THICKNESS, HANDLE_LENGTH);
            }
            case RIGHT -> {
                resizeRelocate(sceneWidth - HANDLE_THICKNESS, y, panelWidth + HANDLE_THICKNESS, panelHeight);
                panel.resizeRelocate(HANDLE_THICKNESS, 0.0, panelWidth, panelHeight);
                handle.resizeRelocate(0.0, handleY, HANDLE_THICKNESS, HANDLE_LENGTH);
            }
            case TOP -> {
                resizeRelocate(x, 0.0, panelWidth, panelHeight + HANDLE_THICKNESS);
                panel.resizeRelocate(0.0, -panelHeight, panelWidth, panelHeight);
                handle.resizeRelocate(handleX, 0.0, HANDLE_LENGTH, HANDLE_THICKNESS);
            }
            case BOTTOM -> {
                resizeRelocate(x, sceneHeight - HANDLE_THICKNESS, panelWidth, panelHeight + HANDLE_THICKNESS);
                panel.resizeRelocate(0.0, HANDLE_THICKNESS, panelWidth, panelHeight);
                handle.resizeRelocate(handleX, 0.0, HANDLE_LENGTH, HANDLE_THICKNESS);
            }
        }
        panel.setPrefSize(panelWidth, panelHeight);
        panelClip.setWidth(panelWidth);
        panelClip.setHeight(panelHeight);
        updateHandle();
        updateResizeGrip();
        resizeButton.setStyle(buttonStyle(resizing));
        slidePanel(false);
        toFront();
    }

    /**
     * Returns whether a toolbar dropped at this position of the scene should go into the bar: on the bar itself or
     * anywhere close to its edge of the window. Always false while the bar is switched off.
     */
    boolean takesDropAt(double sceneX, double sceneY) {
        Scene scene = getScene();
        if (!enabled || scene == null) return false;
        if (isHit(sceneX, sceneY)) return true;
        return switch (edge) {
            case LEFT -> sceneX <= DROP_DISTANCE;
            case RIGHT -> sceneX >= scene.getWidth() - DROP_DISTANCE;
            case TOP -> sceneY <= DROP_DISTANCE;
            case BOTTOM -> sceneY >= scene.getHeight() - DROP_DISTANCE;
        };
    }

    /** Moves a toolbar that has left the bar to the middle of the bar's edge, just inside the window. */
    void placeNextTo(FloatingDocker toolbar) {
        double sceneWidth = sceneWidth();
        double sceneHeight = sceneHeight();
        double width = Math.max(180.0, toolbar.getBoundsInParent().getWidth());
        double height = Math.max(64.0, toolbar.getBoundsInParent().getHeight());
        double x = switch (edge) {
            case LEFT -> HANDLE_THICKNESS + 16.0;
            case RIGHT -> sceneWidth - width - HANDLE_THICKNESS - 22.0;
            case TOP, BOTTOM -> Math.max(18.0, sceneWidth * 0.5 - width * 0.5);
        };
        double y = switch (edge) {
            case TOP -> HANDLE_THICKNESS + 16.0;
            case BOTTOM -> sceneHeight - height - HANDLE_THICKNESS - 22.0;
            case LEFT, RIGHT -> Math.max(54.0, sceneHeight * 0.5 - height * 0.5);
        };
        toolbar.setPosition(
            Scalars.clampPreferMin(x, 14.0, sceneWidth - width - 18.0),
            Scalars.clampPreferMin(y, 36.0, sceneHeight - height - 34.0));
    }

    /** Pack tools along the active edge. Cascade the next row if the window cannot fit them all. */
    void arrange(List<FloatingDocker> tools) {
        if (tools.size() == 1) {
            placeNextTo(tools.getFirst());
            return;
        }
        double width = sceneWidth(), height = sceneHeight();
        boolean vertical = edge.isVertical();
        double limit = vertical ? height - 34 : width - 18;
        double start = vertical ? 42 : 18;
        double along = start, across = HANDLE_THICKNESS + 16, depth = 0;
        for (int index = 0; index < tools.size(); index++) {
            var tool = tools.get(index);
            var bounds = tool.bounds();
            double w = Math.max(180, bounds.maxX() - bounds.minX());
            double h = Math.max(64, bounds.maxY() - bounds.minY());
            double length = vertical ? h : w;
            if (along > start && along + length > limit) {
                across += depth + 8;
                depth = 0;
                along = start;
            }
            if (across + (vertical ? w : h) > (vertical ? width - 18 : height - 34)) {
                across = 24 + index * 12;
                along = start + index * 24;
                depth = 0;
            }
            double x = !vertical ? along : edge == DockEdge.LEFT ? across : width - across - w;
            double y = vertical ? along : edge == DockEdge.TOP ? across : height - across - h;
            tool.setPosition(Scalars.clampPreferMin(x, 14, width - w - 18),
                Scalars.clampPreferMin(y, 36, height - h - 34));
            along += length + 8;
            depth = Math.max(depth, vertical ? w : h);
        }
    }

    /** Writes whether the bar is switched on, its side, position and size. */
    void save(PuppeteerWorkspacePrefs prefs) {
        prefs.setBoolean(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ENABLED, enabled);
        prefs.setString(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_EDGE, edge.name());
        prefs.setDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_OFFSET, offset);
        prefs.setDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_WIDTH, preferredWidth);
        prefs.setDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_HEIGHT, preferredHeight);
    }

    /**
     * Reads what {@link #save} has written. Missing and invalid values become the default, and a size that is too small
     * the smallest one. Call {@link #showToolbars} and {@link #relayout()} afterwards to see the change.
     *
     * @param prefs where to read from
     * @param enabledByDefault whether the bar is switched on if the preferences don't say
     */
    void restore(PuppeteerWorkspacePrefs prefs, boolean enabledByDefault) {
        enabled = prefs.getBoolean(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ENABLED).orElse(enabledByDefault);
        edge = DockEdge.parse(prefs.getString(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_EDGE).orElse(null), DockEdge.RIGHT);
        offset = Scalars.clampFinite(
            prefs.getDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_OFFSET).orElse(0.5), 0.0, 1.0);
        preferredWidth = Math.max(MIN_WIDTH,
            prefs.getDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_WIDTH).orElse(DEFAULT_WIDTH));
        preferredHeight = Math.max(MIN_HEIGHT,
            prefs.getDouble(PuppeteerWorkspacePrefs.KEY_EDGE_BAR_HEIGHT).orElse(DEFAULT_HEIGHT));
    }

    /** Returns whether a point is on the handle, the grip or the open panel. The rest lets the mouse through. */
    @Override
    public boolean contains(double localX, double localY) {
        if (!enabled || !isVisible() || isMouseTransparent()) return false;
        return FloatingDockerLayer.isHit(handle, localX, localY)
            || FloatingDockerLayer.isHit(resizeGrip, localX, localY)
            || expanded && FloatingDockerLayer.isHit(panel, localX, localY);
    }

    private boolean isHit(double sceneX, double sceneY) {
        return contains(sceneToLocal(sceneX, sceneY));
    }

    /** Moves the bar to the side nearest to the mouse, with its middle at the mouse. */
    private void moveTo(double sceneX, double sceneY) {
        Scene scene = getScene();
        if (scene == null) return;
        edge = DockEdge.nearest(sceneX, scene.getWidth() - sceneX, sceneY, scene.getHeight() - sceneY);
        offset = edge.isVertical()
            ? Scalars.clampFinite(
                (sceneY - panelHeight * 0.5) / Math.max(1.0, scene.getHeight() - panelHeight), 0.0, 1.0)
            : Scalars.clampFinite(
                (sceneX - panelWidth * 0.5) / Math.max(1.0, scene.getWidth() - panelWidth), 0.0, 1.0);
        relayout();
    }

    /** Resizes the panel so that the corner with the grip follows the mouse. */
    private void resizeTo(double sceneX, double sceneY) {
        if (getScene() == null) return;
        double dx = sceneX - resizePressX;
        double dy = sceneY - resizePressY;
        preferredWidth = Scalars.clampFinite(
            edge == DockEdge.RIGHT ? resizeStartWidth - dx : resizeStartWidth + dx, minWidth(), maxWidth());
        preferredHeight = Scalars.clampFinite(
            edge == DockEdge.BOTTOM ? resizeStartHeight - dy : resizeStartHeight + dy, minHeight(), maxHeight());
        expanded = true;
        panel.setMouseTransparent(false);
        relayout();
    }

    private double minWidth() {
        return edge.isVertical() ? MIN_WIDTH : MIN_LONG_WIDTH;
    }

    private double maxWidth() {
        return Math.max(minWidth(), sceneWidth() - (edge.isVertical() ? HANDLE_THICKNESS + 32.0 : 48.0));
    }

    private double minHeight() {
        return edge.isVertical() ? MIN_LONG_HEIGHT : MIN_HEIGHT;
    }

    private double maxHeight() {
        return Math.max(minHeight(), sceneHeight() - (edge.isVertical() ? 84.0 : HANDLE_THICKNESS + 64.0));
    }

    /** Returns the width of the window's content, or a usual one while the bar isn't in a window. */
    private double sceneWidth() {
        return getScene() == null ? 1280.0 : Math.max(320.0, getScene().getWidth());
    }

    /** Returns the height of the window's content, or a usual one while the bar isn't in a window. */
    private double sceneHeight() {
        return getScene() == null ? 720.0 : Math.max(240.0, getScene().getHeight());
    }

    /** Returns where the handle starts so that it is in the middle of a side of the panel with this length. */
    private static double handleOffset(double length) {
        return Scalars.clampPreferMin((length - HANDLE_LENGTH) * 0.5, 10.0, length - HANDLE_LENGTH - 10.0);
    }

    private void slidePanel(boolean animate) {
        double x = panelTranslateX(expanded);
        double y = panelTranslateY(expanded);
        if (!animate) {
            panel.setTranslateX(x);
            panel.setTranslateY(y);
            updateResizeGrip();
            return;
        }
        TranslateTransition slide = new TranslateTransition(Duration.millis(expanded ? 170 : 135), panel);
        slide.setToX(x);
        slide.setToY(y);
        slide.setOnFinished(event -> updateResizeGrip());
        slide.play();
    }

    private double panelTranslateX(boolean open) {
        if (!open || !edge.isVertical()) return 0.0;
        return edge == DockEdge.LEFT ? panelWidth : -panelWidth;
    }

    private double panelTranslateY(boolean open) {
        if (!open || edge.isVertical()) return 0.0;
        return edge == DockEdge.TOP ? panelHeight : -panelHeight;
    }

    /** Shows the grip in the corner of the open panel that is farthest from the window's edge, while resizing is on. */
    private void updateResizeGrip() {
        boolean visible = enabled && expanded && resizing;
        resizeGrip.setVisible(visible);
        resizeGrip.setMouseTransparent(!visible);
        if (!visible) return;
        resizeGrip.resize(RESIZE_GRIP_SIZE, RESIZE_GRIP_SIZE);
        resizeGrip.setStyle(
            "-fx-background-color: rgba(240,157,61,0.38);"
                + "-fx-background-radius: 7;"
                + "-fx-border-color: rgba(240,157,61,0.9);"
                + "-fx-border-radius: 7;"
                + "-fx-effect: dropshadow(gaussian, rgba(240,157,61,0.55), 12, 0.42, 0, 0);");
        double left = panel.getLayoutX() + panelTranslateX(true);
        double top = panel.getLayoutY() + panelTranslateY(true);
        resizeGrip.relocate(
            edge == DockEdge.RIGHT ? left + 8.0 : left + panelWidth - RESIZE_GRIP_SIZE - 8.0,
            edge == DockEdge.BOTTOM ? top + 8.0 : top + panelHeight - RESIZE_GRIP_SIZE - 8.0);
        resizeGrip.toFront();
        handle.toFront();
    }

    private void updatePanelStyle() {
        panel.setStyle(
            "-fx-background-color: rgba(54,54,52,0.98);"
                + "-fx-background-radius: 14;"
                + "-fx-border-color: " + (resizing ? "rgba(240,157,61,0.72)" : "rgba(255,255,255,0.12)") + ";"
                + "-fx-border-radius: 14;"
                + "-fx-effect: " + (resizing
                    ? "dropshadow(gaussian, rgba(240,157,61,0.24), 20, 0.22, 0, 4)"
                    : "dropshadow(gaussian, rgba(0,0,0,0.30), 18, 0.22, 0, 5)") + ";");
    }

    /** Gives the handle the shape for its edge, and a glow while it is used. */
    private void updateHandle() {
        double width = edge.isVertical() ? HANDLE_THICKNESS : HANDLE_LENGTH;
        double height = edge.isVertical() ? HANDLE_LENGTH : HANDLE_THICKNESS;
        handle.setMinSize(width, height);
        handle.setPrefSize(width, height);
        handle.setMaxSize(width, height);
        boolean active = expanded || handleHovered || handleDragged;
        handle.setStyle(
            "-fx-background-color: " + (active ? "rgba(190,190,184,0.52)" : "rgba(168,168,162,0.34)") + ";"
                + "-fx-background-radius: 7;"
                + "-fx-border-color: " + (active ? "rgba(240,157,61,0.86)" : "rgba(255,255,255,0.28)") + ";"
                + "-fx-border-radius: 7;"
                + "-fx-padding: 0;"
                + "-fx-effect: " + (active
                    ? "dropshadow(gaussian, rgba(240,157,61,0.72), 14, 0.48, 0, 0)"
                    : "dropshadow(gaussian, rgba(0,0,0,0.24), 5, 0.20, 0, 1)") + ";");
    }

    private static void prepareButton(ButtonBase button, Region icon, String tooltip) {
        button.setGraphic(icon);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setGraphicTextGap(0);
        button.setMnemonicParsing(false);
        button.setFocusTraversable(false);
        button.setMinSize(28, 26);
        button.setPrefSize(28, 26);
        button.setMaxSize(28, 26);
        button.setStyle(buttonStyle(false));
        installToolbarTooltip(button, tooltip);
    }

    private static String buttonStyle(boolean active) {
        return "-fx-background-color: " + (active ? "rgba(83,67,43,0.96)" : "rgba(45,45,45,0.92)") + ";"
            + "-fx-background-radius: 7;"
            + "-fx-border-color: " + (active ? "rgba(240,157,61,0.82)" : "rgba(255,255,255,0.18)") + ";"
            + "-fx-border-radius: 7;"
            + "-fx-padding: 0;"
            + "-fx-effect: " + (active
                ? "dropshadow(gaussian, rgba(240,157,61,0.42), 10, 0.36, 0, 0)"
                : "none") + ";";
    }
}
