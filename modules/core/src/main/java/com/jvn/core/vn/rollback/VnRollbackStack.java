package com.jvn.core.vn.rollback;

import com.jvn.core.vn.VnState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The lines a player can go back to, and those they can go forward to again.
 *
 * <p>{@code VnState} captures an entry as soon as a dialogue line is shown. The newest entry is therefore
 * usually the current line itself, and going back removes it and restores the one below. The state left behind
 * moves to a second stack, which is emptied as soon as the story takes a new path.
 *
 * <p>The stack only keeps entries. {@code VnScene} applies them to the story. It isn't safe for use by several
 * threads.
 */
public final class VnRollbackStack {
    /** Number of steps kept unless another limit is given. */
    private static final int DEFAULT_MAX_ENTRIES = 100;

    private final Deque<VnRollbackEntry> history;
    private final Deque<VnRollbackEntry> future;
    private final int maxEntries;

    /** Creates an empty stack that keeps 100 steps. */
    public VnRollbackStack() {
        this(DEFAULT_MAX_ENTRIES);
    }

    /**
     * Creates an empty stack.
     *
     * @param maxEntries how many steps back to keep, at least 1
     */
    public VnRollbackStack(int maxEntries) {
        this.maxEntries = Math.max(1, maxEntries);
        this.history = new ArrayDeque<>(this.maxEntries);
        this.future = new ArrayDeque<>();
    }

    /**
     * Adds an entry as the newest one. This ends the possibility to go forward. If there are more entries than
     * allowed, the oldest is dropped.
     *
     * @param entry the entry; {@code null} is ignored
     */
    public void push(VnRollbackEntry entry) {
        if (entry == null) return;

        // Clear forward history when a new entry is pushed
        future.clear();

        history.push(entry);

        // Trim if exceeding max entries
        while (history.size() > maxEntries) {
            // Remove oldest entry (from the tail)
            ((ArrayDeque<VnRollbackEntry>) history).removeLast();
        }
    }

    /**
     * Captures the state of the story and adds it as the newest entry.
     *
     * @param speaker name of the speaker with its variables filled in, or {@code null}
     * @param text text of the line shown, or {@code null} if it isn't a dialogue line
     */
    public void capture(VnState state, String speaker, String text) {
        push(VnRollbackEntry.capture(state, speaker, text));
    }

    /**
     * Goes back one step. The returned entry stays on the stack as the line now shown.
     *
     * @param currentState the state being left, kept for going forward; must not be {@code null}
     * @return the entry to restore, or {@code null} if there is no earlier line
     */
    public VnRollbackEntry rollback(VnRollbackEntry currentState) {
        int shown = currentState.isPendingCommand() ? -1 : currentState.getNodeIndex();
        if (!canRollback(shown)) return null;
        if (isShown(shown)) history.pop();
        future.push(currentState);
        return history.peek();
    }

    /**
     * Goes forward one step after going back. The entry returns to the history only if it belongs to a dialogue
     * line, because only these can be gone back to.
     *
     * @return the entry to restore, or {@code null} if there is none
     */
    public VnRollbackEntry rollforward() {
        if (future.isEmpty()) return null;
        VnRollbackEntry next = future.pop();
        // Only dialogue lines are places to roll back to.
        if (next.getDialogueText() != null) history.push(next);
        return next;
    }

    /**
     * Returns whether there is an earlier line than the one being shown.
     *
     * @param currentNodeIndex index of the node the story is at
     */
    public boolean canRollback(int currentNodeIndex) {
        return history.size() > (isShown(currentNodeIndex) ? 1 : 0);
    }

    /** A line is captured as soon as it is shown, so the latest entry is usually the current line itself. */
    private boolean isShown(int nodeIndex) {
        return !history.isEmpty() && history.peek().getNodeIndex() == nodeIndex;
    }

    /** Returns whether the player went back and hasn't continued on a new path since. */
    public boolean canRollforward() {
        return !future.isEmpty();
    }

    /** Returns the newest entry without removing it, or {@code null} if there is none. */
    public VnRollbackEntry peek() {
        return history.peek();
    }

    /** Returns the number of lines kept, including the current one. */
    public int size() {
        return history.size();
    }

    /** Returns how many steps the player can go forward. */
    public int futureSize() {
        return future.size();
    }

    /** Forgets all entries in both directions, for example after loading a save. */
    public void clear() {
        history.clear();
        future.clear();
    }

    /** Forgets the entries that the player could go forward to. */
    public void clearFuture() {
        future.clear();
    }

    /** Returns how many lines are kept at most, at least 1. */
    public int getMaxEntries() {
        return maxEntries;
    }
}
