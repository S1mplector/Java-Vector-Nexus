package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * The text form of lists of docked panels in the workspace preferences, see {@link PuppeteerWorkspacePrefs}.
 * There are two kinds: plain lists of ids separated by commas, and the panels of one dock slot separated by
 * {@code |}. Only a slot tells an empty list from a missing value.
 */
final class DockLayoutFormat {
    private DockLayoutFormat() {}

    /**
     * Saved for a dock slot without panels. It differs from a missing value, which means that the slot was
     * never saved.
     */
    static final String EMPTY_DOCK_VALUE = "-";

    /** Separates the panels of a dock slot. An id must not contain it. */
    static final String DOCK_SLOT_ITEM_DELIMITER = "|";

    /**
     * Reads ids separated by commas, without blanks and repeats. The order is kept, and {@code null} gives an
     * empty list.
     */
    static List<String> parseDockIdList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<String> ids = new ArrayList<>();
        for (String part : raw.split(",")) {
            String id = part.trim();
            if (!id.isEmpty() && !ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Writes ids separated by commas, without blanks and repeats. {@code null} gives an empty text. */
    static String formatDockIdList(Iterable<String> ids) {
        if (ids == null) return "";
        List<String> cleaned = new ArrayList<>();
        for (String id : ids) {
            if (id != null && !id.isBlank() && !cleaned.contains(id.trim())) {
                cleaned.add(id.trim());
            }
        }
        return String.join(",", cleaned);
    }

    /**
     * Reads the panels of one dock slot, without blanks and repeats. A slot that was saved empty gives an empty
     * list, just like a missing value.
     */
    static List<String> parseDockSlotItemList(String raw) {
        if (raw == null || raw.isBlank() || EMPTY_DOCK_VALUE.equals(raw.trim())) return List.of();
        List<String> ids = new ArrayList<>();
        for (String part : raw.split("\\|")) {
            String id = part.trim();
            if (!id.isEmpty() && !EMPTY_DOCK_VALUE.equals(id) && !ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Writes the panels of one dock slot without repeats, or {@link #EMPTY_DOCK_VALUE} if it has none. */
    static String formatDockSlotItemList(List<String> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) return EMPTY_DOCK_VALUE;
        return String.join(DOCK_SLOT_ITEM_DELIMITER, new LinkedHashSet<>(itemIds));
    }
}
