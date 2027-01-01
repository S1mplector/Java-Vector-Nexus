package com.jvn.editor.ui.actioneditor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Panels whose contents the window shows somewhere else for a while, such as the preview and timeline in the focused
 * mode. Create it with {@link DockingWorkspace#borrow}, and call {@link #giveBack()} once.
 *
 * <p>Meanwhile the panels keep their containers and tabs, which stay empty. Nothing may move these panels until they
 * are given back; {@link DockingWorkspace.Host#beforePanelMoves} tells the window when it has to do so.
 */
final class BorrowedPanels {
    private final DockSlots slots;
    /** The panels, and the containers they came from. A hidden panel returns to the container made for it. */
    private final Map<DockItem, DockSlot> origins = new LinkedHashMap<>();
    /** What each of these containers was showing. It can be another tab than the borrowed panel. */
    private final Map<DockSlot, DockItem> active = new LinkedHashMap<>();

    /**
     * Takes the contents of these panels out of their containers. They are hidden afterwards, so the caller must show
     * them.
     */
    BorrowedPanels(DockSlots slots, List<DockItem> panels) {
        this.slots = slots;
        for (DockItem panel : panels) {
            DockSlot slot = slots.containing(panel);
            if (slot == null) {
                DockNodes.detach(panel.content());
                slot = slots.get(panel.id());
            } else {
                DockItem shown = slot.active();
                if (shown != null) active.put(slot, shown);
                slot.lend(panel);
            }
            if (slot != null) origins.put(panel, slot);
        }
    }

    /**
     * Puts the contents back and lets each container show the same tab as before. A panel that was hidden is shown
     * afterwards. If the contents are in a split pane, take them out of it first, because it keeps a list of them.
     */
    void giveBack() {
        origins.forEach((panel, slot) -> {
            DockNodes.setShown(panel.content(), true);
            // A container that the user made is gone if the arrangement was replaced in the meantime.
            DockSlot target = slots.get(slot.id()) == slot ? slot : slots.get(panel.id());
            if (target != null) slots.add(panel, target);
        });
        active.forEach((slot, item) -> slot.activate(item));
    }
}
