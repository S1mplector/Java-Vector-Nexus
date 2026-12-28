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

/**
 * Immutable snapshot of VN state at a specific point for rollback.
 * Captures all gameplay-relevant state needed to restore the VN to this exact moment.
 */
public final class VnRollbackEntry {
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

    private VnRollbackEntry(Builder builder) {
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

    public int getNodeIndex() { return nodeIndex; }
    public long getWaitRemainingMs() { return waitRemainingMs; }
    public String getBackgroundId() { return backgroundId; }
    public Map<String, Object> getVariables() { return variables; }
    public Map<CharacterPosition, CharacterSnapshot> getVisibleCharacters() { return visibleCharacters; }
    /** Characters that a timeline had moved away before another one took their position. */
    public List<DetachedSnapshot> getDetachedCharacters() { return detachedCharacters; }
    public Map<String, VnTimelinePose> getTimelinePoses() { return timelinePoses; }
    /** Builds a new set on each call. */
    public Set<Integer> getReadNodes() { return Collections.unmodifiableSet(readNodes.toSet()); }
    public List<Integer> getCallStack() { return callStack; }
    public Set<String> getGlobalPositionCharacters() { return globalPositionCharacters; }
    public Map<String, CharacterPosition> getCharacterDefinedPositions() { return characterDefinedPositions; }
    public boolean isSkipMode() { return skipMode; }
    public boolean isAutoPlayMode() { return autoPlayMode; }
    public long getAutoPlayTimer() { return autoPlayTimer; }
    public boolean isUiHidden() { return uiHidden; }
    public String getDialogueSpeaker() { return dialogueSpeaker; }
    public String getDialogueText() { return dialogueText; }
    public long getTimestamp() { return timestamp; }

    /**
     * Capture current state into a rollback entry.
     */
    public static VnRollbackEntry capture(VnState state, String speaker, String text) {
        return capture(state, speaker, text, 0);
    }

    /** Captures the time left when rolling back partway through a timed wait. */
    public static VnRollbackEntry capture(VnState state, String speaker, String text, long waitRemainingMs) {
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

        builder.waitRemainingMs = waitRemainingMs;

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
     * Apply this rollback entry to restore VN state.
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

    public static Builder builder() { return new Builder(); }

    /** Collects the state for an entry. */
    public static class Builder {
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
        public Builder readNodeChain(ReadNodeChain readNodes) { this.readNodes = readNodes; return this; }
        public Builder callStack(List<Integer> callStack) { this.callStack = callStack; return this; }
        public Builder globalPositionCharacters(Set<String> globalPositionCharacters) {
            this.globalPositionCharacters = globalPositionCharacters;
            return this;
        }
        public Builder characterDefinedPositions(Map<String, CharacterPosition> characterDefinedPositions) {
            this.characterDefinedPositions = characterDefinedPositions;
            return this;
        }
        public Builder skipMode(boolean skipMode) { this.skipMode = skipMode; return this; }
        public Builder autoPlayMode(boolean autoPlayMode) { this.autoPlayMode = autoPlayMode; return this; }
        public Builder autoPlayTimer(long autoPlayTimer) { this.autoPlayTimer = autoPlayTimer; return this; }
        public Builder uiHidden(boolean uiHidden) { this.uiHidden = uiHidden; return this; }
        public Builder dialogueSpeaker(String dialogueSpeaker) { this.dialogueSpeaker = dialogueSpeaker; return this; }
        public Builder dialogueText(String dialogueText) { this.dialogueText = dialogueText; return this; }
        public Builder timestamp(long timestamp) { this.timestamp = timestamp; return this; }
        public VnRollbackEntry build() { return new VnRollbackEntry(this); }
    }

    /**
     * Snapshot of a character's state at a position.
     */
    public record CharacterSnapshot(String characterId, String expression, int layerOrder, String displaySlot) {
        private static CharacterSnapshot of(VnState.CharacterSlot slot) {
            return new CharacterSnapshot(
                slot.getCharacterId(), slot.getExpression(), slot.getLayerOrder(), slot.getDisplaySlot());
        }
    }

    /**
     * Snapshot of a character that a timeline had moved away before another one took its position.
     *
     * @param position position it had before it was moved away
     */
    public record DetachedSnapshot(CharacterPosition position, CharacterSnapshot character) {}
}
