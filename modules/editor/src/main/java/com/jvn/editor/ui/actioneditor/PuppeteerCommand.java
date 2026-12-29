package com.jvn.editor.ui.actioneditor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * A change in Puppeteer that can be undone, made from two functions. The static methods create commands but
 * don't run them; pass them to {@link Stack#execute}.
 */
public class PuppeteerCommand {

    /**
     * Whether a property has a keyframe at some time and, if so, its value.
     *
     * @param present whether there is a keyframe
     * @param value the keyframe's value; ignored if there is none
     */
    public record PropertySnapshot(boolean present, double value) {}

    /** One direction of a command. */
    @FunctionalInterface
    public interface Action {
        /**
         * Makes or reverts the change. This can run many times, because a command can be undone and redone
         * repeatedly.
         */
        void execute();
    }

    private final String description;
    private final Action doAction;
    private final Action undoAction;

    /** Creates a command. Either action may be {@code null} to do nothing. */
    public PuppeteerCommand(String description, Action doAction, Action undoAction) {
        this.description = description != null ? description : "";
        this.doAction = doAction;
        this.undoAction = undoAction;
    }

    /** Returns a short name of the change for undo and redo menus. */
    public String getDescription() { return description; }
    /** Makes the change. */
    public void execute() { if (doAction != null) doAction.execute(); }
    /** Reverts the change. */
    public void undo() { if (undoAction != null) undoAction.execute(); }

    /** Puppeteer's undo and redo history. When it is full, it forgets the oldest commands. */
    public static class Stack {
        private final Deque<PuppeteerCommand> undoStack = new ArrayDeque<>();
        private final Deque<PuppeteerCommand> redoStack = new ArrayDeque<>();
        private final int maxSize;

        /** Creates a history of up to 100 commands. */
        public Stack() { this(100); }
        /** Creates a history of up to {@code maxSize} commands. */
        public Stack(int maxSize) { this.maxSize = maxSize; }

        /** Runs a command and adds it to the history. Commands that could be redone are dropped. */
        public void execute(PuppeteerCommand cmd) {
            if (cmd == null) return;
            cmd.execute();
            undoStack.push(cmd);
            redoStack.clear();
            if (undoStack.size() > maxSize) {
                ((ArrayDeque<PuppeteerCommand>) undoStack).removeLast();
            }
        }

        /** Adds a command whose change was already made, such as by dragging, without running it. */
        public void pushExecuted(PuppeteerCommand cmd) {
            if (cmd == null) return;
            undoStack.push(cmd);
            redoStack.clear();
            if (undoStack.size() > maxSize) {
                ((ArrayDeque<PuppeteerCommand>) undoStack).removeLast();
            }
        }

        /** Returns whether there is a command to undo. */
        public boolean canUndo() { return !undoStack.isEmpty(); }
        /** Returns whether there is a command to redo. */
        public boolean canRedo() { return !redoStack.isEmpty(); }

        /** Returns the name of the command that would be undone, or an empty string if there is none. */
        public String undoDescription() {
            return canUndo() ? undoStack.peek().getDescription() : "";
        }

        /** Returns the name of the command that would be redone, or an empty string if there is none. */
        public String redoDescription() {
            return canRedo() ? redoStack.peek().getDescription() : "";
        }

        /** Undoes the last command, if there is one. */
        public void undo() {
            if (!canUndo()) return;
            PuppeteerCommand cmd = undoStack.pop();
            cmd.undo();
            redoStack.push(cmd);
        }

        /** Repeats the last undone command, if there is one. */
        public void redo() {
            if (!canRedo()) return;
            PuppeteerCommand cmd = redoStack.pop();
            cmd.execute();
            undoStack.push(cmd);
        }

        /** Forgets the whole history without undoing anything. */
        public void clear() {
            undoStack.clear();
            redoStack.clear();
        }
    }

    /** Adds a keyframe to a track. */
    public static PuppeteerCommand addKeyframe(EntityTrack track, PropertyType prop, Keyframe kf) {
        return new PuppeteerCommand("Add keyframe",
            () -> track.addKeyframe(prop, kf),
            () -> track.removeKeyframe(prop, kf)
        );
    }

    /** Removes a keyframe from a track. */
    public static PuppeteerCommand removeKeyframe(EntityTrack track, PropertyType prop, Keyframe kf) {
        return new PuppeteerCommand("Remove keyframe",
            () -> track.removeKeyframe(prop, kf),
            () -> track.addKeyframe(prop, kf)
        );
    }

    /** Changes a keyframe's time. This doesn't sort the keyframe's track. */
    public static PuppeteerCommand moveKeyframe(Keyframe kf, double oldTime, double newTime) {
        return new PuppeteerCommand("Move keyframe",
            () -> kf.setTimeMs(newTime),
            () -> kf.setTimeMs(oldTime)
        );
    }

    /** Changes a keyframe's value. */
    public static PuppeteerCommand changeValue(Keyframe kf, double oldValue, double newValue) {
        return new PuppeteerCommand("Change value",
            () -> kf.setValue(newValue),
            () -> kf.setValue(oldValue)
        );
    }

    /**
     * Undoable upsert: if a keyframe exists at timeMs, captures old value for restore;
     * otherwise undo removes the keyframe that was added.
     */
    public static PuppeteerCommand upsertKeyframe(EntityTrack track, PropertyType prop, double timeMs, double newValue) {
        Keyframe existing = track.findKeyframeAt(prop, timeMs);
        if (existing != null) {
            double oldValue = existing.getValue();
            return new PuppeteerCommand("Upsert keyframe",
                () -> track.upsertKeyframe(prop, new Keyframe(timeMs, newValue)),
                () -> existing.setValue(oldValue)
            );
        } else {
            return new PuppeteerCommand("Add keyframe (drag)",
                () -> track.upsertKeyframe(prop, new Keyframe(timeMs, newValue)),
                () -> {
                    Keyframe added = track.findKeyframeAt(prop, timeMs);
                    if (added != null) track.removeKeyframe(prop, added);
                }
            );
        }
    }

    /**
     * Sets the value of a custom property at a time, adding a keyframe if there is none. Without a track or
     * key, the command does nothing.
     */
    public static PuppeteerCommand upsertCustomKeyframe(
        EntityTrack track,
        String propertyKey,
        double timeMs,
        double newValue
    ) {
        if (track == null || propertyKey == null || propertyKey.isBlank()) {
            return new PuppeteerCommand("Upsert custom keyframe", () -> {}, () -> {});
        }
        String normalizedKey = propertyKey.trim();
        Keyframe existing = findCustomKeyframeAt(track, normalizedKey, timeMs);
        if (existing != null) {
            double oldValue = existing.getValue();
            return new PuppeteerCommand("Upsert custom keyframe",
                () -> track.upsertCustomKeyframe(normalizedKey, new Keyframe(timeMs, newValue)),
                () -> existing.setValue(oldValue)
            );
        }
        return new PuppeteerCommand("Add custom keyframe",
            () -> track.upsertCustomKeyframe(normalizedKey, new Keyframe(timeMs, newValue)),
            () -> {
                Keyframe added = findCustomKeyframeAt(track, normalizedKey, timeMs);
                if (added != null) track.removeCustomKeyframe(normalizedKey, added);
            }
        );
    }

    /** Removes the keyframe of a custom property at a time. If there is none, the command does nothing. */
    public static PuppeteerCommand removeCustomKeyframeAt(
        EntityTrack track,
        String propertyKey,
        double timeMs
    ) {
        if (track == null || propertyKey == null || propertyKey.isBlank()) {
            return new PuppeteerCommand("Remove custom keyframe", () -> {}, () -> {});
        }
        String normalizedKey = propertyKey.trim();
        Keyframe existing = findCustomKeyframeAt(track, normalizedKey, timeMs);
        if (existing == null) {
            return new PuppeteerCommand("Remove custom keyframe", () -> {}, () -> {});
        }
        Keyframe snapshot = existing.copy();
        return new PuppeteerCommand("Remove custom keyframe",
            () -> {
                Keyframe current = findCustomKeyframeAt(track, normalizedKey, timeMs);
                if (current != null) track.removeCustomKeyframe(normalizedKey, current);
            },
            () -> track.upsertCustomKeyframe(normalizedKey, snapshot.copy())
        );
    }

    /**
     * Moves an entity by setting its X and Y keyframes at one time. A whole drag becomes one command, and undo
     * restores what was there before it.
     *
     * @param hadX whether there was an X keyframe at this time before the drag. If not, undo removes the new
     *     one.
     * @param oldX the old X value; ignored if {@code hadX} is false
     * @param hadY whether there was a Y keyframe at this time before the drag
     * @param oldY the old Y value; ignored if {@code hadY} is false
     */
    public static PuppeteerCommand applyPositionAtTime(
        EntityTrack track,
        double timeMs,
        boolean hadX,
        double oldX,
        boolean hadY,
        double oldY,
        double newX,
        double newY
    ) {
        return new PuppeteerCommand("Move entity",
            () -> {
                track.upsertKeyframe(PropertyType.X, new Keyframe(timeMs, newX));
                track.upsertKeyframe(PropertyType.Y, new Keyframe(timeMs, newY));
            },
            () -> {
                restorePropertyAtTime(track, PropertyType.X, timeMs, hadX, oldX);
                restorePropertyAtTime(track, PropertyType.Y, timeMs, hadY, oldY);
            }
        );
    }

    /**
     * Changes the keyframes of several properties at one time. Properties that aren't in the maps are left
     * alone.
     *
     * @param before state that undo restores
     * @param after state to apply
     * @param description name of the change; blank for "Edit properties"
     */
    public static PuppeteerCommand applyPropertiesAtTime(
        EntityTrack track,
        double timeMs,
        Map<PropertyType, PropertySnapshot> before,
        Map<PropertyType, PropertySnapshot> after,
        String description
    ) {
        Map<PropertyType, PropertySnapshot> beforeCopy = before != null ? Map.copyOf(before) : Map.of();
        Map<PropertyType, PropertySnapshot> afterCopy = after != null ? Map.copyOf(after) : Map.of();
        String label = description != null && !description.isBlank() ? description : "Edit properties";
        return new PuppeteerCommand(label,
            () -> applyPropertySnapshots(track, timeMs, afterCopy),
            () -> applyPropertySnapshots(track, timeMs, beforeCopy)
        );
    }

    /** Combines commands into one step. Undo reverts them in reverse order. */
    public static PuppeteerCommand composite(String description, List<PuppeteerCommand> commands) {
        List<PuppeteerCommand> safeCommands = commands == null ? List.of() : new ArrayList<>(commands);
        return new PuppeteerCommand(description,
            () -> {
                for (PuppeteerCommand command : safeCommands) {
                    if (command != null) command.execute();
                }
            },
            () -> {
                for (int i = safeCommands.size() - 1; i >= 0; i--) {
                    PuppeteerCommand command = safeCommands.get(i);
                    if (command != null) command.undo();
                }
            }
        );
    }

    /** Sets a keyframe back to its old value, or removes it if there was none before. */
    private static void restorePropertyAtTime(
        EntityTrack track,
        PropertyType property,
        double timeMs,
        boolean hadKeyframe,
        double value
    ) {
        if (hadKeyframe) {
            track.upsertKeyframe(property, new Keyframe(timeMs, value));
            return;
        }
        Keyframe kf = track.findKeyframeAt(property, timeMs);
        if (kf != null) {
            track.removeKeyframe(property, kf);
        }
    }

    /** Returns the keyframe of a custom property within 0.001 ms of a time, or {@code null} if there is none. */
    private static Keyframe findCustomKeyframeAt(EntityTrack track, String propertyKey, double timeMs) {
        if (track == null || propertyKey == null || propertyKey.isBlank()) return null;
        for (Keyframe keyframe : track.getCustomKeyframes(propertyKey)) {
            if (Math.abs(keyframe.getTimeMs() - timeMs) <= 0.001) {
                return keyframe;
            }
        }
        return null;
    }

    /**
     * Sets or removes the keyframe of each property in the map, so that the track matches the snapshots at this
     * time.
     */
    private static void applyPropertySnapshots(
        EntityTrack track,
        double timeMs,
        Map<PropertyType, PropertySnapshot> snapshots
    ) {
        if (track == null || snapshots == null) return;
        for (Map.Entry<PropertyType, PropertySnapshot> entry : snapshots.entrySet()) {
            PropertyType property = entry.getKey();
            PropertySnapshot snapshot = entry.getValue();
            if (property == null || snapshot == null) continue;
            if (snapshot.present()) {
                track.upsertKeyframe(property, new Keyframe(timeMs, snapshot.value()));
            } else {
                Keyframe existing = track.findKeyframeAt(property, timeMs);
                if (existing != null) {
                    track.removeKeyframe(property, existing);
                }
            }
            track.sortKeyframes(property);
        }
    }

    /**
     * Adds the keyframes of a preset to a track. Undo restores all built-in properties of the track to their
     * state when this command was created.
     */
    public static PuppeteerCommand applyPreset(EntityTrack track, AnimationPreset preset, double startTime) {
        EntityTrack snapshot = track.copy();
        return new PuppeteerCommand("Apply preset: " + preset.getName(),
            () -> preset.applyTo(track, startTime),
            () -> {
                for (PropertyType p : PropertyType.values()) {
                    track.setKeyframes(p, snapshot.getKeyframes(p));
                }
            }
        );
    }
}
