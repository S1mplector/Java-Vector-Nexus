package com.jvn.editor.ui.actioneditor;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays out {@link CollapsibleToolbarCluster}s in rows that fit its width, and animates them to their new places
 * when the width changes or a cluster is expanded or pinned.
 *
 * <p>In {@link LayoutMode#DYNAMIC} the clusters are sorted before they are placed: pinned ones first, then
 * collapsed ones before expanded ones, then wide ones before narrow ones, and otherwise in the order they were
 * added. Each cluster goes into the first row that still has room, so a narrow cluster can fill a gap in an
 * earlier row. In {@link LayoutMode#COMPACT} they keep their own order, stand closer together and jump to their
 * places.
 *
 * <p>The pane needs its width to know its height, so its content bias is horizontal. An animation only moves
 * the picture of a cluster with its translation; its layout position is the final one from the start.
 */
public class AnimatedToolbarPane extends Region {
    /**
     * How clusters are laid out. Only {@code DYNAMIC} sorts them and animates changes; {@code COMPACT} keeps
     * their order and uses smaller gaps and headers.
     */
    public enum LayoutMode {
        DYNAMIC,
        COMPACT
    }

    private static final Duration REORDER_DURATION = Duration.millis(220);
    private static final Interpolator REORDER_INTERPOLATOR = Interpolator.SPLINE(0.2, 0.0, 0.1, 1.0);

    private final double hgap;
    private final double vgap;
    private final List<CollapsibleToolbarCluster> clusters = new ArrayList<>();
    /**
     * Position of each cluster in the order in which they were added or swapped, used when nothing else
     * decides.
     */
    private final Map<CollapsibleToolbarCluster, Integer> baseOrder = new IdentityHashMap<>();
    /** Where each cluster was placed last. A cluster without an entry appears at its place without moving there. */
    private final Map<Node, LayoutCell> lastTargets = new IdentityHashMap<>();
    private final Map<Node, Timeline> activeAnimations = new IdentityHashMap<>();
    private final Map<String, MarkerRegion> markers = new LinkedHashMap<>();
    private List<CollapsibleToolbarCluster> lastOrderedClusters = List.of();

    /** Whether the next layout moves the clusters to their places instead of placing them at once. */
    private boolean animateNextLayout;
    private LayoutMode layoutMode = LayoutMode.DYNAMIC;

    /**
     * Creates an empty pane. Whenever its width changes by more than half a pixel, the clusters move to their
     * new places.
     *
     * @param hgap gap between the clusters of a row in pixels; negative values count as 0
     * @param vgap gap between two rows in pixels; negative values count as 0
     */
    public AnimatedToolbarPane(double hgap, double vgap) {
        this.hgap = Math.max(0.0, hgap);
        this.vgap = Math.max(0.0, vgap);
        widthProperty().addListener((obs, oldWidth, newWidth) -> {
            if (oldWidth == null || newWidth == null) return;
            if (Math.abs(newWidth.doubleValue() - oldWidth.doubleValue()) > 0.5) {
                triggerAnimatedLayout();
            }
        });
    }

    /**
     * Adds a cluster after the others and gives it the pane's layout mode. From then on, expanding or pinning
     * it lays out the pane again. A cluster that is already in the pane is ignored, and so is {@code null}.
     */
    public void addCluster(CollapsibleToolbarCluster cluster) {
        if (cluster == null || clusters.contains(cluster)) {
            return;
        }
        clusters.add(cluster);
        baseOrder.put(cluster, clusters.size() - 1);
        cluster.setLayoutMode(layoutMode);
        getChildren().add(cluster);
        cluster.expandedProperty().addListener((obs, oldValue, newValue) -> triggerAnimatedLayout());
        cluster.pinnedProperty().addListener((obs, oldValue, newValue) -> triggerAnimatedLayout());
    }

    /**
     * Puts a cluster in the place of another. If the old one isn't in the pane, the new one is added at the
     * end. Nothing happens if either is {@code null} or both are the same.
     */
    public void replaceCluster(CollapsibleToolbarCluster oldCluster, CollapsibleToolbarCluster newCluster) {
        if (oldCluster == null || newCluster == null || oldCluster == newCluster) {
            return;
        }
        int index = clusters.indexOf(oldCluster);
        if (index < 0) {
            addCluster(newCluster);
            return;
        }
        int order = baseOrder.getOrDefault(oldCluster, index);
        clusters.set(index, newCluster);
        baseOrder.remove(oldCluster);
        baseOrder.put(newCluster, order);
        getChildren().remove(oldCluster);
        if (!getChildren().contains(newCluster)) {
            getChildren().add(newCluster);
        }
        newCluster.setLayoutMode(layoutMode);
        newCluster.expandedProperty().addListener((obs, oldValue, newValue) -> triggerAnimatedLayout());
        newCluster.pinnedProperty().addListener((obs, oldValue, newValue) -> triggerAnimatedLayout());
        lastTargets.remove(oldCluster);
        Timeline animation = activeAnimations.remove(oldCluster);
        if (animation != null) {
            animation.stop();
        }
        triggerAnimatedLayout();
    }

    /**
     * Removes a cluster from the pane, stops its movement and closes the gap. The pane keeps listening to the
     * cluster, which only causes a needless layout.
     */
    public void removeCluster(CollapsibleToolbarCluster cluster) {
        if (cluster == null) {
            return;
        }
        clusters.remove(cluster);
        baseOrder.remove(cluster);
        getChildren().remove(cluster);
        lastTargets.remove(cluster);
        Timeline animation = activeAnimations.remove(cluster);
        if (animation != null) {
            animation.stop();
        }
        triggerAnimatedLayout();
    }

    /**
     * Returns an unmodifiable copy of the clusters in the order they were added or swapped, which can differ
     * from the order on screen.
     */
    public List<CollapsibleToolbarCluster> getClustersSnapshot() {
        return List.copyOf(clusters);
    }

    /**
     * Exchanges the places of two clusters. Nothing happens if either isn't in the pane. In
     * {@link LayoutMode#DYNAMIC} the change is only visible between clusters that are otherwise sorted alike.
     */
    public void swapClusters(CollapsibleToolbarCluster first, CollapsibleToolbarCluster second) {
        if (first == null || second == null || first == second) {
            return;
        }
        int firstIndex = clusters.indexOf(first);
        int secondIndex = clusters.indexOf(second);
        if (firstIndex < 0 || secondIndex < 0) {
            return;
        }
        clusters.set(firstIndex, second);
        clusters.set(secondIndex, first);
        int firstOrder = baseOrder.getOrDefault(first, firstIndex);
        int secondOrder = baseOrder.getOrDefault(second, secondIndex);
        baseOrder.put(first, secondOrder);
        baseOrder.put(second, firstOrder);
        triggerAnimatedLayout();
    }

    /** Returns the current layout mode. */
    public LayoutMode getLayoutMode() {
        return layoutMode;
    }

    /**
     * Sets the layout mode of the pane and of every cluster in it. Changing to {@code DYNAMIC} animates the
     * clusters to their places.
     *
     * @param mode the mode; {@code null} means {@code DYNAMIC}
     */
    public void setLayoutMode(LayoutMode mode) {
        LayoutMode resolved = mode != null ? mode : LayoutMode.DYNAMIC;
        if (layoutMode == resolved) {
            return;
        }
        layoutMode = resolved;
        for (CollapsibleToolbarCluster cluster : clusters) {
            cluster.setLayoutMode(resolved);
        }
        animateNextLayout = resolved == LayoutMode.DYNAMIC;
        requestLayout();
    }

    /**
     * Adds an invisible region that always covers the given clusters. It doesn't react to the mouse and takes
     * no space, so other code can find the area of a group of clusters by its id.
     *
     * @param id id of the region; nothing happens if it is blank or already registered
     * @param members clusters to cover; nothing happens without any
     */
    public void registerMarker(String id, Node... members) {
        if (id == null || id.isBlank() || members == null || members.length == 0 || markers.containsKey(id)) {
            return;
        }
        MarkerRegion marker = new MarkerRegion(id, List.of(members));
        markers.put(id, marker);
        getChildren().add(marker);
    }

    /**
     * Requests a new layout and animates the clusters to their places. The animation is left out in
     * {@link LayoutMode#COMPACT}.
     */
    public void triggerAnimatedLayout() {
        animateNextLayout = true;
        requestLayout();
    }

    /** Returns {@code HORIZONTAL}, because the height depends on how many rows the width allows. */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /** Returns the width at which all clusters fit in one row. */
    @Override
    protected double computePrefWidth(double height) {
        Insets insets = getInsets();
        return insets.getLeft() + insets.getRight() + naturalContentWidth();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    /**
     * Returns the height of the rows at a width. A width of 0 or less stands for the preferred width, which
     * gives one row.
     */
    @Override
    protected double computePrefHeight(double width) {
        Insets insets = getInsets();
        double availableWidth = width <= 0
            ? naturalContentWidth()
            : Math.max(1.0, width - insets.getLeft() - insets.getRight());
        LayoutPlan plan = buildLayoutPlan(availableWidth, insets.getLeft(), insets.getTop());
        return insets.getTop() + plan.height() + insets.getBottom();
    }

    /**
     * Places the clusters and then the marker regions. Clusters move to their places if that was requested or
     * if their order on screen has changed since the last layout.
     */
    @Override
    protected void layoutChildren() {
        Insets insets = getInsets();
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double availableWidth = Math.max(1.0, getWidth() - left - snappedRightInset());
        LayoutPlan plan = buildLayoutPlan(availableWidth, left, top);
        boolean animateTransitions = layoutMode == LayoutMode.DYNAMIC
            && (animateNextLayout || !sameOrder(plan.orderedClusters(), lastOrderedClusters));
        animateNextLayout = false;
        lastOrderedClusters = List.copyOf(plan.orderedClusters());

        for (CollapsibleToolbarCluster cluster : clusters) {
            LayoutCell cell = plan.cells().get(cluster);
            if (cell == null) {
                continue;
            }
            placeCluster(cluster, cell, animateTransitions);
        }

        for (MarkerRegion marker : markers.values()) {
            marker.update(plan.cells());
        }
    }

    /**
     * Puts a node at its place. To animate it, the node is moved there at once and shifted back to where it is
     * visible now, and the shift then shrinks to 0. An animation that is still running is replaced and
     * continues from the current position. Differences below half a pixel aren't animated.
     *
     * @param node node to place
     * @param cell its new position and size
     * @param animateTransitions whether it moves there; a node that is placed for the first time never does
     */
    private void placeCluster(Node node, LayoutCell cell, boolean animateTransitions) {
        LayoutCell lastCell = lastTargets.get(node);
        double visualX = node.getLayoutX() + node.getTranslateX();
        double visualY = node.getLayoutY() + node.getTranslateY();

        node.resizeRelocate(cell.x(), cell.y(), cell.width(), cell.height());

        if (lastCell == null) {
            lastTargets.put(node, cell);
            node.setTranslateX(0.0);
            node.setTranslateY(0.0);
            return;
        }

        if (animateTransitions && !approximatelySame(lastCell, cell)) {
            Timeline timeline = activeAnimations.remove(node);
            if (timeline != null) {
                timeline.stop();
            }
            double offsetX = visualX - cell.x();
            double offsetY = visualY - cell.y();
            node.setTranslateX(offsetX);
            node.setTranslateY(offsetY);

            Timeline motion = new Timeline(
                new KeyFrame(Duration.ZERO,
                    new KeyValue(node.translateXProperty(), offsetX),
                    new KeyValue(node.translateYProperty(), offsetY)
                ),
                new KeyFrame(REORDER_DURATION,
                    new KeyValue(node.translateXProperty(), 0.0, REORDER_INTERPOLATOR),
                    new KeyValue(node.translateYProperty(), 0.0, REORDER_INTERPOLATOR)
                )
            );
            motion.setOnFinished(event -> activeAnimations.remove(node));
            activeAnimations.put(node, motion);
            motion.play();
        }

        lastTargets.put(node, cell);
    }

    /**
     * Distributes the clusters over rows and works out the position of each, without changing any node.
     *
     * @param availableWidth width for the rows in pixels
     * @param left x position of the rows
     * @param top y position of the first row
     * @return positions of all clusters and the size of the content without insets
     */
    private LayoutPlan buildLayoutPlan(double availableWidth, double left, double top) {
        double resolvedHgap = effectiveHgap();
        double resolvedVgap = effectiveVgap();
        List<CollapsibleToolbarCluster> ordered = orderedClusters();
        Map<Node, LayoutCell> cells = new IdentityHashMap<>();
        if (ordered.isEmpty()) {
            return new LayoutPlan(List.of(), cells, 0.0, 0.0);
        }

        List<RowPlan> rows = new ArrayList<>();
        for (CollapsibleToolbarCluster cluster : ordered) {
            double width = snapSizeX(preferredClusterWidth(cluster));
            double height = snapSizeY(preferredClusterHeight(cluster));
            placeIntoBestRow(rows, cluster, width, height, availableWidth, resolvedHgap);
        }

        double y = top;
        double maxRight = left;
        List<CollapsibleToolbarCluster> visualOrder = new ArrayList<>(ordered.size());

        for (RowPlan row : rows) {
            double x = left;
            for (RowEntry entry : row.entries()) {
                cells.put(entry.cluster(), new LayoutCell(x, y, entry.width(), entry.height()));
                visualOrder.add(entry.cluster());
                x += entry.width() + resolvedHgap;
                maxRight = Math.max(maxRight, x - resolvedHgap);
            }
            y += row.height() + resolvedVgap;
        }

        double contentWidth = Math.max(0.0, maxRight - left);
        double contentHeight = Math.max(0.0, y - top - resolvedVgap);
        return new LayoutPlan(visualOrder, cells, contentWidth, contentHeight);
    }

    /** Returns the clusters in the order in which they are placed, see the description of the class. */
    private List<CollapsibleToolbarCluster> orderedClusters() {
        if (layoutMode == LayoutMode.COMPACT) {
            return List.copyOf(clusters);
        }
        List<CollapsibleToolbarCluster> ordered = new ArrayList<>(clusters);
        Comparator<CollapsibleToolbarCluster> comparator = Comparator
            .comparing(CollapsibleToolbarCluster::isPinned)
            .reversed()
            .thenComparing(CollapsibleToolbarCluster::isExpanded)
            .reversed()
            .thenComparingDouble(this::preferredClusterWidth)
            .reversed()
            .thenComparingInt(cluster -> baseOrder.getOrDefault(cluster, Integer.MAX_VALUE));
        ordered.sort(comparator);
        return ordered;
    }

    /**
     * Returns the preferred width of a cluster, or its minimum width if that isn't a usable number. The result
     * is never negative.
     */
    private double preferredClusterWidth(CollapsibleToolbarCluster cluster) {
        if (cluster == null) return 0.0;
        double width = cluster.prefWidth(-1);
        if (!Double.isFinite(width) || width < 0.0) {
            width = cluster.minWidth(-1);
        }
        return Math.max(0.0, width);
    }

    /**
     * Returns the preferred height of a cluster, or its minimum height if that isn't a usable number. The
     * result is never negative.
     */
    private double preferredClusterHeight(CollapsibleToolbarCluster cluster) {
        if (cluster == null) return 0.0;
        double height = cluster.prefHeight(-1);
        if (!Double.isFinite(height) || height < 0.0) {
            height = cluster.minHeight(-1);
        }
        return Math.max(0.0, height);
    }

    /** Returns the width of all clusters next to each other, with the gaps between them and without insets. */
    private double naturalContentWidth() {
        if (clusters.isEmpty()) {
            return 0.0;
        }
        double width = 0.0;
        double resolvedHgap = effectiveHgap();
        for (int i = 0; i < clusters.size(); i++) {
            if (i > 0) {
                width += resolvedHgap;
            }
            width += preferredClusterWidth(clusters.get(i));
        }
        return width;
    }

    static List<List<Integer>> packWidthRows(List<Double> widths, double availableWidth, double hgap) {
        List<RowWidthPlan> rows = new ArrayList<>();
        if (widths == null || widths.isEmpty()) {
            return List.of();
        }
        double resolvedAvailableWidth = Math.max(1.0, availableWidth);
        double resolvedGap = Math.max(0.0, hgap);
        for (int i = 0; i < widths.size(); i++) {
            double width = widths.get(i) != null ? Math.max(0.0, widths.get(i)) : 0.0;
            placeWidthIntoBestRow(rows, i, width, resolvedAvailableWidth, resolvedGap);
        }
        List<List<Integer>> packed = new ArrayList<>(rows.size());
        for (RowWidthPlan row : rows) {
            packed.add(List.copyOf(row.indices()));
        }
        return List.copyOf(packed);
    }

    /** Adds a cluster to the first row with enough room, or to a new one if there is none. */
    private void placeIntoBestRow(List<RowPlan> rows,
                                  CollapsibleToolbarCluster cluster,
                                  double width,
                                  double height,
                                  double availableWidth,
                                  double hgap) {
        RowPlan target = null;
        for (RowPlan row : rows) {
            if (row.canFit(width, availableWidth, hgap)) {
                target = row;
                break;
            }
        }
        if (target == null) {
            target = new RowPlan();
            rows.add(target);
        }
        target.add(cluster, width, height, hgap);
    }

    /**
     * Returns the gap between clusters in the current mode. {@code COMPACT} takes off 5 pixels but keeps at
     * least 2.
     */
    private double effectiveHgap() {
        return layoutMode == LayoutMode.COMPACT ? Math.max(2.0, hgap - 5.0) : hgap;
    }

    /**
     * Returns the gap between rows in the current mode. {@code COMPACT} takes off 8 pixels but never goes below
     * 0.
     */
    private double effectiveVgap() {
        return layoutMode == LayoutMode.COMPACT ? Math.max(0.0, vgap - 8.0) : vgap;
    }

    private static void placeWidthIntoBestRow(List<RowWidthPlan> rows,
                                              int index,
                                              double width,
                                              double availableWidth,
                                              double hgap) {
        RowWidthPlan target = null;
        for (RowWidthPlan row : rows) {
            if (row.canFit(width, availableWidth, hgap)) {
                target = row;
                break;
            }
        }
        if (target == null) {
            target = new RowWidthPlan();
            rows.add(target);
        }
        target.add(index, width, hgap);
    }

    /** Returns whether two lists hold the same cluster objects in the same order. */
    private static boolean sameOrder(List<CollapsibleToolbarCluster> left, List<CollapsibleToolbarCluster> right) {
        if (left == right) return true;
        if (left == null || right == null || left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i) != right.get(i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether two places differ by less than half a pixel in position and size. A missing place differs
     * from every other.
     */
    private static boolean approximatelySame(LayoutCell left, LayoutCell right) {
        if (left == null || right == null) return false;
        return Math.abs(left.x() - right.x()) < 0.5
            && Math.abs(left.y() - right.y()) < 0.5
            && Math.abs(left.width() - right.width()) < 0.5
            && Math.abs(left.height() - right.height()) < 0.5;
    }

    /** Position and size of a cluster within the pane, in pixels. */
    private record LayoutCell(double x, double y, double width, double height) {}

    /** A cluster in a row with the size it will get. */
    private record RowEntry(CollapsibleToolbarCluster cluster, double width, double height) {}

    /**
     * Where all clusters go.
     *
     * @param orderedClusters the clusters from left to right and top to bottom
     * @param cells position and size of each cluster
     * @param width width of the widest row
     * @param height height of all rows with the gaps between them
     */
    private record LayoutPlan(List<CollapsibleToolbarCluster> orderedClusters,
                              Map<Node, LayoutCell> cells,
                              double width,
                              double height) {}

    /** A row that is being filled with clusters. It is as tall as its tallest cluster. */
    private static final class RowPlan {
        private final List<RowEntry> entries = new ArrayList<>();
        private double usedWidth;
        private double height;

        /**
         * Returns whether another cluster fits into the row. An empty row takes any cluster, even one that is
         * wider than the pane. Half a pixel too much is allowed for rounding.
         */
        private boolean canFit(double width, double availableWidth, double hgap) {
            if (entries.isEmpty()) return true;
            return usedWidth + hgap + width <= availableWidth + 0.5;
        }

        /** Adds a cluster at the end of the row and updates the row's width and height. */
        private void add(CollapsibleToolbarCluster cluster, double width, double height, double hgap) {
            if (!entries.isEmpty()) {
                usedWidth += hgap;
            }
            entries.add(new RowEntry(cluster, width, height));
            usedWidth += width;
            this.height = Math.max(this.height, height);
        }

        /** Returns the row's clusters from left to right. */
        private List<RowEntry> entries() {
            return entries;
        }

        /** Returns the height of the tallest cluster. */
        private double height() {
            return height;
        }
    }

    private static final class RowWidthPlan {
        private final List<Integer> indices = new ArrayList<>();
        private double usedWidth;

        private boolean canFit(double width, double availableWidth, double hgap) {
            if (indices.isEmpty()) return true;
            return usedWidth + hgap + width <= availableWidth + 0.5;
        }

        private void add(int index, double width, double hgap) {
            if (!indices.isEmpty()) {
                usedWidth += hgap;
            }
            indices.add(index);
            usedWidth += width;
        }

        private List<Integer> indices() {
            return indices;
        }
    }

    /**
     * The invisible region of {@link #registerMarker}. It isn't managed, so it doesn't affect the size of the
     * pane.
     */
    private static final class MarkerRegion extends Region {
        private final List<Node> members;

        private MarkerRegion(String id, List<Node> members) {
            this.members = members == null ? List.of() : List.copyOf(members);
            setId(id);
            setManaged(false);
            setMouseTransparent(true);
            setOpacity(0.0);
        }

        /**
         * Moves the region around those of its members that have been placed. Without any, its size becomes 0.
         *
         * @param cells places of the clusters after the current layout
         */
        private void update(Map<Node, LayoutCell> cells) {
            if (members.isEmpty() || cells == null) {
                resizeRelocate(0.0, 0.0, 0.0, 0.0);
                return;
            }

            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;

            for (Node member : members) {
                LayoutCell cell = cells.get(member);
                if (cell == null) continue;
                minX = Math.min(minX, cell.x());
                minY = Math.min(minY, cell.y());
                maxX = Math.max(maxX, cell.x() + cell.width());
                maxY = Math.max(maxY, cell.y() + cell.height());
            }

            if (!Double.isFinite(minX) || !Double.isFinite(minY) || !Double.isFinite(maxX) || !Double.isFinite(maxY)) {
                resizeRelocate(0.0, 0.0, 0.0, 0.0);
                return;
            }

            resizeRelocate(minX, minY, Math.max(0.0, maxX - minX), Math.max(0.0, maxY - minY));
        }
    }
}
