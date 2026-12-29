package com.jvn.editor.ui.actioneditor;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the separate visible parts of a sprite, such as an arm that is drawn apart from the body, so that the
 * editor can draw a frame around each and offer their centers as pivots. Pixels belong together if they touch
 * on an edge; touching only at a corner is not enough.
 *
 * <p>Every call reads the image again and looks at each of its pixels, which is slow for large sprites.
 * {@link AnimationPreview} and {@link AnchorEditor} therefore keep the results by path.
 */
public class SpritePixelAnalyzer {

    /**
     * Bounding box of one connected visible area, in pixels of the image. The box includes {@link #maxX} and
     * {@link #maxY}. {@link #pixelCount} counts only the visible pixels of the area, not the whole box.
     */
    public static class DetectedRegion {
        public final int minX;
        public final int minY;
        public final int maxX;
        public final int maxY;
        public final int width;
        public final int height;
        public final int pixelCount;

        /** Creates a region from its first and last column and row. Width and height are calculated from them. */
        public DetectedRegion(int minX, int minY, int maxX, int maxY, int pixelCount) {
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
            this.width  = maxX - minX + 1;
            this.height = maxY - minY + 1;
            this.pixelCount = pixelCount;
        }

        /** Returns the horizontal center of the box in pixels, which can end in .5. */
        public double centerX() { return (minX + maxX) / 2.0; }
        /** Returns the vertical center of the box in pixels, which can end in .5. */
        public double centerY() { return (minY + maxY) / 2.0; }
    }

    private static final int ALPHA_THRESHOLD  = 32;   // pixels with alpha ≤ this are transparent
    private static final int MIN_REGION_PIXELS = 10;  // ignore noise regions smaller than this

    private final File projectRoot;

    /**
     * Creates an analyzer for the images of a project. {@code projectRoot} can be {@code null}; then only
     * absolute paths and images on the classpath are found.
     */
    public SpritePixelAnalyzer(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    /**
     * Returns the connected visible areas of a sprite, ordered by their topmost pixel. A pixel is visible if
     * its alpha is above 32 of 255. Areas of fewer than 10 pixels are left out as specks.
     *
     * @param imagePath absolute path, path in the project or name of a resource on the classpath
     * @return the areas in pixels of the image; empty if the image isn't found, can't be read or has no visible
     *     area
     */
    public List<DetectedRegion> detectRegions(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) return List.of();

        Image image = loadImage(imagePath);
        if (image == null) return List.of();

        PixelReader reader = image.getPixelReader();
        if (reader == null) return List.of();

        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) return List.of();

        // Build opaque-pixel map and a BFS visited / label array in one pass.
        boolean[][] opaque  = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = (reader.getArgb(x, y) >>> 24) & 0xff;
                opaque[y][x] = alpha > ALPHA_THRESHOLD;
            }
        }

        // Connected-component labeling via BFS.
        int[][] labels   = new int[h][w];
        boolean[][] visited = new boolean[h][w];
        int nextLabel = 0;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (opaque[y][x] && !visited[y][x]) {
                    ++nextLabel;
                    bfsFill(opaque, labels, visited, x, y, w, h, nextLabel);
                }
            }
        }

        if (nextLabel == 0) return List.of();

        // Accumulate bounding boxes per label.
        int[] minX = new int[nextLabel + 1];
        int[] minY = new int[nextLabel + 1];
        int[] maxX = new int[nextLabel + 1];
        int[] maxY = new int[nextLabel + 1];
        int[] count = new int[nextLabel + 1];

        for (int i = 1; i <= nextLabel; i++) {
            minX[i] = Integer.MAX_VALUE;
            minY[i] = Integer.MAX_VALUE;
            maxX[i] = Integer.MIN_VALUE;
            maxY[i] = Integer.MIN_VALUE;
        }

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int lbl = labels[y][x];
                if (lbl <= 0) continue;
                if (x < minX[lbl]) minX[lbl] = x;
                if (y < minY[lbl]) minY[lbl] = y;
                if (x > maxX[lbl]) maxX[lbl] = x;
                if (y > maxY[lbl]) maxY[lbl] = y;
                count[lbl]++;
            }
        }

        List<DetectedRegion> result = new ArrayList<>();
        for (int i = 1; i <= nextLabel; i++) {
            if (count[i] >= MIN_REGION_PIXELS) {
                result.add(new DetectedRegion(minX[i], minY[i], maxX[i], maxY[i], count[i]));
            }
        }
        return result;
    }

    // ── BFS flood fill ───────────────────────────────────────────────────────

    /**
     * Gives a label to all visible pixels that are connected to a start pixel, and marks them as visited. It
     * uses a queue instead of recursion, which would overflow the stack for large areas.
     */
    private static void bfsFill(boolean[][] opaque, int[][] labels, boolean[][] visited,
                                 int startX, int startY, int width, int height, int label) {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startX, startY});
        visited[startY][startX] = true;

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int cx = cur[0];
            int cy = cur[1];
            labels[cy][cx] = label;

            // 4-connected neighbours
            if (cx + 1 < width  && opaque[cy][cx + 1] && !visited[cy][cx + 1]) { visited[cy][cx + 1] = true; queue.add(new int[]{cx + 1, cy}); }
            if (cx - 1 >= 0     && opaque[cy][cx - 1] && !visited[cy][cx - 1]) { visited[cy][cx - 1] = true; queue.add(new int[]{cx - 1, cy}); }
            if (cy + 1 < height && opaque[cy + 1][cx] && !visited[cy + 1][cx]) { visited[cy + 1][cx] = true; queue.add(new int[]{cx, cy + 1}); }
            if (cy - 1 >= 0     && opaque[cy - 1][cx] && !visited[cy - 1][cx]) { visited[cy - 1][cx] = true; queue.add(new int[]{cx, cy - 1}); }
        }
    }

    // ── Image loading ────────────────────────────────────────────────────────

    /**
     * Loads an image, looking for an absolute path, then in the project and then on the classpath. The size in
     * the file is kept.
     *
     * @return the image, which has no pixels if its file is damaged, or {@code null} if it isn't found
     */
    private Image loadImage(String path) {
        try {
            // Absolute path
            File f = new File(path);
            if (f.isAbsolute() && f.exists()) return new Image(f.toURI().toString());

            // Relative to project root
            if (projectRoot != null) {
                File pf = new File(projectRoot, path);
                if (pf.exists()) return new Image(pf.toURI().toString());
            }

            // Classpath resource
            java.net.URL url = getClass().getClassLoader().getResource(path);
            if (url != null) return new Image(url.toExternalForm());
        } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
        }
        return null;
    }
}
