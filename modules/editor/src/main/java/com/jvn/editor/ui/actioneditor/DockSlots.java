package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.scene.control.SplitPane;
import javafx.scene.input.TransferMode;
import org.jspecify.annotations.Nullable;

/**
 * All containers for panels of a Puppeteer window, and the split panes ("groups") in which they appear.
 *
 * <p>There are two kinds of slots. Each panel has a <i>fixed</i> one with its own id, which is remembered even while
 * it is empty and not shown. <i>Dynamic</i> ones are made when the user moves a panel to a new container; they are
 * forgotten as soon as they are empty, and are saved as a list of their own.
 *
 * <p>An item must be in only one slot, so add items with {@link #add} and not directly to a slot.
 */
final class DockSlots {
    /** Start of the ids of dynamic slots, followed by a number. */
    private static final String DYNAMIC_ID_PREFIX = "custom-dock-";

    /** What the user can do with slots, and with the split panes around them. */
    interface Actions extends DockSlot.Actions {
        /**
         * Moves what was dropped next to the slots into a new slot.
         *
         * @param drag what was dropped
         * @param group the split pane on which it was dropped
         * @return whether anything was moved
         */
        boolean dropIntoNewSlot(DockDrag drag, SplitPane group);
    }

    private final Actions actions;
    private final Map<String, DockSlot> slots = new LinkedHashMap<>();
    private final Map<String, SplitPane> groups = new LinkedHashMap<>();
    private final Set<String> dynamicIds = new HashSet<>();
    private int nextDynamicNumber = 1;

    /** @param actions carries out what the user does with the slots */
    DockSlots(Actions actions) {
        this.actions = actions;
    }

    /**
     * Makes a split pane available for slots and lets the user drop panels on it. Its dividers and anything else in
     * it are left alone. It is hidden while it is empty, see {@link DockSlot#setHome}.
     *
     * @param id names the split pane in the workspace preferences
     * @param group the split pane
     */
    void addGroup(String id, SplitPane group) {
        groups.put(id, group);
        group.setOnDragOver(event -> {
            DockDrag drag = DockDrag.from(event.getDragboard());
            if (drag == null || !actions.accepts(drag)) return;
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
        });
        group.setOnDragDropped(event -> {
            DockDrag drag = DockDrag.from(event.getDragboard());
            event.setDropCompleted(drag != null && actions.dropIntoNewSlot(drag, group));
            actions.dragEnded();
            event.consume();
        });
    }

    /**
     * Returns the split pane with this id.
     *
     * @throws IllegalArgumentException if {@link #addGroup} wasn't called with it
     */
    SplitPane group(String id) {
        SplitPane group = groups.get(id);
        if (group == null) throw new IllegalArgumentException("No split pane for panels is named " + id);
        return group;
    }

    /** Creates the fixed slot of a panel at the end of a split pane and puts the panel into it. */
    void createFixed(DockItem item, SplitPane group) {
        DockSlot slot = new DockSlot(item.id(), actions, removed -> {});
        slots.put(slot.id(), slot);
        slot.setHome(group, group.getItems().size());
        slot.add(item);
    }

    /** Creates a dynamic slot with a new id at the end of a split pane and puts an item into it. */
    void createDynamic(DockItem item, SplitPane group) {
        add(item, createDynamic(DYNAMIC_ID_PREFIX + nextDynamicNumber++, group));
    }

    private DockSlot createDynamic(String id, SplitPane group) {
        DockSlot slot = new DockSlot(id, actions, removed -> {
            slots.remove(id);
            dynamicIds.remove(id);
        });
        slots.put(id, slot);
        dynamicIds.add(id);
        slot.setHome(group, group.getItems().size());
        return slot;
    }

    /** Returns the slot with this id, or {@code null}. */
    @Nullable DockSlot get(String id) {
        return slots.get(id);
    }

    /** Returns a copy of all slots, including empty ones, in the order they were created. */
    List<DockSlot> all() {
        return List.copyOf(slots.values());
    }

    /** Returns the slot that an item is in, whether it is shown there or only has a tab, or {@code null}. */
    @Nullable DockSlot containing(DockItem item) {
        for (DockSlot slot : slots.values()) {
            if (slot.contains(item)) return slot;
        }
        return null;
    }

    /** Shows an item in a slot, after taking it out of the one it is in now. */
    void add(DockItem item, DockSlot slot) {
        DockSlot previous = containing(item);
        if (previous != null && previous != slot) previous.remove(item);
        slot.add(item);
    }

    /** Takes an item out of its slot and hides it. Returns whether it was in one. */
    boolean remove(DockItem item) {
        DockSlot slot = containing(item);
        if (slot == null) return false;
        slot.remove(item);
        return true;
    }

    /** Writes the items of every slot and the list of dynamic slots. */
    void save(PuppeteerWorkspacePrefs prefs) {
        List<String> dynamic = new ArrayList<>();
        for (DockSlot slot : slots.values()) {
            prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_SLOT_PREFIX + slot.id(),
                DockLayoutFormat.formatDockSlotItemList(slot.items().stream().map(DockItem::id).toList()));
            if (dynamicIds.contains(slot.id()) && !slot.isEmpty()) {
                groups.forEach((groupId, group) -> {
                    if (group == slot.group()) dynamic.add(slot.id() + "@" + groupId);
                });
            }
        }
        prefs.setString(PuppeteerWorkspacePrefs.KEY_DOCK_DYNAMIC_SLOTS, String.join(",", dynamic));
    }

    /**
     * Creates the dynamic slots that are in the preferences and don't exist yet. They are still empty, so each needs
     * an item, or a call of {@link DockSlot#setItems} without any, which makes it go away again. Entries that can't be
     * read or name an unknown split pane are skipped. New slots get higher numbers than these.
     */
    void restoreDynamic(PuppeteerWorkspacePrefs prefs) {
        String saved = prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_DYNAMIC_SLOTS).orElse("");
        for (String entry : saved.split(",")) {
            String[] parts = entry.trim().split("@", 2);
            if (parts.length != 2) continue;
            String id = parts[0].trim();
            SplitPane group = groups.get(parts[1].trim());
            if (id.isEmpty() || group == null || slots.containsKey(id)) continue;
            createDynamic(id, group);
            reserveNumberOf(id);
        }
    }

    /** Makes sure that no new slot gets the number at the end of this id. */
    private void reserveNumberOf(String id) {
        try {
            int number = Integer.parseInt(id.substring(id.lastIndexOf('-') + 1));
            nextDynamicNumber = Math.max(nextDynamicNumber, number + 1);
        } catch (NumberFormatException ignored) {
            // reason: the id was edited by hand and has no number, so no new one can be the same
        }
    }

    /** Returns whether the preferences say anything about a slot that exists now. */
    boolean hasSaved(PuppeteerWorkspacePrefs prefs) {
        return slots.keySet().stream()
            .anyMatch(id -> prefs.getString(PuppeteerWorkspacePrefs.KEY_DOCK_SLOT_PREFIX + id).isPresent());
    }
}
