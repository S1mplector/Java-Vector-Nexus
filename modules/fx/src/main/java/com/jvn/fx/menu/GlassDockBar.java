/*
 * SIMJOT - No Derivatives License
 *
 * Copyright (c) 2024-2025 Ilgaz Mehmetoğlu.
 *
 * Source: S1mplector/Simjot at 6cc360eb, GlassDockBar. Reused in the JVN tutorial
 * with the project owner’s permission. See assets/tutorial/icons/Simjot-LICENSE.txt.
 */

package com.jvn.fx.menu;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Simjot's Java2D dock. The host supplies input, frame timing and game artwork. */
final class GlassDockBar {
    record DockItem(String label, BufferedImage ink, BufferedImage paint, boolean enabled) {}
    final int width;
    final int height;
    private final List<DockItem> items;
    private int hoveredIndex = -1;
    private float[] itemScales;
    private float[] itemGlows;
    private float[] itemX;
    private float[] itemY;
    private float[] itemSizes;
    private float[] scatterOffsetX;
    private float[] scatterOffsetY;
    private float[] scatterRotationDeg;
    private float[] scatterScale;
    private float scatterCloudRadiusX = 48f;
    private float scatterCloudRadiusY = 24f;
    private float dockX;
    private float dockWidth;
    private float dockHeight;
    private float expandProgress;
    private long lastHoverNanos;
    private long lastFrameNanos;
    private boolean layoutCacheValid;
    private int cachedLayoutWidth = Integer.MIN_VALUE;
    private float cachedLayoutProgress = Float.NaN;
    private long layoutRevision;
    private int[] cachedDrawOrder;
    private boolean drawOrderDirty = true;
    private int drawOrderHoveredIndex = Integer.MIN_VALUE;
    private long drawOrderLayoutRevision = -1L;
    private final float uiScale;
    private final int itemSize;
    private final int itemSpacing;
    private final int dockPaddingH;
    private final int dockPaddingV;
    private final int iconSize;
    private final float minCollapsedItemSize;
    private final float hoverZoneMargin;
    private final int labelArea;
    private final int cornerRadius;
    private final Font labelFont;

    // Visual constants
    private static final int BASE_ITEM_SIZE = 72;
    private static final int BASE_ITEM_SPACING = 16;
    private static final int BASE_DOCK_PADDING_H = 28;
    private static final int BASE_DOCK_PADDING_V = 18;
    private static final int BASE_ICON_SIZE = 42;
    private static final float MAX_SCALE = 1.12f;
    private static final float MAX_GLOW = 1f;
    private static final float SCATTER_COLLAPSED_SCALE = 0.85f;
    private static final float SCATTER_BASE_RADIUS_X = 40f;
    private static final float SCATTER_BASE_RADIUS_Y = 21f;
    private static final float SCATTER_EXTRA_RADIUS_PER_ITEM_X = 6f;
    private static final float SCATTER_EXTRA_RADIUS_PER_ITEM_Y = 3f;
    private static final float SCATTER_MIN_ICON_GAP = 6f;
    private static final float SCATTER_MAX_ROTATION_DEG = 15f;
    private static final float BASE_MIN_COLLAPSED_ITEM_SIZE = 46f;
    private static final float ANIMATION_RATE = 10.5f;
    private static final long COLLAPSE_LINGER_NS = 170_000_000L;
    private static final float LAYOUT_EPSILON = 0.001f;
    private static final int ICON_SIZE_QUANTUM = 2;
    private static final float BASE_HOVER_ZONE_MARGIN = 14f;
    private static final int BASE_LABEL_AREA = 18;
    private static final int BASE_CORNER_RADIUS = 36;
    private static final Font BASE_LABEL_FONT = new Font("SF Pro Text", Font.PLAIN, 11);

    // Text colors
    private static final Color TEXT_COLOR = new Color(50, 55, 65);
    private static final Color TEXT_SHADOW = new Color(255, 255, 255, 180);

    GlassDockBar(List<DockItem> items, Color accent) {
        this.accent = accent;
        this.items = List.copyOf(items);
        this.uiScale = 1f;
        this.itemSize = Math.max(44, Math.round(BASE_ITEM_SIZE * this.uiScale));
        this.itemSpacing = Math.max(8, Math.round(BASE_ITEM_SPACING * this.uiScale));
        this.dockPaddingH = Math.max(14, Math.round(BASE_DOCK_PADDING_H * this.uiScale));
        this.dockPaddingV = Math.max(10, Math.round(BASE_DOCK_PADDING_V * this.uiScale));
        this.iconSize = Math.max(20, Math.round(BASE_ICON_SIZE * this.uiScale));
        this.minCollapsedItemSize = Math.max(28f, BASE_MIN_COLLAPSED_ITEM_SIZE * this.uiScale);
        this.hoverZoneMargin = BASE_HOVER_ZONE_MARGIN * Math.max(0.8f, this.uiScale);
        this.labelArea = BASE_LABEL_AREA;
        this.cornerRadius = Math.max(16, Math.round(BASE_CORNER_RADIUS * this.uiScale));
        this.labelFont = BASE_LABEL_FONT.deriveFont(Math.max(9f, 11f * this.uiScale));

        itemScales = new float[items.size()];
        itemGlows = new float[items.size()];
        itemX = new float[items.size()];
        itemY = new float[items.size()];
        itemSizes = new float[items.size()];
        scatterOffsetX = new float[items.size()];
        scatterOffsetY = new float[items.size()];
        scatterRotationDeg = new float[items.size()];
        scatterScale = new float[items.size()];
        for (int i = 0; i < items.size(); i++) {
            itemScales[i] = 1f;
            itemGlows[i] = 0f;
        }
        rebuildScatterLayout();
        width = dockPaddingH * 2 + items.size() * itemSize + Math.max(0, items.size() - 1) * itemSpacing;
        // Include painted dock curvature/shadow budget to avoid bottom clipping in compact toolbars.
        int dockBodyHeight = Math.round(dockPaddingV * 2f + itemSize + 8f * uiScale);
        int shadowBudget = Math.max(4, Math.round(8f * uiScale));
        height = dockBodyHeight + shadowBudget + labelArea;
        updateLayoutCache(width, expandProgress);
    }

    java.awt.geom.Rectangle2D bounds(int i) {
        return new java.awt.geom.Rectangle2D.Float(itemX[i], itemY[i], itemSizes[i], itemSizes[i]);
    }

    int getItemAtPoint(Point p) {
        if (p == null || itemX == null || itemY == null || itemSizes == null) {
            return -1;
        }
        int[] drawOrder = buildDrawOrder();
        for (int i = drawOrder.length - 1; i >= 0; i--) {
            int idx = drawOrder[i];
            float x = itemX[idx];
            float y = itemY[idx];
            float size = itemSizes[idx];
            if (p.x >= x && p.x < x + size && p.y >= y && p.y < y + size) {
                return idx;
            }
        }
        return -1;
    }

    private int[] buildDrawOrder() {
        int n = items.size();
        if (!drawOrderDirty
                && cachedDrawOrder != null
                && cachedDrawOrder.length == n
                && drawOrderHoveredIndex == hoveredIndex
                && drawOrderLayoutRevision == layoutRevision) {
            return cachedDrawOrder;
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        if (n <= 1 || itemY == null || itemSizes == null) {
            return cacheDrawOrder(order);
        }

        // Front-most items should render last. Sort by baseline Y, then by X.
        for (int i = 1; i < n; i++) {
            int key = order[i];
            float keyY = itemY[key] + itemSizes[key] * 0.45f;
            float keyX = itemX != null ? itemX[key] : key;
            int j = i - 1;
            while (j >= 0) {
                int idx = order[j];
                float idxY = itemY[idx] + itemSizes[idx] * 0.45f;
                float idxX = itemX != null ? itemX[idx] : idx;
                if (idxY < keyY - 0.05f || (Math.abs(idxY - keyY) <= 0.05f && idxX <= keyX)) {
                    break;
                }
                order[j + 1] = idx;
                j--;
            }
            order[j + 1] = key;
        }

        // Keep hovered icon on top so hover glow never gets buried.
        if (hoveredIndex >= 0 && hoveredIndex < n) {
            int found = -1;
            for (int i = 0; i < n; i++) {
                if (order[i] == hoveredIndex) {
                    found = i;
                    break;
                }
            }
            if (found >= 0 && found < n - 1) {
                int v = order[found];
                System.arraycopy(order, found + 1, order, found, n - found - 1);
                order[n - 1] = v;
            }
        }
        return cacheDrawOrder(order);
    }

    private int[] cacheDrawOrder(int[] order) {
        cachedDrawOrder = order;
        drawOrderDirty = false;
        drawOrderHoveredIndex = hoveredIndex;
        drawOrderLayoutRevision = layoutRevision;
        return cachedDrawOrder;
    }

    private void invalidateLayoutCache() {
        layoutCacheValid = false;
        invalidateDrawOrderCache();
    }

    private void invalidateDrawOrderCache() {
        drawOrderDirty = true;
    }

    private void rebuildScatterLayout() {
        int n = items.size();
        if (n <= 0 || scatterOffsetX == null || scatterOffsetY == null
                || scatterRotationDeg == null || scatterScale == null) {
            return;
        }

        java.util.Random random = new java.util.Random(0x51F15D0C7A11L ^ (n * 0x9E3779B97F4A7C15L));
        for (int i = 0; i < n; i++) {
            scatterRotationDeg[i] = (random.nextFloat() * 2f - 1f) * (SCATTER_MAX_ROTATION_DEG * 0.55f);
            scatterScale[i] = 0.96f + random.nextFloat() * 0.08f;
        }

        float[] bestX = new float[n];
        float[] bestY = new float[n];
        float[] trialX = new float[n];
        float[] trialY = new float[n];
        float bestOverlap = Float.MAX_VALUE;
        float phaseSeed = random.nextFloat() * (float) (Math.PI * 2.0);
        float baseRadiusX = SCATTER_BASE_RADIUS_X + Math.max(0, n - 4) * SCATTER_EXTRA_RADIUS_PER_ITEM_X;
        float baseRadiusY = SCATTER_BASE_RADIUS_Y + Math.max(0, n - 4) * SCATTER_EXTRA_RADIUS_PER_ITEM_Y;
        float bestRadiusX = baseRadiusX;
        float bestRadiusY = baseRadiusY;

        for (int attempt = 0; attempt < 7; attempt++) {
            float radiusX = baseRadiusX + attempt * 7f;
            float radiusY = baseRadiusY + attempt * 3.6f;

            for (int i = 0; i < n; i++) {
                float angle = phaseSeed + i * 2.3999632f;
                float radial = 0.28f + 0.64f * (float) Math.sqrt((i + 1f) / (n + 0.75f));
                float jitterX = (random.nextFloat() * 2f - 1f) * 3.6f;
                float jitterY = (random.nextFloat() * 2f - 1f) * 2.6f;
                trialX[i] = (float) Math.cos(angle) * radiusX * radial + jitterX;
                trialY[i] = (float) Math.sin(angle) * radiusY * radial + jitterY;
            }

            relaxScatterPoints(trialX, trialY, radiusX, radiusY);
            float overlap = computeMaxIconOverlap(trialX, trialY);
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                bestRadiusX = radiusX;
                bestRadiusY = radiusY;
                System.arraycopy(trialX, 0, bestX, 0, n);
                System.arraycopy(trialY, 0, bestY, 0, n);
            }
            if (overlap <= 0.40f) {
                break;
            }
        }

        // Hard fallback: guarantee non-overlapping positions.
        if (bestOverlap > 0.50f) {
            float maxIcon = 0f;
            for (int i = 0; i < n; i++) {
                maxIcon = Math.max(maxIcon, estimateCollapsedIconSize(i));
            }
            float spacing = maxIcon + SCATTER_MIN_ICON_GAP;
            float startX = -0.5f * spacing * (n - 1);
            float altY = Math.min(8f, spacing * 0.16f);
            for (int i = 0; i < n; i++) {
                bestX[i] = startX + i * spacing;
                bestY[i] = ((i & 1) == 0 ? -altY : altY);
            }
            bestRadiusX = Math.max(baseRadiusX, Math.abs(startX) + spacing * 0.55f + 6f);
            bestRadiusY = Math.max(baseRadiusY, altY + maxIcon * 0.45f + 4f);
        }

        System.arraycopy(bestX, 0, scatterOffsetX, 0, n);
        System.arraycopy(bestY, 0, scatterOffsetY, 0, n);
        scatterCloudRadiusX = bestRadiusX + 4f;
        scatterCloudRadiusY = bestRadiusY + 3f;
    }

    private void relaxScatterPoints(float[] x, float[] y, float radiusX, float radiusY) {
        int n = x.length;
        for (int iter = 0; iter < 72; iter++) {
            float maxOverlap = 0f;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    float dx = x[j] - x[i];
                    float dy = y[j] - y[i];
                    float distSq = dx * dx + dy * dy;
                    float minSep = computeMinIconSeparation(i, j);
                    if (distSq < minSep * minSep) {
                        float dist = (float) Math.sqrt(Math.max(0.0001f, distSq));
                        float push = (minSep - dist) * 0.5f;
                        float nx = dx / dist;
                        float ny = dy / dist;
                        x[i] -= nx * push;
                        y[i] -= ny * push;
                        x[j] += nx * push;
                        y[j] += ny * push;
                        maxOverlap = Math.max(maxOverlap, minSep - dist);
                    }
                }
            }

            for (int i = 0; i < n; i++) {
                clampPointToEllipse(x, y, i, radiusX, radiusY);
            }
            if (maxOverlap <= 0.25f) {
                break;
            }
        }
    }

    private float computeMaxIconOverlap(float[] x, float[] y) {
        int n = x.length;
        float maxOverlap = 0f;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                float dx = x[j] - x[i];
                float dy = y[j] - y[i];
                float dist = (float) Math.sqrt(Math.max(0.0001f, dx * dx + dy * dy));
                float minSep = computeMinIconSeparation(i, j);
                maxOverlap = Math.max(maxOverlap, minSep - dist);
            }
        }
        return maxOverlap;
    }

    private void clampPointToEllipse(float[] x, float[] y, int index, float radiusX, float radiusY) {
        if (radiusX <= 0f || radiusY <= 0f) {
            return;
        }
        float nx = x[index] / radiusX;
        float ny = y[index] / radiusY;
        float len = (float) Math.sqrt(nx * nx + ny * ny);
        if (len > 1f) {
            float inv = 1f / len;
            x[index] *= inv;
            y[index] *= inv;
        }
    }

    private float computeMinIconSeparation(int i, int j) {
        float iconI = estimateCollapsedIconSize(i);
        float iconJ = estimateCollapsedIconSize(j);
        return (iconI + iconJ) * 0.5f + SCATTER_MIN_ICON_GAP;
    }

    private float estimateCollapsedIconSize(int index) {
        float collapsedItemBase = itemSize * SCATTER_COLLAPSED_SCALE;
        float scale = (scatterScale != null && index >= 0 && index < scatterScale.length) ? scatterScale[index] : 1f;
        float collapsedSize = Math.max(minCollapsedItemSize, collapsedItemBase * scale);
        float iconBaseScale = collapsedSize / itemSize;
        float collapsedIconScale = 0.98f + (scale - 0.98f) * 0.35f;
        return Math.max(18f, iconSize * iconBaseScale * collapsedIconScale);
    }

    boolean advance(long now, Point pointer, int keyboardIndex, boolean motion) {
        boolean needsRepaint = false;
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
        }
        float dt = Math.min(0.05f, (now - lastFrameNanos) / 1_000_000_000f);
        lastFrameNanos = now;

        updateLayoutCache(width, expandProgress);
        boolean inActiveZone = pointer != null && isInActiveZone(pointer);
        if (inActiveZone) {
            lastHoverNanos = now;
        }
        boolean shouldExpand = keyboardIndex >= 0 || inActiveZone || (now - lastHoverNanos) < COLLAPSE_LINGER_NS;
        float targetExpand = shouldExpand ? 1f : 0f;

        float expandDiff = targetExpand - expandProgress;
        if (Math.abs(expandDiff) > LAYOUT_EPSILON) {
            float t = !motion ? 1f : 1f - (float)Math.exp(-ANIMATION_RATE * dt);
            expandProgress += expandDiff * t;
            needsRepaint = true;
        } else {
            expandProgress = targetExpand;
        }

        updateLayoutCache(width, expandProgress);
        int newHoveredIndex = keyboardIndex >= 0 ? keyboardIndex : getItemAtPoint(pointer);
        if (newHoveredIndex >= 0 && !items.get(newHoveredIndex).enabled()) newHoveredIndex = -1;
        if (newHoveredIndex != hoveredIndex) {
            hoveredIndex = newHoveredIndex;
            invalidateDrawOrderCache();
            needsRepaint = true;
        }

        float itemT = !motion ? 1f : 1f - (float)Math.exp(-(ANIMATION_RATE + 1.5f) * dt);
        for (int i = 0; i < items.size(); i++) {
            float targetScale = (i == hoveredIndex) ? MAX_SCALE : 1f;
            float targetGlow = (i == hoveredIndex) ? MAX_GLOW : 0f;
            float scaleDiff = targetScale - itemScales[i];
            float glowDiff = targetGlow - itemGlows[i];

            if (Math.abs(scaleDiff) > LAYOUT_EPSILON) {
                itemScales[i] += scaleDiff * itemT;
                needsRepaint = true;
            } else {
                itemScales[i] = targetScale;
            }

            if (Math.abs(glowDiff) > LAYOUT_EPSILON) {
                itemGlows[i] += glowDiff * itemT;
                needsRepaint = true;
            } else {
                itemGlows[i] = targetGlow;
            }
        }

        return needsRepaint;
    }

    private boolean isInActiveZone(Point p) {
        if (dockWidth <= 0f || dockHeight <= 0f) {
            return false;
        }
        float margin = hoverZoneMargin;
        RoundRectangle2D.Float activeZone = new RoundRectangle2D.Float(
            dockX - margin,
            -margin * 0.5f,
            dockWidth + margin * 2f,
            dockHeight + labelArea + margin,
            cornerRadius + margin,
            cornerRadius + margin
        );
        return activeZone.contains(p);
    }

    private void updateLayoutCache(int componentWidth, float progress) {
        if (items.isEmpty() || itemX == null || componentWidth <= 0) {
            return;
        }
        if (layoutCacheValid
                && cachedLayoutWidth == componentWidth
                && Math.abs(cachedLayoutProgress - progress) <= LAYOUT_EPSILON) {
            return;
        }
        if (scatterOffsetX == null || scatterOffsetX.length != items.size()) {
            rebuildScatterLayout();
        }
        float t = easeInOut(progress);
        float itemExpandedSize = itemSize;
        float itemCollapsedBaseSize = itemSize * SCATTER_COLLAPSED_SCALE;
        float expandedWidth = dockPaddingH * 2f + items.size() * itemExpandedSize + Math.max(0, items.size() - 1) * itemSpacing;
        float cloudWidth = itemCollapsedBaseSize + scatterCloudRadiusX * 2f + 14f;
        float collapsedWidth = dockPaddingH * 2f + cloudWidth;
        dockWidth = lerp(collapsedWidth, expandedWidth, t);
        dockHeight = dockPaddingV * 2f + itemSize + 8f * uiScale;
        dockX = (componentWidth - dockWidth) * 0.5f;

        float expandedStartX = dockX + dockPaddingH;
        float expandedY = dockPaddingV;
        float collapsedCenterX = dockX + (dockWidth - itemCollapsedBaseSize) * 0.5f;
        float collapsedY = dockPaddingV + 6f * uiScale;

        for (int i = 0; i < items.size(); i++) {
            float collapsedScale = (scatterScale != null && i < scatterScale.length) ? scatterScale[i] : 1f;
            float collapsedSize = Math.max(minCollapsedItemSize, itemCollapsedBaseSize * collapsedScale);
            float centeredOffsetX = (itemCollapsedBaseSize - collapsedSize) * 0.5f;
            float centeredOffsetY = (itemCollapsedBaseSize - collapsedSize) * 0.5f;
            float sx = (scatterOffsetX != null && i < scatterOffsetX.length) ? scatterOffsetX[i] : 0f;
            float sy = (scatterOffsetY != null && i < scatterOffsetY.length) ? scatterOffsetY[i] : 0f;
            float collapsedX = collapsedCenterX + sx + centeredOffsetX;
            float collapsedItemY = collapsedY + sy + centeredOffsetY;
            float expandedX = expandedStartX + i * (itemSize + itemSpacing);
            itemX[i] = lerp(collapsedX, expandedX, t);
            itemY[i] = lerp(collapsedItemY, expandedY, t);
            itemSizes[i] = lerp(collapsedSize, itemExpandedSize, t);
        }
        layoutCacheValid = true;
        cachedLayoutWidth = componentWidth;
        cachedLayoutProgress = progress;
        layoutRevision++;
        invalidateDrawOrderCache();
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float easeInOut(float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        return clamped * clamped * (3f - 2f * clamped);
    }

    void paint(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        updateLayoutCache(width, expandProgress);

        // Draw dock background
        drawDockBackground(g2);

        // Draw items
        drawItems(g2);

    }

    private void drawDockBackground(Graphics2D g2) {
        if (dockWidth <= 0f || dockHeight <= 0f) {
            return;
        }
        // Calculate dock height to encompass items but not labels
        float dockH = dockHeight;

        // Main shape - pill-like with equal corner radius
        RoundRectangle2D.Float shape = new RoundRectangle2D.Float(dockX, 0, dockWidth, dockH, cornerRadius, cornerRadius);

        // Soft outer shadow - ensure all corners stay rounded
        int shadowLayers = 8;
        for (int i = shadowLayers; i > 0; i--) {
            int alpha = outerGlowAlpha(i, shadowLayers, 18);
            g2.setColor(new Color(0, 0, 0, alpha));
            float spread = (shadowLayers - i) * 1.2f;
            // Corner radius grows with spread to maintain roundness
            float cornerR = cornerRadius + spread * 0.5f;
            g2.fill(new RoundRectangle2D.Float(
                dockX - spread,
                spread * 0.3f,
                dockWidth + spread * 2,
                dockH + spread * 0.7f,
                cornerR, cornerR));
        }

        RadialGradientPaint atmosphere = new RadialGradientPaint(
            new Point2D.Float(dockX + dockWidth * 0.2f, dockH * 0.02f),
            Math.max(dockWidth * 0.95f, dockH * 2.2f),
            new float[]{0f, 0.42f, 1f},
            new Color[]{
                withAlpha(lift(accent, 0.58f), 38),
                withAlpha(Color.WHITE, 14),
                new Color(255, 255, 255, 0)
            }
        );
        g2.setPaint(atmosphere);
        g2.fill(shape);

        GradientPaint body = new GradientPaint(
            dockX, 0, withAlpha(lift(accent, 0.9f), 42),
            dockX, dockH, withAlpha(blend(lift(accent, 0.74f), new Color(232, 239, 248), 0.45f), 18)
        );
        g2.setPaint(body);
        g2.fill(shape);

        // Subtle frosted overlay
        GradientPaint frost = new GradientPaint(
            dockX, 0, new Color(255, 255, 255, 18),
            dockX + dockWidth * 0.75f, dockH, withAlpha(lift(accent, 0.68f), 8)
        );
        g2.setPaint(frost);
        g2.fill(shape);

        // Top gloss highlight
        GradientPaint gloss = new GradientPaint(
            dockX, 0, new Color(255, 255, 255, 35),
            dockX, dockH * 0.35f, new Color(255, 255, 255, 0)
        );
        g2.setPaint(gloss);
        g2.fill(new RoundRectangle2D.Float(dockX + 1, 1, dockWidth - 2, dockH * 0.35f, cornerRadius - 1, cornerRadius - 1));

        GradientPaint lowerTint = new GradientPaint(
            dockX, dockH * 0.58f, withAlpha(accent, 0),
            dockX, dockH, withAlpha(sink(accent, 0.22f), 34)
        );
        g2.setPaint(lowerTint);
        g2.fill(shape);

        // Border - subtle
        g2.setColor(withAlpha(blend(accent, Color.WHITE, 0.6f), 70));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new RoundRectangle2D.Float(dockX + 0.5f, 0.5f, dockWidth - 1, dockH - 1, cornerRadius, cornerRadius));
        g2.setColor(new Color(255, 255, 255, 68));
        g2.draw(new RoundRectangle2D.Float(dockX + 1.35f, 1.35f, dockWidth - 2.7f, dockH - 2.7f,
                Math.max(14f, cornerRadius - 2f), Math.max(14f, cornerRadius - 2f)));
    }

    private void drawItems(Graphics2D g2) {
        if (items.isEmpty() || itemScales == null || itemX == null || itemY == null || itemSizes == null) return;

        g2.setFont(labelFont);
        FontMetrics labelFm = g2.getFontMetrics();

        float buttonReveal = easeInOut((expandProgress - 0.12f) / 0.62f);
        float iconScatterReveal = 1f - buttonReveal;
        float labelAlpha = Math.max(0f, Math.min(1f, (expandProgress - 0.32f) / 0.68f));

        int[] drawOrder = buildDrawOrder();
        for (int drawIdx = 0; drawIdx < drawOrder.length; drawIdx++) {
            int i = drawOrder[drawIdx];
            DockItem item = items.get(i);
            float scale = itemScales[i];
            float glow = itemGlows[i];

            float x = itemX[i];
            float y = itemY[i];
            float baseSize = itemSizes[i];

            float alpha = Math.max(0.5f, 0.76f + buttonReveal * 0.24f);
            Composite oldComposite = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, alpha) * (item.enabled ? 1f : .4f)));

            // Calculate scaled position (scale from center-bottom for bounce effect)
            float interactionScale = 1f + (scale - 1f) * buttonReveal;
            float scaledSize = baseSize * interactionScale;
            float offsetX = (baseSize - scaledSize) * 0.5f;
            float offsetY = baseSize - scaledSize; // Anchor to bottom

            float drawX = x + offsetX;
            float drawY = y + offsetY;

            if (buttonReveal > 0.02f) {
                // Draw item background only after expansion starts.
                float backgroundRadius = Math.max(16f, scaledSize * 0.30f);
                drawItemBackground(g2, drawX, drawY, scaledSize, glow * buttonReveal, backgroundRadius, buttonReveal);
            }

            float iconBaseScale = baseSize / itemSize;
            float scatterScaleAdjust = (scatterScale != null && i < scatterScale.length) ? scatterScale[i] : 1f;
            float collapsedIconScale = 0.98f + (scatterScaleAdjust - 0.98f) * 0.35f;
            float iconPhaseScale = lerp(collapsedIconScale, 1f, buttonReveal);
            int iconScaledSize = quantizeIconSize(Math.max(18, Math.round(iconSize * iconBaseScale * iconPhaseScale)));
            int iconX = Math.round(drawX + (scaledSize - iconScaledSize) * 0.5f);
            int iconY = Math.round(drawY + (scaledSize - iconScaledSize) * 0.5f - 4f * iconBaseScale * buttonReveal);

            if (item.ink != null) {
                AffineTransform oldTransform = g2.getTransform();
                float iconCenterX = iconX + iconScaledSize / 2f;
                float iconCenterY = iconY + iconScaledSize / 2f;
                float scatterTiltDeg = (scatterRotationDeg != null && i < scatterRotationDeg.length) ? scatterRotationDeg[i] : 0f;
                float scatterTilt = (float) Math.toRadians(scatterTiltDeg) * iconScatterReveal;
                float hoverTilt = -0.08f * glow * buttonReveal;
                float totalTilt = scatterTilt + hoverTilt;
                float hoverScale = 1f + (0.08f * glow * buttonReveal);
                g2.translate(iconCenterX, iconCenterY);
                g2.rotate(totalTilt);
                g2.scale(hoverScale, hoverScale);
                g2.translate(-iconCenterX, -iconCenterY);
                drawIcon(g2, item, iconX, iconY, iconScaledSize, glow * buttonReveal);
                g2.setTransform(oldTransform);
            }

            // Draw label
            if (labelAlpha > 0.01f) {
                drawItemLabel(g2, labelFm, item.label, x, y + baseSize + 4f, baseSize, glow, labelAlpha);
            }
            g2.setComposite(oldComposite);
        }
    }

    private void drawItemBackground(Graphics2D g2, float x, float y, float size, float glow, float radius, float reveal) {
        RoundRectangle2D.Float shape = new RoundRectangle2D.Float(x, y, size, size, radius, radius);
        float collapsed = 1f - Math.max(0f, Math.min(1f, expandProgress));
        float revealClamped = Math.max(0f, Math.min(1f, reveal));
        if (revealClamped <= 0.001f) {
            return;
        }

        // Glow effect when hovered - using native aero for smooth falloff
        if (glow > 0.01f) {
            int glowLayers = 6;
            for (int i = 0; i < glowLayers; i++) {
                int baseAlpha = outerGlowAlpha(glowLayers - i, glowLayers, 70);
                int alpha = (int)(baseAlpha * glow);
                Color glowColor = blend(lift(accent, 0.08f), sink(accent, 0.08f), 0.42f);
                g2.setColor(withAlpha(glowColor, alpha));
                float layer = i;
                float cornerR = radius + layer;
                g2.fill(new RoundRectangle2D.Float(x - layer, y - layer, size + layer * 2f, size + layer * 2f, cornerR, cornerR));
            }
        }

        // Item glass capsule; brighten and saturate slightly on hover.
        Color baseTop = withAlpha(lift(accent, 0.94f), Math.round((26 + (18 * collapsed)) * revealClamped));
        Color baseBottom = withAlpha(blend(lift(accent, 0.82f), new Color(236, 242, 250), 0.4f),
                Math.round((18 + (12 * collapsed)) * revealClamped));
        Color hoverTop = withAlpha(lift(accent, 0.78f), Math.round((40 + 22 * glow) * revealClamped));
        Color hoverBottom = withAlpha(lift(accent, 0.62f), Math.round((30 + 18 * glow) * revealClamped));
        GradientPaint body = new GradientPaint(
            x, y, blend(baseTop, hoverTop, glow),
            x, y + size, blend(baseBottom, hoverBottom, glow)
        );
        g2.setPaint(body);
        g2.fill(shape);

        // Top gloss - subtle
        int glossAlpha = Math.round((42 + 38 * glow) * revealClamped);
        GradientPaint itemGloss = new GradientPaint(
            x, y, new Color(255, 255, 255, glossAlpha),
            x, y + size * 0.4f, new Color(255, 255, 255, 0)
        );
        g2.setPaint(itemGloss);
        g2.fill(new RoundRectangle2D.Float(x + 1, y + 1, size - 2, size * 0.35f, radius - 1, radius - 1));

        GradientPaint lowerTint = new GradientPaint(
            x, y + size * 0.6f, withAlpha(accent, 0),
            x, y + size, withAlpha(sink(accent, 0.12f), Math.round((18 + 16 * glow) * revealClamped))
        );
        g2.setPaint(lowerTint);
        g2.fill(shape);

        // Border - subtle
        int borderAlpha = Math.round((34 + 46 * glow) * revealClamped);
        g2.setColor(withAlpha(blend(accent, Color.WHITE, 0.62f), borderAlpha));
        g2.setStroke(new BasicStroke(0.8f));
        g2.draw(shape);
        g2.setColor(new Color(255, 255, 255, Math.round((22 + 18 * glow) * revealClamped)));
        g2.draw(new RoundRectangle2D.Float(x + 1.1f, y + 1.1f, size - 2.2f, size - 2.2f,
                Math.max(10f, radius - 1.5f), Math.max(10f, radius - 1.5f)));
    }

    private final Color accent;

    // The leading edge follows uneven bristles. The original pencil lines stay above the pigment.
    private static void drawIcon(Graphics2D g, DockItem item, int x, int y, int size, float progress) {
        if (item.paint != null && progress > 0f) {
            var brush = new java.awt.geom.Path2D.Float();
            brush.moveTo(x, y);
            for (int row = 0; row <= 32; row++) {
                double v = row / 32.0;
                double edge = 1.32 * progress - .23 * v - .05 + .035 * Math.sin(39 * row);
                brush.lineTo(x + size * Math.max(0, Math.min(1, edge)), y + size * v);
            }
            brush.lineTo(x, y + size);
            brush.closePath();
            var clip = g.getClip();
            // region brush
            g.clip(brush);
            g.drawImage(item.paint, x, y, size, size, null);
            g.setClip(clip);
        }
        g.drawImage(item.ink, x, y, size, size, null);
        // endregion
    }

    private static int outerGlowAlpha(int layer, int size, int maximum) {
        float t = (float) layer / size;
        return Math.round(maximum * t * t);
    }

    private static Color lift(Color c, float amount) { return blend(c, Color.WHITE, amount); }
    private static Color sink(Color c, float amount) { return blend(c, Color.BLACK, amount); }
    private static Color blend(Color a, Color b, float t) {
        if (a == null) return b;
        if (b == null) return a;
        float k = Math.max(0f, Math.min(1f, t));
        float inv = 1f - k;
        int r = Math.round(a.getRed() * inv + b.getRed() * k);
        int g = Math.round(a.getGreen() * inv + b.getGreen() * k);
        int bl = Math.round(a.getBlue() * inv + b.getBlue() * k);
        int al = Math.round(a.getAlpha() * inv + b.getAlpha() * k);
        return new Color(r, g, bl, al);
    }

    private static Color withAlpha(Color color, int alpha) {
        if (color == null) return new Color(255, 255, 255, Math.max(0, Math.min(255, alpha)));
        int safe = Math.max(0, Math.min(255, alpha));
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), safe);
    }

    private void drawItemLabel(Graphics2D g2, FontMetrics fm, String label, float x, float y, float width, float glow, float visibility) {
        if (visibility <= 0.01f) {
            return;
        }
        int textWidth = fm.stringWidth(label);
        int textX = Math.round(x + (width - textWidth) * 0.5f);
        int textY = Math.round(y + fm.getAscent());

        // Text shadow for readability
        int shadowAlpha = Math.round(TEXT_SHADOW.getAlpha() * visibility);
        g2.setColor(new Color(TEXT_SHADOW.getRed(), TEXT_SHADOW.getGreen(), TEXT_SHADOW.getBlue(), shadowAlpha));
        g2.drawString(label, textX, textY + 1);

        // Main text
        float alpha = (0.7f + 0.3f * glow) * visibility;
        g2.setColor(new Color(
            TEXT_COLOR.getRed(),
            TEXT_COLOR.getGreen(),
            TEXT_COLOR.getBlue(),
            (int)(255 * alpha)
        ));
        g2.drawString(label, textX, textY);
    }

    private static int quantizeIconSize(int size) {
        if (size <= ICON_SIZE_QUANTUM) return size;
        return Math.max(1, Math.round(size / (float) ICON_SIZE_QUANTUM) * ICON_SIZE_QUANTUM);
    }

}
