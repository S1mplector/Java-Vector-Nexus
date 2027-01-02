package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.makeToolbarIconButton;

import com.jvn.core.math.Scalars;
import com.jvn.editor.ui.CssIcon;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;

/**
 * The frame of a toolbar that floats over the Puppeteer window or is in the {@link DockEdgeBar}. Its header moves it
 * together with the toolbars that stick to it. {@link FloatingDockers} keeps the frames and knows which ones stick;
 * what happens when the toolbar is let go or closed is decided by {@link Actions}.
 *
 * <p>A toolbar can be <i>hidden</i>, or <i>stashed</i>: then a small {@linkplain #restoreTab() tab} at the nearest
 * edge of the window brings it back. The tab isn't inside the frame, so its owner must add both to the
 * {@link FloatingDockerLayer}. Positions are in the pixels of that layer, which covers the whole scene.
 */
final class FloatingDocker extends BorderPane {
    /** Distance from the edge of the window, in pixels, at which the mouse counts as outside while dragging. */
    private static final double OUTSIDE_MARGIN = 16.0;
    /** How much of a toolbar must stay in the window, in pixels. */
    private static final double VISIBLE_MARGIN = 32.0;
    private static final double RESTORE_TAB_HEIGHT = 24.0;

    /** What the user can do with a floating toolbar, and what it needs to know about the others. */
    interface Actions {
        /** Shows the toolbar again, whose tab was pressed. */
        void show(DockItem item);

        /** Hides the toolbar whose close button was pressed. */
        void hide(DockItem item);

        /** Creates the menu that opens on the toolbar. */
        ContextMenu createMenu(FloatingDocker docker);

        /** Returns the toolbars that are dragged with this one, including itself unless it isn't usable. */
        List<FloatingDocker> dragGroup(FloatingDocker docker);

        /** Returns how far to move the dragged toolbars from where they are now, so that they snap to others. */
        FloatingDockerSnapping.Adjustment snap(List<FloatingDocker> group);

        /**
         * Called when the mouse button is released after pressing or dragging the header.
         *
         * @param docker the toolbar whose header was used
         * @param group all toolbars that were moved, at least {@code docker}
         * @param event the release, with the position of the mouse
         */
        void released(FloatingDocker docker, List<FloatingDocker> group, MouseEvent event);
    }

    private final DockItem item;
    private final Actions actions;
    private final Button restoreTab;
    private boolean inEdgeBar;
    private DockEdge stashEdge = DockEdge.RIGHT;
    private double dragSceneX;
    private double dragSceneY;
    private double dragLayoutX;
    private double dragLayoutY;
    private List<FloatingDocker> dragGroup = List.of();
    private final Map<FloatingDocker, double[]> dragOrigins = new LinkedHashMap<>();

    /**
     * Creates a visible frame and moves the content of a toolbar into it.
     *
     * @param item the toolbar
     * @param x distance from the left edge in pixels; a negative one is replaced by a small margin
     * @param y distance from the top edge in pixels; a negative one is replaced by a small margin
     * @param actions carries out what the user does
     */
    FloatingDocker(DockItem item, double x, double y, Actions actions) {
        this.item = item;
        this.actions = actions;
        getStyleClass().add("puppeteer-floating-docker");
        useOwnSize();
        setPosition(x, y);

        restoreTab = new Button(item.title());
        restoreTab.getStyleClass().add("puppeteer-floating-docker-restore-tab");
        restoreTab.setFocusTraversable(false);
        restoreTab.setMinHeight(RESTORE_TAB_HEIGHT);
        restoreTab.setPrefHeight(RESTORE_TAB_HEIGHT);
        restoreTab.setMaxHeight(RESTORE_TAB_HEIGHT);
        restoreTab.setOnAction(event -> {
            actions.show(item);
            event.consume();
        });
        Tooltip.install(restoreTab, new Tooltip("Restore " + item.title()));

        setTop(createHeader());
        setOnContextMenuRequested(event -> {
            actions.createMenu(this).show(this, event.getScreenX(), event.getScreenY());
            event.consume();
        });

        DockNodes.detach(item.content());
        item.setOwnTitleShown(false);
        setCenter(item.content());
        showNow();
    }

    private HBox createHeader() {
        Label grip = new Label("", com.jvn.editor.ui.WatercolorIcon.view("grip", 11));
        grip.getStyleClass().add("puppeteer-dock-slot-grip");
        Label title = new Label(item.title());
        title.setGraphic(item.createIcon());
        title.getStyleClass().add("puppeteer-floating-docker-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button close = makeToolbarIconButton(CssIcon.clearX("#b9a489"), "Hide this floating docker");
        close.getStyleClass().add("puppeteer-dock-slot-close");
        close.setMinSize(22, 22);
        close.setPrefSize(22, 22);
        close.setMaxSize(22, 22);
        close.setOnAction(event -> {
            actions.hide(item);
            event.consume();
        });
        HBox header = new HBox(7, grip, title, spacer, close);
        header.getStyleClass().add("puppeteer-floating-docker-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMinHeight(26);
        header.setPrefHeight(26);
        Tooltip.install(header, new Tooltip("Drag freely. Drag off screen to hide."));
        header.setOnMousePressed(this::beginDrag);
        header.setOnMouseDragged(this::drag);
        header.setOnMouseReleased(this::endDrag);
        header.setOnContextMenuRequested(event -> {
            actions.createMenu(this).show(header, event.getScreenX(), event.getScreenY());
            event.consume();
        });
        return header;
    }

    /** Returns the toolbar in this frame. */
    DockItem item() {
        return item;
    }

    /** Returns the tab that brings a stashed toolbar back. It is hidden at other times. */
    Button restoreTab() {
        return restoreTab;
    }

    /** Moves the frame without checking that it is in the window. */
    void setPosition(double x, double y) {
        setLayoutX(x);
        setLayoutY(y);
    }

    /**
     * Returns the area of the frame. Before the first layout, its preferred size is used; the area is at least one
     * pixel wide and high.
     */
    FloatingDockerSnapping.Bounds bounds() {
        double width = getBoundsInParent().getWidth();
        double height = getBoundsInParent().getHeight();
        if (width <= 0.0) width = Math.max(1.0, prefWidth(-1));
        if (height <= 0.0) height = Math.max(1.0, prefHeight(-1));
        double x = getLayoutX();
        double y = getLayoutY();
        return new FloatingDockerSnapping.Bounds(x, y, x + width, y + height);
    }

    /**
     * Changes between floating and being an entry of the edge bar. In the edge bar the frame is visible, is as wide as
     * the bar and can't be dragged. Floating again only gives it its own size back; the caller then moves and shows it.
     */
    void setInEdgeBar(boolean inEdgeBar) {
        this.inEdgeBar = inEdgeBar;
        getStyleClass().remove("puppeteer-edge-bar-mounted-docker");
        setTranslateX(0.0);
        setTranslateY(0.0);
        if (!inEdgeBar) {
            useOwnSize();
            return;
        }
        getStyleClass().add("puppeteer-edge-bar-mounted-docker");
        hideRestoreTabNow();
        setOpacity(1.0);
        DockNodes.setShown(this, true);
        setMouseTransparent(false);
        setPosition(0.0, 0.0);
        setMinWidth(0.0);
        setMaxWidth(Double.MAX_VALUE);
        setPrefWidth(Region.USE_COMPUTED_SIZE);
    }

    private void useOwnSize() {
        setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
    }

    private void beginDrag(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) return;
        event.consume();
        if (inEdgeBar) return;
        dragSceneX = event.getSceneX();
        dragSceneY = event.getSceneY();
        dragLayoutX = getLayoutX();
        dragLayoutY = getLayoutY();
        dragGroup = actions.dragGroup(this);
        dragOrigins.clear();
        for (FloatingDocker docker : dragGroup) {
            dragOrigins.put(docker, new double[] {docker.getLayoutX(), docker.getLayoutY()});
            docker.toFront();
        }
        toFront();
    }

    private void drag(MouseEvent event) {
        if (!event.isPrimaryButtonDown()) return;
        event.consume();
        if (inEdgeBar) return;
        if (dragOrigins.isEmpty()) {
            dragGroup = List.of(this);
            dragOrigins.put(this, new double[] {dragLayoutX, dragLayoutY});
        }
        double dx = event.getSceneX() - dragSceneX;
        double dy = event.getSceneY() - dragSceneY;
        dragOrigins.forEach((docker, origin) -> docker.setPosition(origin[0] + dx, origin[1] + dy));
        FloatingDockerSnapping.Adjustment snap = actions.snap(dragGroup);
        if (!snap.active()) return;
        for (FloatingDocker docker : dragOrigins.keySet()) {
            docker.setPosition(docker.getLayoutX() + snap.dx(), docker.getLayoutY() + snap.dy());
        }
    }

    private void endDrag(MouseEvent event) {
        event.consume();
        if (inEdgeBar) return;
        actions.released(this, dragGroup.isEmpty() ? List.of(this) : List.copyOf(dragGroup), event);
        dragGroup = List.of();
        dragOrigins.clear();
    }

    /**
     * Returns whether the user has dragged the toolbar out of the window: the mouse is at the edge of the window, or
     * almost nothing of the toolbar is left in it.
     */
    boolean isDraggedOutside(MouseEvent event) {
        Scene scene = getScene();
        if (scene == null) return false;
        double mouseX = event.getSceneX();
        double mouseY = event.getSceneY();
        if (mouseX < OUTSIDE_MARGIN || mouseX > scene.getWidth() - OUTSIDE_MARGIN
            || mouseY < OUTSIDE_MARGIN || mouseY > scene.getHeight() - OUTSIDE_MARGIN) return true;
        return getLayoutX() < VISIBLE_MARGIN - getBoundsInParent().getWidth()
            || getLayoutY() < VISIBLE_MARGIN - getBoundsInParent().getHeight()
            || getLayoutX() > scene.getWidth() - VISIBLE_MARGIN
            || getLayoutY() > scene.getHeight() - VISIBLE_MARGIN;
    }

    /** Moves the toolbar into the window if necessary, puts it in front of the others and fades it in. */
    void showSmoothly() {
        hideRestoreTabSmoothly();
        moveIntoView();
        DockNodes.setShown(this, true);
        setMouseTransparent(false);
        toFront();
        fade(this, 0.0, 1.0, 160);
    }

    /** Moves the toolbar into the window if necessary and shows it without an animation. */
    void showNow() {
        hideRestoreTabNow();
        moveIntoView();
        setOpacity(1.0);
        DockNodes.setShown(this, true);
        setMouseTransparent(false);
    }

    /** Fades the toolbar out. It doesn't react to the mouse from now on, but stays visible until the end. */
    void hideSmoothly() {
        hideRestoreTabSmoothly();
        fadeOut();
    }

    /** Fades the toolbar out like {@link #hideSmoothly()} and shows its tab at the nearest edge. */
    void stashSmoothly() {
        placeRestoreTab();
        DockNodes.setShown(restoreTab, true);
        restoreTab.setMouseTransparent(false);
        restoreTab.toFront();
        fade(restoreTab, 0.0, 1.0, 150);
        fadeOut();
    }

    /** Hides the toolbar and its tab without an animation. */
    void hideNow() {
        hideRestoreTabNow();
        hideFrameNow();
    }

    private void fadeOut() {
        setMouseTransparent(true);
        fade(this, getOpacity(), 0.0, 150).setOnFinished(event -> hideFrameNow());
    }

    private void hideFrameNow() {
        setOpacity(0.0);
        DockNodes.setShown(this, false);
        setMouseTransparent(true);
    }

    private void hideRestoreTabSmoothly() {
        restoreTab.setMouseTransparent(true);
        fade(restoreTab, restoreTab.getOpacity(), 0.0, 120).setOnFinished(event -> hideRestoreTabNow());
    }

    private void hideRestoreTabNow() {
        restoreTab.setOpacity(0.0);
        DockNodes.setShown(restoreTab, false);
        restoreTab.setMouseTransparent(true);
    }

    private static FadeTransition fade(Node node, double from, double to, double millis) {
        FadeTransition fade = new FadeTransition(Duration.millis(millis), node);
        fade.setFromValue(from);
        fade.setToValue(to);
        fade.play();
        return fade;
    }

    /** Moves the frame so that it is completely in the window, if it fits. Without a scene only the top left counts. */
    private void moveIntoView() {
        Scene scene = getScene();
        if (scene == null) {
            if (getLayoutX() < 0.0) setLayoutX(14.0);
            if (getLayoutY() < 0.0) setLayoutY(14.0);
            return;
        }
        double maxX = scene.getWidth() - Math.max(120.0, getBoundsInParent().getWidth()) - 18.0;
        double maxY = scene.getHeight() - Math.max(60.0, getBoundsInParent().getHeight()) - 34.0;
        setPosition(
            Scalars.clampPreferMin(getLayoutX(), 14.0, maxX),
            Scalars.clampPreferMin(getLayoutY(), 14.0, maxY));
    }

    /** Returns the position as text for the workspace preferences, with one decimal. */
    String formatPosition() {
        return String.format(Locale.ROOT, "%.1f,%.1f", getLayoutX(), getLayoutY());
    }

    /** Moves the frame to a position written by {@link #formatPosition()}. Other texts leave it where it is. */
    void restorePosition(@Nullable String saved) {
        String[] parts = saved == null ? new String[0] : saved.split(",", 2);
        if (parts.length != 2) return;
        try {
            double x = Double.parseDouble(parts[0].trim());
            double y = Double.parseDouble(parts[1].trim());
            if (Double.isFinite(x) && Double.isFinite(y)) setPosition(x, y);
        } catch (NumberFormatException ignored) {
            // reason: hand-edited position preference; keep current placement
        }
    }

    /** Moves the tab of a stashed toolbar back to the edge after the window was resized. */
    void refreshRestoreTab() {
        if (restoreTab.isVisible()) placeRestoreTab();
    }

    private void placeRestoreTab() {
        Scene scene = getScene();
        if (scene != null) stashEdge = nearestEdge(scene);
        restoreTab.setText(switch (stashEdge) {
            case LEFT -> item.title() + " >";
            case RIGHT -> "< " + item.title();
            case TOP -> "v " + item.title();
            case BOTTOM -> "^ " + item.title();
        });
        double sceneWidth = scene == null ? 960.0 : Math.max(120.0, scene.getWidth());
        double sceneHeight = scene == null ? 640.0 : Math.max(120.0, scene.getHeight());
        double width = Scalars.clamp(restoreTab.prefWidth(-1) + 10.0, 96.0, 156.0);
        restoreTab.setPrefSize(width, RESTORE_TAB_HEIGHT);
        restoreTab.setMinSize(Math.min(86.0, width), RESTORE_TAB_HEIGHT);
        restoreTab.setMaxSize(width, RESTORE_TAB_HEIGHT);

        double right = sceneWidth - width;
        double bottom = sceneHeight - RESTORE_TAB_HEIGHT;
        restoreTab.setLayoutX(switch (stashEdge) {
            case LEFT -> 3.0;
            case RIGHT -> right - 3.0;
            case TOP, BOTTOM -> Scalars.clampPreferMin(getLayoutX(), 6.0, right - 6.0);
        });
        restoreTab.setLayoutY(switch (stashEdge) {
            case TOP -> 3.0;
            case BOTTOM -> bottom - 3.0;
            case LEFT, RIGHT -> Scalars.clampPreferMin(getLayoutY(), 36.0, bottom - 12.0);
        });
    }

    /** Returns the edge behind which the frame is, or else the one it is closest to. */
    private DockEdge nearestEdge(Scene scene) {
        double width = Math.max(1.0, getBoundsInParent().getWidth());
        double height = Math.max(1.0, getBoundsInParent().getHeight());
        double sceneWidth = Math.max(1.0, scene.getWidth());
        double sceneHeight = Math.max(1.0, scene.getHeight());
        double x = getLayoutX();
        double y = getLayoutY();
        if (x + width < VISIBLE_MARGIN) return DockEdge.LEFT;
        if (x > sceneWidth - VISIBLE_MARGIN) return DockEdge.RIGHT;
        if (y + height < VISIBLE_MARGIN) return DockEdge.TOP;
        if (y > sceneHeight - VISIBLE_MARGIN) return DockEdge.BOTTOM;
        return DockEdge.nearest(
            Math.max(0.0, x),
            Math.max(0.0, sceneWidth - (x + width)),
            Math.max(0.0, y),
            Math.max(0.0, sceneHeight - (y + height)));
    }
}
