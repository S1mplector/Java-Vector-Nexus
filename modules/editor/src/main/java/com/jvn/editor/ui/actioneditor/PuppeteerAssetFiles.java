package com.jvn.editor.ui.actioneditor;

import org.jspecify.annotations.Nullable;
import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;

import javafx.scene.image.Image;

/**
 * Finds the images of a project for the preview, with their sizes and visible parts.
 *
 * A path can name several layers, separated by {@code |}.
 */
final class PuppeteerAssetFiles {
    private final @Nullable File projectRoot;

    /** Creates a lookup for a project folder. Without one, only absolute paths and bundled images are found. */
    PuppeteerAssetFiles(@Nullable File projectRoot) {
        this.projectRoot = projectRoot;
    }

    /** Returns the largest width and height among a preset's layers, or -1 for each that is unknown. */
    double[] resolvePresetNaturalSize(AssetPickerPanel.AssetEntry presetEntry) {
        double width = -1.0;
        double height = -1.0;
        if (presetEntry == null || presetEntry.presetLayers.isEmpty()) {
            return new double[]{width, height};
        }
        for (AssetPickerPanel.AssetEntry.PresetLayer layer : presetEntry.presetLayers) {
            if (layer == null || layer.relativePath() == null || layer.relativePath().isBlank()) {
                continue;
            }
            double[] size = resolveAssetNaturalSize(layer.relativePath());
            if (size[0] > width) {
                width = size[0];
            }
            if (size[1] > height) {
                height = size[1];
            }
        }
        return new double[]{width, height};
    }

    /** Returns an image's width and height, or -1 for both if it can't be read. */
    double[] resolveAssetNaturalSize(String relativePath) {
        Image image = loadAssetImage(relativePath);
        if (image != null && image.getWidth() > 1.0 && image.getHeight() > 1.0) {
            return new double[] { image.getWidth(), image.getHeight() };
        }
        return new double[] { -1.0, -1.0 };
    }

    /**
     * Loads a bundled image or one from the project. Returns null if it can't be read. The image isn't kept, so avoid
     * calling this for every frame.
     */
    Image loadAssetImage(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return null;
        try {
            URL resource = getClass().getClassLoader().getResource(relativePath);
            if (resource != null) {
                Image image = new Image(resource.toExternalForm(), false);
                if (image.getWidth() > 1.0 && image.getHeight() > 1.0) {
                    return image;
                }
            }
        } catch (Exception ignored) {
        }
        try {
            File file = new File(relativePath);
            if (!file.isAbsolute() && projectRoot != null) {
                file = new File(projectRoot, relativePath);
            }
            if (file.isFile()) {
                Image image = new Image(file.toURI().toString(), false);
                if (image.getWidth() > 1.0 && image.getHeight() > 1.0) {
                    return image;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Resolves each path of a list. Returns null if there is none. */
    String resolvePreviewAssetPathSpec(String pathSpec) {
        if (pathSpec == null || pathSpec.isBlank()) return null;
        if (pathSpec.indexOf('|') < 0) {
            return resolvePreviewAssetPath(pathSpec.trim());
        }
        StringBuilder out = new StringBuilder();
        for (String token : pathSpec.split("\\|")) {
            String part = token == null ? "" : token.trim();
            if (part.isEmpty()) continue;
            if (!out.isEmpty()) out.append(" | ");
            out.append(resolvePreviewAssetPath(part));
        }
        return out.isEmpty() ? null : out.toString();
    }

    /** Returns the absolute path of a file in the project, or the given path if there is no such file. */
    String resolvePreviewAssetPath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return rawPath;
        File file = new File(rawPath);
        if (!file.isAbsolute() && projectRoot != null) {
            file = new File(projectRoot, rawPath);
        }
        return file.exists() ? file.getAbsolutePath() : rawPath;
    }

    /**
     * Returns left, top, right and bottom of the parts of a sprite that can be seen, in scene coordinates and ignoring
     * its rotation. Returns the whole sprite if the image shows nothing or can't be read.
     */
    double[] computeSnapshotVisualBounds(
        SpritePixelAnalyzer pixelAnalyzer,
        String imagePathSpec,
        double x,
        double y,
        double width,
        double height,
        double originX,
        double originY
    ) {
        double fallbackMinX = x - originX * width;
        double fallbackMinY = y - originY * height;
        double fallbackMaxX = fallbackMinX + width;
        double fallbackMaxY = fallbackMinY + height;
        if (pixelAnalyzer == null || imagePathSpec == null || imagePathSpec.isBlank()) {
            return new double[]{fallbackMinX, fallbackMinY, fallbackMaxX, fallbackMaxY};
        }

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (String layerPath : imagePathSpec.split("\\|")) {
            String path = layerPath == null ? "" : layerPath.trim();
            if (path.isEmpty()) continue;
            List<SpritePixelAnalyzer.DetectedRegion> regions = pixelAnalyzer.detectRegions(path);
            if (regions.isEmpty()) continue;
            Image image = loadAssetImage(path);
            double imageW = image != null && !image.isError() && image.getWidth() > 1.0
                ? image.getWidth()
                : width;
            double imageH = image != null && !image.isError() && image.getHeight() > 1.0
                ? image.getHeight()
                : height;
            double imgToSpriteX = width / Math.max(1.0, imageW);
            double imgToSpriteY = height / Math.max(1.0, imageH);
            for (SpritePixelAnalyzer.DetectedRegion region : regions) {
                double regionMinX = fallbackMinX + region.minX * imgToSpriteX;
                double regionMinY = fallbackMinY + region.minY * imgToSpriteY;
                double regionMaxX = fallbackMinX + (region.minX + region.width) * imgToSpriteX;
                double regionMaxY = fallbackMinY + (region.minY + region.height) * imgToSpriteY;
                minX = Math.min(minX, regionMinX);
                minY = Math.min(minY, regionMinY);
                maxX = Math.max(maxX, regionMaxX);
                maxY = Math.max(maxY, regionMaxY);
            }
        }
        if (!Double.isFinite(minX) || !Double.isFinite(minY)
            || !Double.isFinite(maxX) || !Double.isFinite(maxY)) {
            return new double[]{fallbackMinX, fallbackMinY, fallbackMaxX, fallbackMaxY};
        }
        return new double[]{minX, minY, maxX, maxY};
    }

    /** Makes each path of a list relative to the project. */
    String relativizePreviewAssetPathSpec(String pathSpec) {
        if (pathSpec == null || pathSpec.isBlank()) return "";
        if (pathSpec.indexOf('|') < 0) return relativizePreviewAssetPath(pathSpec.trim());
        StringBuilder out = new StringBuilder();
        for (String token : pathSpec.split("\\|")) {
            String part = token == null ? "" : token.trim();
            if (part.isEmpty()) continue;
            if (!out.isEmpty()) out.append(" | ");
            out.append(relativizePreviewAssetPath(part));
        }
        return out.toString();
    }

    /** Returns the path relative to the project with forward slashes, or unchanged if it is outside. */
    String relativizePreviewAssetPath(String rawPath) {
        if (rawPath == null || rawPath.isBlank() || projectRoot == null) {
            return rawPath == null ? "" : rawPath.trim();
        }
        try {
            Path root = projectRoot.toPath().toAbsolutePath().normalize();
            Path path = Path.of(rawPath.trim()).toAbsolutePath().normalize();
            if (path.startsWith(root)) {
                return root.relativize(path).toString().replace('\\', '/');
            }
        } catch (Exception ignored) {
        }
        return rawPath.trim();
    }
}
