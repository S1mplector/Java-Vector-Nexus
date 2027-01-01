package com.jvn.core.vn.rollback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.animation.TimelineRunner;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnTimelinePose;
import com.jvn.core.vn.ui.VnOverlayScreenSpec;

/**
 * The state of a story at one moment, kept so that the player can go back to it.
 *
 * <p>An entry holds the position in the script, the background, the variables, the characters, the poses left
 * by timelines, the particles, groups and screens, the nodes that have been read, the call stack and the playback modes. It doesn't
 * hold the music, the player's settings or the dialogue history, so these stay as they are when an entry is
 * restored.
 *
 * <p>Entries are made with {@link #capture} and kept in a {@link VnRollbackStack}. {@code VnScene} restores
 * them with {@link #applyTo} and then resets its own timers. The collections are copied and can't be changed,
 * but the values of variables and the running timelines are shared with the story.
 */
public final class VnRollbackEntry {
    private final boolean pendingCommand;
    private final int nodeIndex;
    private final long waitRemainingMs;
    private final String backgroundId;
    private final Map<String, Object> variables;
    private final Map<CharacterPosition, CharacterSnapshot> visibleCharacters;
    private final List<DetachedSnapshot> detachedCharacters;
    private final Map<String, VnTimelinePose> timelinePoses;
    private final List<TimelineRunner> runningTimelines;
    private final VnParticleCommand particles;
    private final long particlesRemainingMs;
    private final Map<String, String> dynamicGroups;
    private final List<ScreenSnapshot> screens;
    private final ReadNodeChain readNodes;
    private final List<Integer> callStack;
    private final Set<String> globalPositionCharacters;
    private final Map<String, CharacterPosition> characterDefinedPositions;
    private final boolean skipMode;
    private final boolean autoPlayMode;
    private final long autoPlayTimer;
    private final boolean uiHidden;
    private final String dialogueSpeaker;
    private final String dialogueText;
    private final long timestamp;

    /** Copies the collected values. A timestamp of 0 or less is replaced with the current time. */
    private VnRollbackEntry(Builder builder) {
        this.pendingCommand = builder.pendingCommand;
        this.nodeIndex = builder.nodeIndex;
        this.waitRemainingMs = builder.waitRemainingMs;
        this.backgroundId = builder.backgroundId;
        this.variables = builder.variables != null ? Collections.unmodifiableMap(new HashMap<>(builder.variables)) : Map.of();
        this.visibleCharacters = builder.visibleCharacters != null ? Collections.unmodifiableMap(new HashMap<>(builder.visibleCharacters)) : Map.of();
        this.detachedCharacters = List.copyOf(builder.detachedCharacters);
        this.timelinePoses = Map.copyOf(builder.timelinePoses);
        this.runningTimelines = List.copyOf(builder.runningTimelines);
        this.particles = builder.particles;
        this.particlesRemainingMs = builder.particlesRemainingMs;
        this.dynamicGroups = Map.copyOf(builder.dynamicGroups);
        this.screens = List.copyOf(builder.screens);
        this.readNodes = builder.readNodes;
        this.callStack = builder.callStack != null ? Collections.unmodifiableList(new ArrayList<>(builder.callStack)) : List.of();
        this.globalPositionCharacters = builder.globalPositionCharacters != null ? Collections.unmodifiableSet(new HashSet<>(builder.globalPositionCharacters)) : Set.of();
        this.characterDefinedPositions = builder.characterDefinedPositions != null ? Collections.unmodifiableMap(new HashMap<>(builder.characterDefinedPositions)) : Map.of();
        this.skipMode = builder.skipMode;
        this.autoPlayMode = builder.autoPlayMode;
        this.autoPlayTimer = builder.autoPlayTimer;
        this.uiHidden = builder.uiHidden;
        this.dialogueSpeaker = builder.dialogueSpeaker;
        this.dialogueText = builder.dialogueText;
        this.timestamp = builder.timestamp > 0 ? builder.timestamp : System.currentTimeMillis();
    }

    public boolean isPendingCommand() { return pendingCommand; }
    public int getNodeIndex() { return nodeIndex; }
    /** Milliseconds left of a timed wait that was going on, or 0 for none. */
    public long getWaitRemainingMs() { return waitRemainingMs; }
    public String getBackgroundId() { return backgroundId; }
    /** The story variables. The map can't be changed. */
    public Map<String, Object> getVariables() { return variables; }
    /** The characters on stage by their position, without those that were fading out. */
    public Map<CharacterPosition, CharacterSnapshot> getVisibleCharacters() { return visibleCharacters; }
    /** Characters that a timeline had moved away before another one took their position. */
    public List<DetachedSnapshot> getDetachedCharacters() { return detachedCharacters; }
    /**
     * The poses that timelines leave behind once they have finished, by character id. Timelines that were still
     * running are included with their final pose.
     */
    public Map<String, VnTimelinePose> getTimelinePoses() { return timelinePoses; }
    /** The indexes of the nodes that had been read. Builds a new set on each call, which can't be changed. */
    public Set<Integer> getReadNodes() { return Collections.unmodifiableSet(readNodes.toSet()); }
    /** The node indexes to which the open calls return. */
    public List<Integer> getCallStack() { return callStack; }
    public Set<String> getGlobalPositionCharacters() { return globalPositionCharacters; }
    public Map<String, CharacterPosition> getCharacterDefinedPositions() { return characterDefinedPositions; }
    public boolean isSkipMode() { return skipMode; }
    public boolean isAutoPlayMode() { return autoPlayMode; }
    /** Milliseconds counted towards the next automatic advance. */
    public long getAutoPlayTimer() { return autoPlayTimer; }
    public boolean isUiHidden() { return uiHidden; }
    public String getDialogueSpeaker() { return dialogueSpeaker; }
    /** The text of the line shown, or {@code null} if the entry wasn't captured on a dialogue line. */
    public String getDialogueText() { return dialogueText; }
    /** When the entry was captured, in milliseconds since 1970. */
    public long getTimestamp() { return timestamp; }

    /**
     * Captures the state of a story outside of a timed wait.
     *
     * @param speaker name of the speaker with its variables filled in, or {@code null}
     * @param text text of the line shown, or {@code null} if the current node isn't a dialogue line
     */
    public static VnRollbackEntry capture(VnState state, String speaker, String text) {
        return capture(state, speaker, text, 0);
    }

    /**
     * Captures the state of a story. Characters that are fading out are left out, and running timelines are
     * recorded both with their final poses and as running.
     *
     * @param speaker name of the speaker with its variables filled in, or {@code null}
     * @param text text of the line shown, or {@code null} if the current node isn't a dialogue line
     * @param waitRemainingMs milliseconds left of a timed wait, or 0
     */
    public static VnRollbackEntry capture(VnState state, String speaker, String text, long waitRemainingMs) {
        return capture(state, speaker, text, waitRemainingMs, false);
    }

    /** A suspended command has not yet applied its effects, even if its index points to dialogue. */
    public static VnRollbackEntry capture(VnState state, String speaker, String text, long waitRemainingMs,
                                          boolean pendingCommand) {
        Builder builder = new Builder()
            .nodeIndex(state.getCurrentNodeIndex())
            .backgroundId(state.getCurrentBackgroundId())
            .variables(state.getVariables())
            .timelines(state.getFinalTimelinePoses(), state.getActiveTimelines())
            .particles(state.getActiveParticleCommand(), state.getActiveParticleRemainingMs())
            .readNodeChain(state.getReadNodeChain())
            .callStack(state.getCallStackSnapshot())
            .globalPositionCharacters(state.getGlobalPositionCharactersSnapshot())
            .characterDefinedPositions(state.getCharacterDefinedPositionsSnapshot())
            .skipMode(state.isSkipMode())
            .autoPlayMode(state.isAutoPlayMode())
            .autoPlayTimer(state.getAutoPlayTimer())
            .uiHidden(state.isUiHidden())
            .dialogueSpeaker(speaker)
            .dialogueText(text)
            .timestamp(System.currentTimeMillis());

        builder.pendingCommand = pendingCommand;
        builder.waitRemainingMs = waitRemainingMs;
        builder.dynamicGroups = state.getDynamicGroups();
        if (state.hasOverlayScreens()) {
            // Detach the timer and avoid retaining the entire live state through a reactive screen.
            builder.screens = state.getOverlayScreens().stream()
                .map(screen -> new ScreenSnapshot(screen.copyFor(null), state.getOverlaySourceNode(screen.getId())))
                .toList();
        }

        // Capture visible characters
        Map<CharacterPosition, CharacterSnapshot> chars = new HashMap<>();
        for (var entry : state.getStayingCharacters().entrySet()) {
            if (entry.getValue() != null) chars.put(entry.getKey(), CharacterSnapshot.of(entry.getValue()));
        }
        builder.visibleCharacters(chars);
        builder.detachedCharacters(state.getStayingDetachedCharacters().values().stream()
            .map(detached -> new DetachedSnapshot(detached.getBasePosition(), CharacterSnapshot.of(detached.getSlot())))
            .toList());

        return builder.build();
    }

    /**
     * Puts the story back into this state at once, without transitions.
     *
     * <p>All characters are removed first and then placed again. Timelines that were running when the entry was
     * captured continue, and all others are stopped. The text starts to appear from its beginning, and the
     * history and save slot overlays are closed. The caller has to restore a timed wait with
     * {@link #getWaitRemainingMs}.
     */
    public void applyTo(VnState state) {
        state.setCurrentNodeIndex(nodeIndex);
        state.setCurrentBackgroundId(backgroundId);
        state.setVariables(variables);
        state.setReadNodeChain(readNodes);
        state.setCallStack(callStack);

        // Restore visible characters (immediate, no animation)
        state.clearAllCharacters();
        for (var entry : visibleCharacters.entrySet()) {
            CharacterSnapshot snap = entry.getValue();
            state.showCharacter(entry.getKey().getBasePosition(),
                snap.characterId(),
                snap.expression(),
                snap.layerOrder(),
                snap.displaySlot());
        }
        for (DetachedSnapshot detached : detachedCharacters) {
            CharacterSnapshot snap = detached.character();
            state.restoreDetachedCharacter(detached.position(),
                snap.characterId(), snap.expression(), snap.layerOrder(), snap.displaySlot());
        }
        state.applyTimelinePoses(timelinePoses);
        state.keepOnlyTimelines(runningTimelines);
        state.restoreParticleEffect(particles, particlesRemainingMs);
        state.restoreStageEffects(dynamicGroups);
        for (ScreenSnapshot screen : screens) {
            state.showOverlayScreen(screen.spec().copyFor(state), screen.sourceNode());
        }
        state.setGlobalPositionState(globalPositionCharacters, characterDefinedPositions);

        // Reset UI state for clean replay
        state.setWaitingForInput(false);
        state.setTextRevealProgress(0);
        state.setSkipMode(skipMode);
        state.setAutoPlayMode(autoPlayMode);
        state.setAutoPlayTimer(autoPlayTimer);
        state.setUiHidden(uiHidden);
        state.setHistoryOverlayShown(false);
        state.clearHistoryScroll();
        state.hideSaveSlotOverlay();
    }

    private record ScreenSnapshot(VnOverlayScreenSpec spec, int sourceNode) {}

    /** Returns a builder without characters, variables or timelines, at node 0. */
    public static Builder builder() { return new Builder(); }

    /**
     * Collects the state for an entry. Setters take over the given collections without copying them;
     * {@link #build} makes the copies.
     */
    public static class Builder {
        private boolean pendingCommand;
        private int nodeIndex;
        private long waitRemainingMs;
        private String backgroundId;
        private Map<String, Object> variables;
        private Map<CharacterPosition, CharacterSnapshot> visibleCharacters;
        private List<DetachedSnapshot> detachedCharacters = List.of();
        private Map<String, VnTimelinePose> timelinePoses = Map.of();
        private List<TimelineRunner> runningTimelines = List.of();
        private VnParticleCommand particles;
        private long particlesRemainingMs;
        private Map<String, String> dynamicGroups = Map.of();
        private List<ScreenSnapshot> screens = List.of();
        private ReadNodeChain readNodes = ReadNodeChain.EMPTY;
        private List<Integer> callStack;
        private Set<String> globalPositionCharacters;
        private Map<String, CharacterPosition> characterDefinedPositions;
        private boolean skipMode;
        private boolean autoPlayMode;
        private long autoPlayTimer;
        private boolean uiHidden;
        private String dialogueSpeaker;
        private String dialogueText;
        private long timestamp;

        public Builder nodeIndex(int nodeIndex) { this.nodeIndex = nodeIndex; return this; }
        public Builder backgroundId(String backgroundId) { this.backgroundId = backgroundId; return this; }
        public Builder variables(Map<String, Object> variables) { this.variables = variables; return this; }
        /** Sets the characters on stage by their position. */
        public Builder visibleCharacters(Map<CharacterPosition, CharacterSnapshot> visibleCharacters) { this.visibleCharacters = visibleCharacters; return this; }
        /** Sets the characters that a timeline had moved away before another one took their position. */
        public Builder detachedCharacters(List<DetachedSnapshot> detachedCharacters) { this.detachedCharacters = detachedCharacters; return this; }
        /**
         * Sets the timeline state.
         *
         * @param poses poses left by timelines, by target name
         * @param running timelines that were still playing
         */
        public Builder timelines(Map<String, VnTimelinePose> poses, List<TimelineRunner> running) {
            this.timelinePoses = poses;
            this.runningTimelines = running;
            return this;
        }
        /** Sets the particle effect, or {@code null} for none, and what is left of its duration in milliseconds. */
        public Builder particles(VnParticleCommand particles, long remainingMs) {
            this.particles = particles;
            this.particlesRemainingMs = remainingMs;
            return this;
        }
        /** Sets the story nodes that have been read. {@code null} means none. */
        public Builder readNodes(Set<Integer> readNodes) {
            return readNodeChain(readNodes == null ? ReadNodeChain.EMPTY : ReadNodeChain.of(readNodes));
        }
        /**
         * Sets the story nodes that have been read. The chain is shared, not copied, and must not be
         * {@code null}.
         */
        public Builder readNodeChain(ReadNodeChain readNodes) { this.readNodes = readNodes; return this; }
        /** Sets the node indexes to which the open calls return. */
        public Builder callStack(List<Integer> callStack) { this.callStack = callStack; return this; }
        /** Sets the ids of the characters that keep their position when they are shown again. */
        public Builder globalPositionCharacters(Set<String> globalPositionCharacters) {
            this.globalPositionCharacters = globalPositionCharacters;
            return this;
        }
        /** Sets the remembered positions by character id. */
        public Builder characterDefinedPositions(Map<String, CharacterPosition> characterDefinedPositions) {
            this.characterDefinedPositions = characterDefinedPositions;
            return this;
        }
        public Builder skipMode(boolean skipMode) { this.skipMode = skipMode; return this; }
        public Builder autoPlayMode(boolean autoPlayMode) { this.autoPlayMode = autoPlayMode; return this; }
        /** Sets the milliseconds counted towards the next automatic advance. */
        public Builder autoPlayTimer(long autoPlayTimer) { this.autoPlayTimer = autoPlayTimer; return this; }
        public Builder uiHidden(boolean uiHidden) { this.uiHidden = uiHidden; return this; }
        public Builder dialogueSpeaker(String dialogueSpeaker) { this.dialogueSpeaker = dialogueSpeaker; return this; }
        public Builder dialogueText(String dialogueText) { this.dialogueText = dialogueText; return this; }
        /**
         * Sets the time of the capture in milliseconds since 1970. If this is 0 or less, {@link #build} uses
         * the current time.
         */
        public Builder timestamp(long timestamp) { this.timestamp = timestamp; return this; }
        /** Creates the entry. The builder can be used again afterwards. */
        public VnRollbackEntry build() { return new VnRollbackEntry(this); }
    }

    /**
     * What is needed to put a character back on stage.
     *
     * @param characterId id of the character
     * @param expression name of its expression
     * @param layerOrder drawing order among the characters
     * @param displaySlot name of the display slot it occupies, or an empty text
     */
    public record CharacterSnapshot(String characterId, String expression, int layerOrder, String displaySlot) {
        /** Reads the values of a character that is on stage. */
        private static CharacterSnapshot of(VnState.CharacterSlot slot) {
            return new CharacterSnapshot(
                slot.getCharacterId(), slot.getExpression(), slot.getLayerOrder(), slot.getDisplaySlot());
        }
    }

    /**
     * A character that a timeline had moved away before another one took its position.
     *
     * @param position position it had before it was moved away
     * @param character how the character looked
     */
    public record DetachedSnapshot(CharacterPosition position, CharacterSnapshot character) {}
}
