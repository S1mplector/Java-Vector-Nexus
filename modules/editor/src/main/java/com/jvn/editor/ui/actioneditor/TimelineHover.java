package com.jvn.editor.ui.actioneditor;

import java.util.Locale;
import java.util.Objects;

/**
 * What is under the mouse in the timeline, and the text that describes it.
 *
 * @param x position of the mouse on the canvas; NaN if it isn't over the timeline
 * @param y position of the mouse on the canvas
 * @param timeMs time at the mouse in milliseconds; NaN if it isn't over the timeline
 * @param row row under the mouse, or {@code null}
 * @param keyframe keyframe under the mouse, or {@code null}
 * @param text description for the user
 */
record TimelineHover(double x, double y, double timeMs, TimelineRow row, Keyframe keyframe, String text) {
    /** The mouse isn't over the timeline. */
    static final TimelineHover NONE = new TimelineHover(Double.NaN, Double.NaN, Double.NaN, null, null, "");

    /** Describes a row, or only the time if {@code row} is {@code null}. */
    static TimelineHover overRow(double x, double y, double timeMs, TimelineRow row) {
        String time = formatTime(timeMs);
        String text;
        if (row == null) text = "Time " + time;
        else if (row.expression()) text = row.selectionName() + " / Expression  " + time;
        else if (row.isHeader()) text = row.displayLabel() + "  " + time;
        else text = describe(row) + "  " + time;
        return new TimelineHover(x, y, timeMs, row, null, text);
    }

    /** Describes a keyframe with its time, value, interpolation and easing. */
    static TimelineHover overKeyframe(double x, double y, double timeMs, TimelineRow row, Keyframe keyframe) {
        return new TimelineHover(x, y, timeMs, row, keyframe, describe(row)
            + "  " + formatTime(keyframe.getTimeMs())
            + "  value " + formatValue(keyframe.getValue())
            + "  " + keyframe.getInterpolation().name().toLowerCase(Locale.ROOT)
            + " " + keyframe.getEasingSpec().toDslString());
    }

    /** Describes a change of expression. */
    static TimelineHover overExpression(double x, double y, double timeMs, TimelineRow row, EditorEventCue cue) {
        String expression = cue.getPayloadValue("value");
        if (expression.isBlank()) expression = cue.getPayloadValue("expression");
        String target = cue.getPayloadValue("target");
        if (target.isBlank()) target = row.selectionName();
        return new TimelineHover(x, y, timeMs, row, null, target + " / Expression"
            + (expression.isBlank() ? "" : "  " + expression)
            + "  " + formatTime(cue.getTimeMs())
            + "  drag to retime");
    }

    /** Returns whether the mouse is over the timeline. */
    boolean isActive() {
        return Double.isFinite(timeMs);
    }

    /** Returns whether the mouse is over a row. Rows are compared by what they show, as they are created for each frame. */
    boolean isOver(TimelineRow other) {
        return isActive() && row != null
            && Objects.equals(row.storageName(), other.storageName())
            && row.property() == other.property()
            && row.expression() == other.expression()
            && row.group() == other.group();
    }

    /** Returns whether the mouse is over a keyframe in a row. */
    boolean isOver(TimelineRow other, Keyframe key) {
        return keyframe == key && isOver(other);
    }

    /** Writes a time in seconds with one decimal, or in milliseconds below one second. */
    static String formatTime(double ms) {
        return ms >= 1000 ? String.format(Locale.ROOT, "%.1fs", ms / 1000) : String.format(Locale.ROOT, "%.0fms", ms);
    }

    private static String describe(TimelineRow row) {
        String target = row.runtimeCamera() ? "Runtime Camera" : row.selectionName();
        if (target == null || target.isBlank()) target = row.displayLabel();
        return target + " / " + row.property().getDisplayName();
    }

    /** Writes a value with up to two decimals. */
    private static String formatValue(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        if (text.endsWith(".00")) return text.substring(0, text.length() - 3);
        return text.endsWith("0") ? text.substring(0, text.length() - 1) : text;
    }
}
