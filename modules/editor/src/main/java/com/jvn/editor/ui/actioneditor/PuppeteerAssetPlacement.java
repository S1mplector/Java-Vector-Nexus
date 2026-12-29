package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.ProjectViewportSpec;

/**
 * Chooses the size and position of an image that is dropped onto Puppeteer's stage, depending on what the image
 * is used for.
 */
final class PuppeteerAssetPlacement {
    /**
     * A size and position in scene units. The origin is the point of the image, as a fraction of its size, that
     * is placed at {@code x} and {@code y}.
     */
    record Placement(
        double width,
        double height,
        double originX,
        double originY,
        double x,
        double y,
        double z
    ) {}

    private PuppeteerAssetPlacement() {
    }

    /**
     * Plans a placement: a background covers the stage, a character stands at its bottom edge and a prop is
     * centered.
     *
     * @param role use of the image; {@code null} for a prop
     * @param viewport size of the stage, or {@code null} for the default size
     * @param naturalWidth width of the image; 1 or less if unknown
     * @param naturalHeight height of the image; 1 or less if unknown
     */
    static Placement plan(
        PuppeteerAssetPlacementRole role,
        ProjectViewportSpec.Dimensions viewport,
        double naturalWidth,
        double naturalHeight
    ) {
        PuppeteerAssetPlacementRole resolvedRole = role != null ? role : PuppeteerAssetPlacementRole.PROP;
        double viewportWidth = Math.max(1.0, viewport != null ? viewport.width() : ProjectViewportSpec.DEFAULT_WIDTH);
        double viewportHeight = Math.max(1.0, viewport != null ? viewport.height() : ProjectViewportSpec.DEFAULT_HEIGHT);
        double centerX = viewportWidth * 0.5;
        double centerY = viewportHeight * 0.5;

        double safeNaturalWidth = naturalWidth > 1.0 ? naturalWidth : -1.0;
        double safeNaturalHeight = naturalHeight > 1.0 ? naturalHeight : -1.0;

        return switch (resolvedRole) {
            case BACKGROUND -> planBackground(viewportWidth, viewportHeight, centerX, centerY, safeNaturalWidth, safeNaturalHeight);
            case CHARACTER -> planCharacter(viewportWidth, viewportHeight, centerX, safeNaturalWidth, safeNaturalHeight);
            case PROP -> planProp(viewportWidth, viewportHeight, centerX, centerY, safeNaturalWidth, safeNaturalHeight);
        };
    }

    /**
     * Covers the stage with a background. The image keeps its proportions, so it can stick out on two sides. If
     * its size is unknown, it is stretched to the size of the stage.
     */
    private static Placement planBackground(
        double viewportWidth,
        double viewportHeight,
        double centerX,
        double centerY,
        double naturalWidth,
        double naturalHeight
    ) {
        double width = viewportWidth;
        double height = viewportHeight;
        if (naturalWidth > 0.0 && naturalHeight > 0.0) {
            double scale = Math.max(viewportWidth / naturalWidth, viewportHeight / naturalHeight);
            width = naturalWidth * scale;
            height = naturalHeight * scale;
        }
        return new Placement(width, height, 0.5, 0.5, centerX, centerY, PuppeteerAssetPlacementRole.BACKGROUND.defaultZ());
    }

    /**
     * Stands a character at the middle of the stage's bottom edge. It is as tall as 85% of the stage, or
     * smaller if it would otherwise be wider than 55% of it. If the image size is unknown, the width is 24% of
     * the stage but at least 160 units.
     */
    private static Placement planCharacter(
        double viewportWidth,
        double viewportHeight,
        double centerX,
        double naturalWidth,
        double naturalHeight
    ) {
        double targetHeight = viewportHeight * 0.85;
        double width = Math.max(160.0, viewportWidth * 0.24);
        double height = targetHeight;
        if (naturalWidth > 0.0 && naturalHeight > 0.0) {
            double scale = Math.min(
                targetHeight / naturalHeight,
                (viewportWidth * 0.55) / naturalWidth
            );
            width = naturalWidth * scale;
            height = naturalHeight * scale;
        }
        return new Placement(width, height, 0.5, 1.0, centerX, viewportHeight, PuppeteerAssetPlacementRole.CHARACTER.defaultZ());
    }

    /**
     * Centers a prop. It is made to fit into 28% of the stage's width and 32% of its height, but small images
     * are never enlarged. If the image size is unknown, it fills that whole area.
     */
    private static Placement planProp(
        double viewportWidth,
        double viewportHeight,
        double centerX,
        double centerY,
        double naturalWidth,
        double naturalHeight
    ) {
        double targetWidth = viewportWidth * 0.28;
        double targetHeight = viewportHeight * 0.32;
        double width = targetWidth;
        double height = targetHeight;
        if (naturalWidth > 0.0 && naturalHeight > 0.0) {
            double scale = Math.min(1.0, Math.min(targetWidth / naturalWidth, targetHeight / naturalHeight));
            width = naturalWidth * scale;
            height = naturalHeight * scale;
        }
        return new Placement(width, height, 0.5, 0.5, centerX, centerY, PuppeteerAssetPlacementRole.PROP.defaultZ());
    }
}
