package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.TimelineRows.HEADER_HEIGHT;
import static com.jvn.editor.ui.actioneditor.TimelineRows.ROW_HEIGHT;
import static com.jvn.editor.ui.actioneditor.TimelineScale.LABEL_WIDTH;

import com.jvn.core.math.Scalars;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

/**
 * Draws one frame of the timeline: the ruler, the rows with their keyframes, the cues, the playhead and what belongs to the
 * mouse.
 *
 * <p>Everything that is drawn comes from a {@link Frame}, which {@link TimelinePanel} fills for each call. The painter
 * changes nothing and keeps nothing, so create a new one for each frame. What is under the mouse is found by the panel with
 * the same {@link TimelineRow}s, so the two always agree. For use on the JavaFX thread.
 */
final class TimelinePainter {
    private static final double ORBIT_RISK_ICON_SIZE = TimelinePanel.ORBIT_RISK_ICON_SIZE;
    private static final Color BG_COLOR = Color.web("#121212");
    private static final Color GRID_COLOR = Color.web("#2a2a2a");
    private static final Color PLAYHEAD_COLOR = Color.web("#f38ba8");
    private static final Color KEYFRAME_SELECTED_COLOR = Color.web("#f0b673");
    private static final Color TEXT_COLOR = Color.web("#e6e6e6");

    /**
     * What a frame shows.
     *
     * @param project project with the loop, the cues, the constraints and the playhead
     * @param scale zoom and scroll offsets
     * @param rows all rows from top to bottom
     * @param selection selected target and property
     * @param keys selected keyframes
     * @param primaryKey keyframe that is being edited, or {@code null}
     * @param selectedExpression selected change of expression, or {@code null}
     * @param hover what is under the mouse
     * @param marquee rectangle that is being dragged to select keyframes, or {@code null}
     * @param width width of the canvas in pixels
     * @param height height of the canvas in pixels
     */
    record Frame(AnimationProject project, TimelineScale scale, List<TimelineRow> rows, TimelineRows.Selection selection,
                 KeyframeSelectionModel keys, Keyframe primaryKey, EditorEventCue selectedExpression, TimelineHover hover,
                 Rectangle2D marquee, double width, double height) {

        /** Returns whether a row belongs to the selected target. */
        boolean isSelected(TimelineRow row) {
            return selection.group() == row.group() && row.selectionName().equals(selection.target());
        }

        /** Returns whether a keyframe is selected or being edited. */
        boolean isSelected(TimelineRow row, Keyframe key) {
            return key == primaryKey
                || keys.isSelected(KeyframeSelectionModel.ref(row.storageName(), row.property(), key))
                || keys.isSelected(KeyframeSelectionModel.ref(row.selectionName(), row.property(), key));
        }
    }

    private final GraphicsContext gc;
    private final Frame frame;
    private final AnimationProject project;
    private final TimelineScale scale;
    private final double width;
    private final double height;

    /**
     * Prepares a frame.
     *
     * @param gc context of the canvas
     * @param frame what to show
     */
    TimelinePainter(GraphicsContext gc, Frame frame) {
        this.gc = gc;
        this.frame = frame;
        this.project = frame.project();
        this.scale = frame.scale();
        this.width = frame.width();
        this.height = frame.height();
    }

    /** Draws the whole canvas, replacing what was there. */
    void paint() {
        gc.setFill(BG_COLOR);
        gc.fillRect(0, 0, width, height);
        drawTimeRuler();
        drawLoopRegion();
        for (TimelineRow row : frame.rows()) drawRow(row);
        drawEventCues();
        drawAudioCues();
        drawPlayhead();
        drawHoverGuide();
        drawSelectionMarquee();
    }

    /** Draws the background and name of a row, and then its keyframes. */
    private void drawRow(TimelineRow row) {
        if (row.isHeader()) drawHeader(row);
        else if (row.expression()) drawExpressions(row);
        else drawProperty(row);
    }

    private void drawHeader(TimelineRow row) {
        double y = row.y();
        gc.setFill(Color.web(frame.hover().isOver(row) ? "#24313a" : frame.isSelected(row) ? "#2a2a2a" : "#1a1a1a"));
        gc.fillRect(0, y, width, ROW_HEIGHT);
        gc.setFill(TEXT_COLOR);
        gc.setFont(Font.font(12));
        gc.fillText(row.displayLabel(), 8, y + 16);
        if (!row.group() && !row.runtimeCamera()) {
            Constraint constraint = project.getConstraint(row.selectionName());
            if (constraint != null) drawConstraintIndicator(y, constraint);
            if (project.isOrbitPivotAtRisk(row.selectionName())) drawOrbitRiskIndicator(y);
        }
        drawTrackGridLines(y);
    }

    private void drawExpressions(TimelineRow row) {
        Color color = eventCueColor("expression");
        drawLabel(row, Color.web(frame.hover().isOver(row) ? "#203028" : "#151515"),
            color.deriveColor(0, 1, 1, 0.62), color.deriveColor(0, 0.72, 1.08, 1));
        drawExpressionKeyframes(row);
    }

    private void drawProperty(TimelineRow row) {
        boolean selected = frame.isSelected(row) && row.property() == frame.selection().property();
        Color color = trackColorFor(row.property());
        drawLabel(row, Color.web(selected ? "#3a3a3a" : frame.hover().isOver(row) ? "#202832" : "#151515"),
            color.deriveColor(0, 1, 1, 0.5), color.deriveColor(0, 0.6, 1, 1));
        drawKeyframes(row);
    }

    /** Draws the background, the colored edge, the name and the grid of a row below a header. */
    private void drawLabel(TimelineRow row, Color background, Color edge, Color text) {
        double y = row.y();
        gc.setFill(background);
        gc.fillRect(0, y, width, ROW_HEIGHT);
        gc.setFill(edge);
        gc.fillRect(0, y, 3, ROW_HEIGHT);
        gc.setFill(text);
        gc.setFont(Font.font(10));
        gc.fillText("  └ " + row.displayLabel(), 12, y + 15);
        drawTrackGridLines(y);
    }

    /** Draws the ruler with its times. */
    private void drawTimeRuler() {
        gc.setFill(Color.web("#181818"));
        gc.fillRect(0, 0, LABEL_WIDTH, HEADER_HEIGHT);
        gc.setFill(Color.web("#1a1a1a"));
        gc.fillRect(LABEL_WIDTH, 0, Math.max(0.0, width - LABEL_WIDTH), HEADER_HEIGHT);

        double duration = project.getTotalDurationMs();
        double step = scale.gridStepMs();
        double minorStep = Math.max(10.0, step / 5.0);
        double viewStart = scale.firstVisibleMs();
        double viewEnd = scale.lastVisibleMs(width, duration);

        gc.setStroke(Color.web("#2f2f2f", 0.58));
        gc.setLineWidth(0.5);
        for (double t = Math.floor(viewStart / minorStep) * minorStep; t <= viewEnd; t += minorStep) {
            if (t < 0) continue;
            if (isMajorGridLine(t, step)) continue;
            double x = scale.xOf(t);
            if (x < LABEL_WIDTH || x > width) continue;
            gc.strokeLine(x, HEADER_HEIGHT - 3, x, HEADER_HEIGHT);
        }

        gc.setStroke(GRID_COLOR);
        gc.setLineWidth(1);
        gc.setFill(TEXT_COLOR);
        gc.setFont(Font.font(10));

        for (double t = Math.floor(viewStart / step) * step; t <= viewEnd; t += step) {
            if (t < 0) continue;
            double x = scale.xOf(t);
            if (x < LABEL_WIDTH || x > width) continue;

            gc.strokeLine(x, HEADER_HEIGHT - 7, x, HEADER_HEIGHT);

            String label = TimelineHover.formatTime(t);
            gc.fillText(label, x - 15, HEADER_HEIGHT - 10);
        }

        gc.setFill(Color.web("#a6a6a6"));
        gc.setFont(Font.font(10));
        gc.fillText("Timeline", 10, HEADER_HEIGHT - 10);
        gc.setStroke(Color.web("#333333"));
        gc.strokeLine(LABEL_WIDTH, 0, LABEL_WIDTH, HEADER_HEIGHT);
        gc.strokeLine(LABEL_WIDTH, HEADER_HEIGHT, width, HEADER_HEIGHT);
    }

    /** Draws the grid and the borders of a row. */
    private void drawTrackGridLines(double y) {
        double step = scale.gridStepMs();
        double duration = project.getTotalDurationMs();
        double viewStart = scale.firstVisibleMs();
        double viewEnd = scale.lastVisibleMs(width, duration);

        for (double x = 0; x < width; x += step) {
            gc.setStroke(Color.web("#333333", 0.3));
            gc.setLineWidth(1.0);
            gc.strokeLine(x, y, x, y + ROW_HEIGHT);
        }

        gc.setStroke(GRID_COLOR);
        gc.setLineWidth(0.5);
        for (double t = Math.floor(viewStart / step) * step; t <= viewEnd; t += step) {
            if (t < 0) continue;
            double x = scale.xOf(t);
            if (x >= LABEL_WIDTH && x <= width) {
                gc.strokeLine(x, y, x, y + ROW_HEIGHT);
            }
        }
        gc.setStroke(Color.web("#202020"));
        gc.strokeLine(0, y + ROW_HEIGHT - 0.5, width, y + ROW_HEIGHT - 0.5);
        gc.setStroke(Color.web("#333333"));
        gc.strokeLine(LABEL_WIDTH, y, LABEL_WIDTH, y + ROW_HEIGHT);
    }

    /** Draws the keyframes of a property as diamonds, on top of lines that connect them. */
    private void drawKeyframes(TimelineRow row) {
        if (row.track() == null) return;
        PropertyType property = row.property();
        List<Keyframe> keyframes = row.track().getKeyframes(property);
        double cy = row.centerY();
        drawKeyframeSegments(keyframes, property, cy);

        for (Keyframe kf : keyframes) {
            double x = scale.xOf(kf.getTimeMs());
            if (x < LABEL_WIDTH - 10 || x > width + 10) continue;

            boolean isSelected = frame.isSelected(row, kf);
            boolean isHovered = frame.hover().isOver(row, kf);
            gc.setFill(isSelected ? KEYFRAME_SELECTED_COLOR : trackColorFor(property));

            // Diamond shape
            double size = isSelected || isHovered ? 7 : 6;
            gc.fillPolygon(
                new double[]{x, x + size, x, x - size},
                new double[]{cy - size, cy, cy + size, cy},
                4
            );
            gc.setStroke(isSelected ? Color.web("#fff6df", 0.95) : Color.web("#050505", 0.72));
            gc.setLineWidth(isSelected ? 1.4 : 0.8);
            gc.strokePolygon(
                new double[]{x, x + size, x, x - size},
                new double[]{cy - size, cy, cy + size, cy},
                4
            );
            if (isHovered && !isSelected) {
                gc.setStroke(Color.web("#8bd2ff", 0.8));
                gc.setLineWidth(1.2);
                gc.strokeOval(x - 8.5, cy - 8.5, 17, 17);
            }
        }
    }

    /** Draws lines between keyframes, dashed where the value does not change smoothly. */
    private void drawKeyframeSegments(List<Keyframe> keyframes, PropertyType prop, double cy) {
        if (keyframes == null || keyframes.size() < 2) return;
        List<Keyframe> sorted = new ArrayList<>(keyframes);
        sorted.sort(Comparator.comparingDouble(Keyframe::getTimeMs));
        Color lineColor = trackColorFor(prop).deriveColor(0, 0.85, 0.95, 0.34);
        gc.setLineWidth(1.6);
        for (int i = 0; i < sorted.size() - 1; i++) {
            Keyframe left = sorted.get(i);
            Keyframe right = sorted.get(i + 1);
            double x1 = scale.xOf(left.getTimeMs());
            double x2 = scale.xOf(right.getTimeMs());
            if (x2 < LABEL_WIDTH || x1 > width) continue;
            gc.setStroke(lineColor);
            if (left.getInterpolation() != null && !"TWEEN".equals(left.getInterpolation().name())) {
                gc.setLineDashes(5, 4);
            }
            gc.strokeLine(Math.max(LABEL_WIDTH, x1), cy, Math.min(width, x2), cy);
            gc.setLineDashes((double[]) null);
        }
    }

    /** Draws the changes of expression as larger diamonds with the name of the new expression. */
    private void drawExpressionKeyframes(TimelineRow row) {
        double cy = row.centerY();
        Color color = eventCueColor("expression");
        for (EditorEventCue cue : new TimelineRows(project).expressionCues(row.selectionName())) {
            double x = scale.xOf(cue.getTimeMs());
            if (x < LABEL_WIDTH - 10 || x > width + 10) continue;
            boolean selected = cue == frame.selectedExpression();
            double radius = selected ? 8.0 : 6.0;
            if (selected) {
                gc.setFill(Color.web("#f0b673", 0.20));
                gc.fillOval(x - 11, cy - 11, 22, 22);
            }
            gc.setFill(selected ? KEYFRAME_SELECTED_COLOR : color);
            gc.fillPolygon(
                new double[] {x, x + radius, x, x - radius},
                new double[] {cy - radius, cy, cy + radius, cy},
                4);
            gc.setStroke(selected ? Color.web("#ffe3ad") : Color.web("#07110a", 0.82));
            gc.setLineWidth(selected ? 1.4 : 0.9);
            gc.strokePolygon(
                new double[] {x, x + radius, x, x - radius},
                new double[] {cy - radius, cy, cy + radius, cy},
                4);
            String value = cue.getPayloadValue("value");
            if (value.isBlank()) value = cue.getPayloadValue("expression");
            if (!value.isBlank()) {
                gc.setFill((selected ? KEYFRAME_SELECTED_COLOR : color).deriveColor(0, 0.7, 1.08, 0.9));
                gc.setFont(Font.font(9));
                gc.fillText(value, x + 9, cy + 3);
            }
        }
    }

    /** Draws a symbol at the right edge for what the entity is attached to. */
    private void drawConstraintIndicator(double y, Constraint constraint) {
        // Draw a small icon/indicator on the right side of the track header
        double iconSize = 12;
        double iconX = width - iconSize - 8;
        double iconY = y + (ROW_HEIGHT - iconSize) / 2;

        if (constraint.getType() == Constraint.Type.PARENT_CHILD) {
            // Draw parent-child icon (chain link style)
            gc.setStroke(Color.web("#ffaa00", 0.8));
            gc.setLineWidth(2.0);
            gc.strokeOval(iconX, iconY, iconSize, iconSize);
            gc.setFill(Color.web("#ffaa00", 0.8));
            gc.fillOval(iconX + 3, iconY + 3, 3, 3);
            gc.fillOval(iconX + 6, iconY + 6, 3, 3);
        } else if (constraint.getType() == Constraint.Type.LOOK_AT) {
            // Draw look-at icon (eye style)
            gc.setStroke(Color.web("#00aaff", 0.8));
            gc.setLineWidth(2.0);
            gc.strokeOval(iconX, iconY, iconSize, iconSize);
            gc.setFill(Color.web("#00aaff", 0.8));
            gc.fillOval(iconX + 4, iconY + 4, 4, 4);
        }
    }

    /** Draws a warning that the entity rotates about a pivot that could not be determined. */
    private void drawOrbitRiskIndicator(double y) {
        double iconSize = ORBIT_RISK_ICON_SIZE;
        double iconX = TimelinePanel.orbitRiskIndicatorX(width);
        double iconY = y + (ROW_HEIGHT - iconSize) / 2;

        gc.setFill(Color.web("#ffb020", 0.92));
        gc.fillPolygon(
            new double[]{iconX + iconSize / 2.0, iconX + iconSize, iconX},
            new double[]{iconY, iconY + iconSize, iconY + iconSize},
            3);
        gc.setStroke(Color.web("#3a2400", 0.85));
        gc.setLineWidth(1.0);
        gc.strokePolygon(
            new double[]{iconX + iconSize / 2.0, iconX + iconSize, iconX},
            new double[]{iconY, iconY + iconSize, iconY + iconSize},
            3);
        gc.setFill(Color.web("#3a2400", 0.9));
        gc.fillRect(iconX + iconSize / 2.0 - 0.75, iconY + iconSize * 0.38, 1.5, iconSize * 0.32);
        gc.fillOval(iconX + iconSize / 2.0 - 1.0, iconY + iconSize * 0.78, 2.0, 2.0);
    }

    /** Shades the part that repeats. */
    private void drawLoopRegion() {
        if (!project.hasLoopRegion()) return;

        double x1 = scale.xOf(project.getLoopStartMs());
        double x2 = scale.xOf(project.getLoopEndMs());

        x1 = Math.max(LABEL_WIDTH, x1);
        x2 = Math.min(width, x2);
        if (x2 <= x1) return;

        gc.setFill(Color.web("#58d68d", 0.08));
        gc.fillRect(x1, HEADER_HEIGHT, x2 - x1, height - HEADER_HEIGHT);

        gc.setStroke(Color.web("#58d68d", 0.5));
        gc.setLineWidth(1.5);
        gc.setLineDashes(6, 4);
        gc.strokeLine(x1, HEADER_HEIGHT, x1, height);
        gc.strokeLine(x2, HEADER_HEIGHT, x2, height);
        gc.setLineDashes((double[]) null);

        gc.setFill(Color.web("#58d68d", 0.7));
        gc.setFont(Font.font(9));
        gc.fillText("LOOP", x1 + 4, HEADER_HEIGHT + 10);
    }

    /** Draws sounds and music near the lower edge. */
    private void drawAudioCues() {
        List<AudioCue> cues = project.getAudioCues();
        if (cues.isEmpty()) return;

        double cueY = height - 20;
        gc.setFont(Font.font(9));

        for (AudioCue cue : cues) {
            double x = scale.xOf(cue.getTimeMs());
            if (x < LABEL_WIDTH - 10 || x > width + 10) continue;

            gc.setFill(Color.web("#f0b673", 0.8));
            gc.fillOval(x - 4, cueY - 4, 8, 8);

            gc.setStroke(Color.web("#f0b673", 0.4));
            gc.setLineWidth(1);
            gc.strokeLine(x, HEADER_HEIGHT, x, cueY - 4);

            gc.setFill(Color.web("#f0b673", 0.7));
            String label = cue.getChannel().substring(0, 1).toUpperCase(Locale.ROOT);
            gc.fillText(label, x - 3, cueY + 12);

            // Pseudo-waveform visualization: draw a small decorative waveform block after each cue
            drawAudioWaveform(x, cueY, cue);
        }
    }

    /** Draws a pattern that hints at a sound. It does not show its real volume. */
    private void drawAudioWaveform(double startX, double baseY, AudioCue cue) {
        // Draw a decorative waveform representation (visual indicator, not actual audio decode)
        double waveWidth = 60 * scale.pixelsPerMs(); // ~60ms visual width
        gc.setStroke(Color.web("#f0b673", 0.25));
        gc.setLineWidth(1);
        int bars = (int) Math.max(4, Math.min(20, waveWidth / 3));
        double barW = waveWidth / bars;
        for (int i = 0; i < bars; i++) {
            double bx = startX + 6 + i * barW;
            double amp = 2 + 6 * Math.abs(Math.sin(i * 0.8 + cue.getTimeMs() * 0.01));
            amp *= cue.getVolume();
            gc.strokeLine(bx, baseY - amp, bx, baseY + amp);
        }
    }

    /** Draws cues near the lower edge, except for expressions that have a row. */
    private void drawEventCues() {
        List<EditorEventCue> cues = project.getEditorEventCues();
        if (cues.isEmpty()) return;

        double cueY = height - 42;
        gc.setFont(Font.font(10));

        for (EditorEventCue cue : cues) {
            if (cue == null || cue.getType() == null || cue.getType().isBlank()) continue;
            if (TimelineRows.showsExpression(frame.rows(), cue)) continue;
            double x = scale.xOf(cue.getTimeMs());
            if (x < LABEL_WIDTH - 10 || x > width + 10) continue;

            Color markerColor = eventCueColor(cue.getType());
            String label = cue.getTimelineLabel();
            double labelWidth = eventCueLabelWidth(label);

            gc.setFill(Color.web("#0d1117", 0.82));
            gc.fillRoundRect(x + 7, cueY - 9, labelWidth, 18, 5, 5);
            gc.setStroke(markerColor.deriveColor(0, 1.0, 0.9, 0.62));
            gc.setLineWidth(1);
            gc.strokeRoundRect(x + 7, cueY - 9, labelWidth, 18, 5, 5);

            gc.setFill(markerColor);
            gc.fillRect(x - 5, cueY - 5, 10, 10);

            gc.setStroke(markerColor.deriveColor(0, 1.0, 0.9, 0.35));
            gc.setLineWidth(1);
            gc.strokeLine(x, HEADER_HEIGHT, x, cueY - 6);

            gc.setFill(markerColor.deriveColor(0, 1.0, 1.15, 0.95));
            gc.fillText(label, x + 13, cueY + 4);
        }
    }

    /** Draws the current time as a line with a handle and a label. */
    private void drawPlayhead() {
        double x = scale.xOf(project.getPlayheadMs());
        if (x < LABEL_WIDTH || x > width) return;

        gc.setStroke(PLAYHEAD_COLOR);
        gc.setLineWidth(2);
        gc.strokeLine(x, 0, x, height);

        // Playhead handle
        gc.setFill(PLAYHEAD_COLOR);
        double[] xPoints = {x - 8, x + 8, x};
        double[] yPoints = {0, 0, 12};
        gc.fillPolygon(xPoints, yPoints, 3);

        String label = TimelineHover.formatTime(project.getPlayheadMs());
        double badgeWidth = Math.max(48.0, label.length() * 6.4 + 16.0);
        double badgeX = Scalars.clampPreferMin(x - badgeWidth / 2.0, LABEL_WIDTH + 4.0, width - badgeWidth - 4.0);
        gc.setFill(Color.web("#2d141d", 0.94));
        gc.fillRoundRect(badgeX, 4, badgeWidth, 18, 6, 6);
        gc.setStroke(Color.web("#f38ba8", 0.55));
        gc.setLineWidth(1);
        gc.strokeRoundRect(badgeX + 0.5, 4.5, badgeWidth - 1.0, 17.0, 6, 6);
        gc.setFill(Color.web("#ffdce6"));
        gc.setFont(Font.font(10));
        gc.fillText(label, badgeX + 8, 17);
    }

    /** Draws a line at the mouse and a box with the description of what is there. */
    private void drawHoverGuide() {
        TimelineHover hover = frame.hover();
        if (!hover.isActive() || hover.x() < LABEL_WIDTH || hover.y() < HEADER_HEIGHT) return;
        double x = scale.xOf(hover.timeMs());
        if (x >= LABEL_WIDTH && x <= width) {
            gc.setStroke(Color.web("#8bd2ff", 0.30));
            gc.setLineWidth(1);
            gc.setLineDashes(3, 4);
            gc.strokeLine(x, HEADER_HEIGHT, x, height);
            gc.setLineDashes((double[]) null);
        }

        String text = abbreviate(hover.text(), Math.max(18, (int) ((width - 28.0) / 6.2)));
        double boxWidth = Math.min(width - 16.0, Math.max(92.0, text.length() * 6.2 + 18.0));
        double boxHeight = 22.0;
        double boxX = Scalars.clampPreferMin(hover.x() + 12.0, LABEL_WIDTH + 6.0, width - boxWidth - 8.0);
        double boxY = hover.y() + 14.0;
        if (boxY + boxHeight > height - 8.0) {
            boxY = hover.y() - boxHeight - 10.0;
        }
        boxY = Scalars.clampPreferMin(boxY, HEADER_HEIGHT + 4.0, Math.max(HEADER_HEIGHT + 4.0, height - boxHeight - 6.0));

        gc.setFill(Color.web("#111820", 0.94));
        gc.fillRoundRect(boxX, boxY, boxWidth, boxHeight, 6, 6);
        gc.setStroke(Color.web("#8bd2ff", 0.45));
        gc.setLineWidth(1);
        gc.strokeRoundRect(boxX + 0.5, boxY + 0.5, boxWidth - 1.0, boxHeight - 1.0, 6, 6);
        gc.setFill(Color.web("#dceeff"));
        gc.setFont(Font.font(10));
        gc.fillText(text, boxX + 9, boxY + 15);
    }

    /** Draws the rectangle that selects keyframes. */
    private void drawSelectionMarquee() {
        Rectangle2D marquee = frame.marquee();
        if (marquee == null) return;
        double x = marquee.getMinX();
        double y = marquee.getMinY();
        double w = marquee.getWidth();
        double h = marquee.getHeight();
        if (w < 1 || h < 1) return;
        gc.setFill(Color.web("#4da3ff", 0.12));
        gc.fillRect(x, y, w, h);
        gc.setStroke(Color.web("#4da3ff", 0.75));
        gc.setLineWidth(1.0);
        gc.setLineDashes(5, 4);
        gc.strokeRect(x + 0.5, y + 0.5, Math.max(0.0, w - 1.0), Math.max(0.0, h - 1.0));
        gc.setLineDashes((double[]) null);
    }

    /** Returns the color of a property in the timeline and the graph. */
    static Color trackColorFor(PropertyType prop) {
        return switch (prop) {
            case X, Y -> Color.web("#4da3ff");
            case Z -> Color.web("#8bc4ff");
            case PIVOT_X, PIVOT_Y -> Color.web("#f7d07a");
            case ROTATION -> Color.web("#c77dff");
            case SCALE_X, SCALE_Y, MIRROR_X -> Color.web("#58d68d");
            case ALPHA -> Color.web("#f38ba8");
            case VISIBILITY -> Color.web("#f5e663");
            case MATRIX_MXX, MATRIX_MXY, MATRIX_MYX, MATRIX_MYY, MATRIX_TX, MATRIX_TY -> Color.web("#7ec8e3");
            case BLUR -> Color.web("#9aa7ff");
            case BRIGHTNESS -> Color.web("#ffd166");
            case CAMERA_X, CAMERA_Y, CAMERA_ZOOM,
                CAMERA_DOF_FOCUS, CAMERA_DOF_STRENGTH, CAMERA_DOF_MAX_BLUR -> Color.web("#ff8c42");
        };
    }

    /** Returns the color for a type of cue. */
    private static Color eventCueColor(String type) {
        if (type == null) return Color.web("#76d7ea", 0.9);
        return switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "expression" -> Color.web("#7bd88f", 0.92);
            case "show" -> Color.web("#76d7ea", 0.92);
            case "hide" -> Color.web("#ff7b8a", 0.92);
            case "replace" -> Color.web("#f0b673", 0.92);
            case "scene" -> Color.web("#b892ff", 0.92);
            case "dialogue_marker" -> Color.web("#f5c542", 0.94);
            default -> Color.web("#8fa3b8", 0.88);
        };
    }

    /** Returns whether a time is on a grid line with a label. */
    private static boolean isMajorGridLine(double timeMs, double stepMs) {
        if (stepMs <= 0.0) return false;
        double nearest = Math.rint(timeMs / stepMs);
        return Math.abs(timeMs - nearest * stepMs) < 0.0001;
    }

    /** Shortens a text and marks that with three dots. */
    private static String abbreviate(String value, int maxChars) {
        if (value == null) return "";
        if (maxChars <= 3) return value.length() <= maxChars ? value : value.substring(0, Math.max(0, maxChars));
        return value.length() <= maxChars ? value : value.substring(0, maxChars - 3) + "...";
    }

    /** Returns the width of the label beside a cue in pixels. The panel needs it to find the cue under the mouse. */
    static double eventCueLabelWidth(String label) {
        String text = label == null ? "" : label;
        return Math.max(34.0, Math.min(178.0, text.length() * 5.8 + 12.0));
    }
}
