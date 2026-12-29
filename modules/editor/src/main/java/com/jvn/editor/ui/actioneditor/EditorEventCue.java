package com.jvn.editor.ui.actioneditor;

import com.jvn.core.text.TextValues;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Something that happens at a time of a Puppeteer animation without being a keyframe, such as a change of
 * expression. On export it becomes a {@link com.jvn.core.animation.TimelineData.EventCue}.
 *
 * <p>The type says what happens and the payload holds its details by name. {@code expression}, {@code show},
 * {@code hide}, {@code replace} and {@code scene} have a notation of their own in timeline code, with the
 * {@code target} in the payload as the entity; {@code dialogue_marker} marks a line of dialogue and
 * {@code script_call} calls the script. Any other text is allowed as well. Case doesn't matter in types.
 *
 * <p>Cues are ordered by time only.
 */
public class EditorEventCue implements Comparable<EditorEventCue> {
    private double timeMs;
    private String type;
    private final Map<String, String> payload;

    /**
     * Creates a cue.
     *
     * @param timeMs time in milliseconds; negative times become 0
     * @param type what happens; trimmed, and {@code null} becomes an empty text
     * @param payload details by name, which are copied; {@code null} for none
     */
    public EditorEventCue(double timeMs, String type, Map<String, String> payload) {
        this.timeMs = Math.max(0, timeMs);
        this.type = type != null ? type.trim() : "";
        this.payload = payload != null ? new LinkedHashMap<>(payload) : new LinkedHashMap<>();
    }

    /** Returns the time in milliseconds. */
    public double getTimeMs() { return timeMs; }
    /** Sets the time in milliseconds. Negative times become 0. */
    public void setTimeMs(double timeMs) { this.timeMs = Math.max(0, timeMs); }

    /** Returns what happens, in the case in which it was given. Never {@code null}. */
    public String getType() { return type; }
    /** Sets what happens. The text is trimmed, and {@code null} becomes an empty text. */
    public void setType(String type) { this.type = type != null ? type.trim() : ""; }

    /**
     * Returns the details by name. This is the cue's own map, so changes to it change the cue; use
     * {@link #getPayloadView} for reading.
     */
    public Map<String, String> getPayload() { return payload; }
    /** Returns one detail, or an empty text if it is missing. */
    public String getPayloadValue(String key) { return payload.getOrDefault(key, ""); }
    /** Sets or replaces one detail. */
    public void setPayloadValue(String key, String value) { payload.put(key, value); }

    /** Returns an unmodifiable view of the details. */
    public Map<String, String> getPayloadView() {
        return Collections.unmodifiableMap(payload);
    }

    /** Returns an independent copy. */
    public EditorEventCue copy() {
        return new EditorEventCue(timeMs, type, new LinkedHashMap<>(payload));
    }

    /**
     * Returns a line for lists of cues, with the time, the type and the most important details. An expression
     * also says whether it brings its own image layers or path.
     */
    public String getDisplayLabel() {
        String normalizedType = normalizedType();
        String typeLabel = normalizedType.isBlank() ? "event" : normalizedType;
        if ("expression".equals(normalizedType)) {
            String target = firstPayload("target");
            String value = firstPayload("value", "expression");
            String suffix = payload.containsKey("layers")
                ? " [layers]"
                : (payload.containsKey("path") ? " [path]" : "");
            return String.format(Locale.ROOT,
                "%.0fms  expression  %s -> %s%s",
                timeMs,
                blankFallback(target, "?"),
                blankFallback(value, "?"),
                suffix);
        }
        if ("dialogue_marker".equals(normalizedType)) {
            return String.format(Locale.ROOT, "%.0fms  dialogue  %s", timeMs, dialogueMarkerLabel());
        }
        String target = firstPayload("target");
        String value = firstPayload("value", "expression", "id", "name");
        String suffix = "";
        if (!target.isBlank()) {
            suffix = "  -> " + target;
            if (!value.isBlank()) {
                suffix += " / " + value;
            }
        } else if (!value.isBlank()) {
            suffix = "  " + value;
        }
        return String.format(Locale.ROOT, "%.0fms  %s%s", timeMs, typeLabel, suffix);
    }

    /**
     * Returns a short text for the marker on the timeline, cut to at most 34 characters for expressions and
     * dialogue and 24 for others. A star marks an expression with its own image layers.
     */
    public String getTimelineLabel() {
        String normalizedType = normalizedType();
        if ("expression".equals(normalizedType)) {
            String target = firstPayload("target");
            String value = firstPayload("value", "expression");
            String layerBadge = payload.containsKey("layers") ? "*" : "";
            return shorten("EXP " + blankFallback(target, "?") + ":" + blankFallback(value, "?") + layerBadge, 34);
        }
        if ("dialogue_marker".equals(normalizedType)) {
            return shorten(dialogueMarkerLabel(), 34);
        }
        String target = firstPayload("target");
        String base = switch (normalizedType) {
            case "show" -> "SHOW";
            case "hide" -> "HIDE";
            case "replace" -> "REPL";
            case "scene" -> "SCENE";
            case "script_call" -> "CALL";
            default -> normalizedType.isBlank() ? "EVT" : normalizedType.toUpperCase(Locale.ROOT);
        };
        return shorten(target.isBlank() ? base : base + " " + target, 24);
    }

    /**
     * Returns the timeline code for this cue, as a preview for the dialogs. Events with a notation of their own
     * use it if they have a target ({@code scene} also works without one); all others are written as an
     * {@code event} block. Blank details are left out.
     */
    public String getDslPreview() {
        String normalizedType = normalizedType();
        String target = firstPayload("target");
        boolean directAction = isDirectDslAction(normalizedType)
            && ("scene".equals(normalizedType) || !target.isBlank());
        String action = directAction ? normalizedType : "event";
        StringBuilder sb = new StringBuilder();
        sb.append(action);
        if (directAction && !target.isBlank()) {
            sb.append(" \"").append(escapeDsl(target)).append("\"");
        } else if (!directAction) {
            sb.append(" \"").append(escapeDsl(type)).append("\"");
        }
        sb.append(" {\n");

        LinkedHashMap<String, String> remaining = new LinkedHashMap<>(payload);
        remaining.remove("target");
        if ("expression".equals(normalizedType)) {
            String value = TextValues.firstNonBlankTrimmed(remaining.remove("value"), remaining.remove("expression"));
            appendDslLine(sb, "value", value);
        }
        for (Map.Entry<String, String> entry : remaining.entrySet()) {
            appendDslLine(sb, entry.getKey(), entry.getValue());
        }
        sb.append("}");
        return sb.toString();
    }

    /** Returns the speaker and the text of a dialogue marker as far as they are known, or "CUE". */
    private String dialogueMarkerLabel() {
        String speaker = firstPayload("speaker");
        String text = firstPayload("text");
        if (!speaker.isBlank() && !text.isBlank()) return speaker + ": " + text;
        if (!speaker.isBlank()) return speaker;
        if (!text.isBlank()) return text;
        return "CUE";
    }

    @Override
    public int compareTo(EditorEventCue other) {
        return Double.compare(this.timeMs, other.timeMs);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "EditorEventCue[t=%.0fms, %s, %s]", timeMs, type, payload);
    }

    /** Returns the type in lowercase, for comparisons. */
    private String normalizedType() {
        return type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns whether timeline code has a notation of its own for a type.
     *
     * @param normalizedType type in lowercase
     */
    private static boolean isDirectDslAction(String normalizedType) {
        return switch (normalizedType) {
            case "expression", "show", "hide", "replace", "scene" -> true;
            default -> false;
        };
    }

    /** Returns the first of several details that isn't blank, trimmed, or an empty text. */
    private String firstPayload(String... keys) {
        if (keys == null) return "";
        for (String key : keys) {
            if (key == null) continue;
            String value = payload.get(key);
            if (value != null && !value.isBlank()) return value.trim();
        }
        return "";
    }

    /** Returns the text, or the fallback if it is blank. */
    private static String blankFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Cuts a text to a number of characters, the last three of which are then dots. */
    private static String shorten(String text, int maxChars) {
        if (text == null) return "";
        String normalized = text.trim();
        if (normalized.length() <= maxChars) return normalized;
        return normalized.substring(0, Math.max(1, maxChars - 3)) + "...";
    }

    /** Adds a {@code key: "value"} line to a block of code. Nothing is added if either is blank. */
    private static void appendDslLine(StringBuilder sb, String key, String value) {
        if (key == null || key.isBlank() || value == null || value.isBlank()) return;
        sb.append("  ")
            .append(key.trim())
            .append(": \"")
            .append(escapeDsl(value.trim()))
            .append("\"\n");
    }

    /** Escapes backslashes and quotes for a quoted text in timeline code. */
    private static String escapeDsl(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
