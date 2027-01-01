package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import org.jspecify.annotations.Nullable;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineRunner;
import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.math.Scalars;
import com.jvn.core.vn.rollback.ReadNodeChain;
import com.jvn.core.vn.rollback.VnRollbackStack;
import com.jvn.core.vn.ui.VnOverlayScreenSpec;
import com.jvn.core.vn.ui.VnReactiveOverlayScreenSpec;

/**
 * Manages the current state of a visual novel playthrough
 */
public class VnState {
  private static final String VAR_DIALOGUE_PRESENTATION_MODE = "ui.dialogueMode";
  private static final String VAR_BUBBLE_ANCHOR_PREFIX = "ui.bubble.anchor.";
  private static final String VAR_BUBBLE_OFFSET_X_PREFIX = "ui.bubble.offsetX.";
  private static final String VAR_BUBBLE_OFFSET_Y_PREFIX = "ui.bubble.offsetY.";
  private static final String VAR_ACTIVE_STAGE_PRESET_ID = "stage.activePreset";
  /** Expressions swap immediately unless a command explicitly requests a transition. */
  public static final long DEFAULT_EXPRESSION_TRANSITION_MS = 0L;

  private VnScenario scenario;
  private String sourceScriptName;
  private int currentNodeIndex;
  private int focusedChoiceIndex = -1;
  public int getFocusedChoiceIndex() { return focusedChoiceIndex; }
  public void setFocusedChoiceIndex(int index) { focusedChoiceIndex = index; }
  private String currentBackgroundId;
  private @Nullable VnMusic music;
  private String previousBackgroundId;
  private final Map<CharacterPosition, CharacterSlot> visibleCharacters;
  private final Map<String, DetachedCharacterSlot> detachedCharacters;
  private final List<Integer> callStack; // For CALL/RETURN subroutine support
  private final VnRollbackStack rollbackStack;
  private final Map<CharacterPosition, CharacterVisual> characterVisuals;
  private final Map<CharacterPosition, PendingExpressionSwitch> pendingExpressionSwitches;
  private final Map<String, ExpressionTransition> expressionTransitions;
  private final Map<String, EyeFocusRequest> eyeFocusRequests;
  private final Map<String, TimelineDisplacement> timelineDisplacements;
  private final Map<String, TimelineTransform> timelineTransforms;
  private final Map<String, TimelineAppearance> timelineAppearances = new HashMap<>();
  private final Set<String> globalPositionCharacters;
  private final Map<String, CharacterPosition> characterDefinedPositions;
  private final Map<String, Object> variables; // For future flag/variable system
  private final Map<String, String> dynamicGroups; // targetId -> parentId
  private final VnPersistentStore persistentStore;
  private final Set<String> mirroredPersistentVariables;
  private final List<VnOverlayScreenSpec> overlayScreens = new ArrayList<>();
  private final Map<String, Integer> overlaySources = new HashMap<>();
  private boolean waitingForInput;
  private int textRevealProgress; // For text animation
  // A completed line remains visible while a following blocking scene action
  // (such as a timeline or wait) is in progress.
  private DialogueLine retainedDialogue;
  private final VnHistory history;
  private final VnSettings settings;
  private boolean skipMode = false;
  private boolean autoPlayMode = false;
  private long autoPlayTimer = 0;
  private final Set<Integer> readNodes; // Track which nodes have been read
  private ReadNodeChain readNodeChain = ReadNodeChain.EMPTY; // The same nodes, in a form rollback entries can share
  private VnTransition activeTransition;
  private long transitionStartTime;
  private long transitionPausedAt;
  private String previousBackgroundIdDuringTransition;
  private boolean uiHidden = false; // H key toggle
  private boolean historyOverlayShown = false; // Backlog toggle
  private int historyScroll = 0; // lines to scroll back from newest (0 = show newest)
  private String hudMessage;
  private long hudMessageExpireAt;
  
  // Save slot overlay state
  private boolean saveSlotOverlayShown = false;
  private boolean saveSlotOverlayIsSaveMode = true; // true = save, false = load
  private int saveSlotSelected = 0; // 0-9 slots (0 = quick save)
  private Object rpgState = new com.jvn.core.rpg.RpgState(); // Optional RPG state payload (serializable)

  private final List<TimelineRunner> activeTimelines = new ArrayList<>();

  private float screenShakeIntensity = 0f;
  private long screenShakeDurationMs = 0;
  private long screenShakeRemainingMs = 0;
  private float flashR = 1f;
  private float flashG = 1f;
  private float flashB = 1f;
  private float flashStrength = 0f;
  private long flashDurationMs = 0;
  private long flashRemainingMs = 0;

  private static final long CHARACTER_TWEEN_MS = 220;
  private static final long CHARACTER_MOVE_MS = 320;
  private static final double TIMELINE_SLOT_DETACH_THRESHOLD_PX = 120.0;

  public VnState() {
    this(new VnPersistentStore());
  }

  VnState(VnPersistentStore persistentStore) {
    this.currentNodeIndex = 0;
    this.visibleCharacters = new HashMap<>();
    this.detachedCharacters = new HashMap<>();
    this.characterVisuals = new HashMap<>();
    this.pendingExpressionSwitches = new HashMap<>();
    this.expressionTransitions = new HashMap<>();
    this.eyeFocusRequests = new HashMap<>();
    this.timelineDisplacements = new HashMap<>();
    this.timelineTransforms = new HashMap<>();
    this.globalPositionCharacters = new HashSet<>();
    this.characterDefinedPositions = new HashMap<>();
    this.variables = new HashMap<>();
    this.dynamicGroups = new HashMap<>();
    this.persistentStore = persistentStore;
    this.mirroredPersistentVariables = new HashSet<>();
    this.waitingForInput = false;
    this.textRevealProgress = 0;
    this.history = new VnHistory();
    this.settings = new VnSettings();
    this.readNodes = new HashSet<>();
    this.callStack = new ArrayList<>();
    this.rollbackStack = new VnRollbackStack();
    syncPersistentVariableMirror();
  }

  public VnScenario getScenario() { return scenario; }
  /** Sets the scenario and goes to its first node. The rest of the state is kept. */
  public void setScenario(VnScenario scenario) {
    this.scenario = scenario;
    this.currentNodeIndex = 0;
    this.retainedDialogue = null;
  }

  public String getSourceScriptName() { return sourceScriptName; }
  public void setSourceScriptName(String sourceScriptName) { this.sourceScriptName = sourceScriptName; }

  public int getCurrentNodeIndex() { return currentNodeIndex; }
  /** Goes to a node without running it. The line shown before isn't kept. */
  public void setCurrentNodeIndex(int index) {
    this.currentNodeIndex = index;
    // Indexed navigation starts a new presentation position and must not
    // inherit dialogue from the point that was navigated away from.
    this.retainedDialogue = null;
  }
  /**
   * Goes to the next node without running it. A line stays visible until the next line, a choice or the end.
   */
  public void advance() {
    VnNode current = getCurrentNode();
    if (current != null && current.getType() == VnNodeType.DIALOGUE) {
      retainedDialogue = current.getDialogue();
    }
    currentNodeIndex++;
    VnNode next = getCurrentNode();
    if (next == null || next.getType() == VnNodeType.CHOICE || next.getType() == VnNodeType.END) {
      retainedDialogue = null;
    }
  }

  /** Returns the current node, or {@code null} past the end or without a scenario. */
  public VnNode getCurrentNode() {
    return scenario != null ? scenario.getNode(currentNodeIndex) : null;
  }

  /**
   * The last completed line, retained while intervening scene actions are
   * presented. This lets dialogue remain readable during an animation.
   */
  public DialogueLine getRetainedDialogue() { return retainedDialogue; }

  /**
   * Reconstructs retained dialogue after a saved state is restored. Scene
   * actions between a completed line and the saved blocking action do not
   * replace the dialogue window; a choice or end node does.
   */
  public void restoreRetainedDialogue() {
    retainedDialogue = null;
    VnNode current = getCurrentNode();
    if (current == null || current.getType() == VnNodeType.DIALOGUE
        || current.getType() == VnNodeType.CHOICE || current.getType() == VnNodeType.END) {
      return;
    }
    for (int index = currentNodeIndex - 1; index >= 0; index--) {
      VnNode previous = scenario.getNode(index);
      if (previous == null || previous.getType() == VnNodeType.CHOICE || previous.getType() == VnNodeType.END) {
        return;
      }
      if (previous.getType() == VnNodeType.DIALOGUE) {
        retainedDialogue = previous.getDialogue();
        return;
      }
    }
  }

  public String getCurrentBackgroundId() { return currentBackgroundId; }
  /** Changes the background and remembers the previous one. */
  public void setCurrentBackgroundId(String id) {
    this.previousBackgroundId = this.currentBackgroundId;
    this.currentBackgroundId = id;
  }

  /** The music the story started or stopped, or null while it has done neither. */
  public @Nullable VnMusic getMusic() { return music; }
  public void setMusic(@Nullable VnMusic music) { this.music = music; }

  public String getPreviousBackgroundId() { return previousBackgroundId; }

  public Map<CharacterPosition, CharacterSlot> getVisibleCharacters() {
    return visibleCharacters;
  }

  public Map<String, String> getDynamicGroups() {
    return dynamicGroups;
  }

  /**
   * The visible characters as the story sees them, for a save or rollback. Those that are fading out are left out,
   * and those that will change their expression after a move already have the new one.
   */
  public Map<CharacterPosition, CharacterSlot> getStayingCharacters() {
    Map<CharacterPosition, CharacterSlot> staying = new HashMap<>(visibleCharacters);
    staying.keySet().removeIf(position -> {
      CharacterVisual visual = characterVisuals.get(position);
      return visual != null && visual.isRemoveOnComplete();
    });
    staying.replaceAll(this::withPendingExpression);
    return staying;
  }

  /** The characters from {@link #getDetachedCharacters()} without those that are fading out, by the same keys. */
  public Map<String, DetachedCharacterSlot> getStayingDetachedCharacters() {
    Map<String, DetachedCharacterSlot> staying = new HashMap<>(detachedCharacters);
    staying.values().removeIf(detached -> detached.getVisual().isRemoveOnComplete());
    return staying;
  }

  /** Returns the slot with the expression it will have once its move has ended. */
  private CharacterSlot withPendingExpression(CharacterPosition position, CharacterSlot slot) {
    PendingExpressionSwitch pending = pendingExpressionSwitches.get(position);
    if (pending == null || !pending.matches(slot)) return slot;
    return new CharacterSlot(slot.getCharacterId(), pending.expression, slot.getLayerOrder(), slot.getDisplaySlot());
  }

  /** Whether the player can pick a choice now. */
  public boolean isChoiceAvailable(Choice choice) {
    if (choice == null || !choice.isEnabled()) return false;
    String condition = choice.getCondition();
    if (condition == null || condition.isBlank()) return true;
    try {
      return VnConditionEvaluator.evaluate(condition, variables);
    } catch (IllegalArgumentException e) {
      WarnOnce.warn("A choice cannot be picked, because its condition '" + condition + "' is not valid: " + e.getMessage());
      return false;
    }
  }

  public Map<String, DetachedCharacterSlot> getDetachedCharacters() {
    return Collections.unmodifiableMap(detachedCharacters);
  }

  /**
   * Returns a character that has lost its position on stage to another one but is still shown where a
   * timeline moved it, or {@code null} if this isn't the case.
   */
  public DetachedCharacterSlot getDetachedCharacter(String characterId) {
    String key = stateKey(characterId, null);
    return key.isEmpty() ? null : detachedCharacters.get(key);
  }

  /** Like {@link #getDetachedCharacter(String)}, for a named display slot. */
  public DetachedCharacterSlot getDetachedCharacter(String characterId, String displaySlot) {
    String key = stateKey(characterId, displaySlot);
    return key.isEmpty() ? null : detachedCharacters.get(key);
  }

  /** Like {@link #getDetachedCharacter(String)}, for a named display slot with any character. */
  public DetachedCharacterSlot getDetachedDisplaySlot(String displaySlot) {
    String key = stateKey(null, displaySlot);
    return key.isEmpty() ? null : detachedCharacters.get(key);
  }

  /**
   * Shows a character at once. See {@link #showCharacter(CharacterPosition, String, String, Integer,
   * String)}.
   */
  public void showCharacter(CharacterPosition position, String characterId, String expression) {
    showCharacter(position, characterId, expression, null);
  }

  /**
   * Shows a character at once. See {@link #showCharacter(CharacterPosition, String, String, Integer,
   * String)}.
   */
  public void showCharacter(CharacterPosition position, String characterId, String expression, Integer layerOrder) {
    showCharacter(position, characterId, expression, layerOrder, null);
  }

  /**
   * Shows a character at once, replacing whoever is at the position. If it was elsewhere, it leaves there.
   *
   * @param position where to show it, or {@code null} for its last position
   * @param expression expression, or blank for {@code neutral}
   * @param layerOrder drawing order, higher in front; {@code null} for the current or default one
   * @param displaySlot named slot of a display preset, or {@code null}
   */
  public void showCharacter(CharacterPosition position,
                            String characterId,
                            String expression,
                            Integer layerOrder,
                            String displaySlot) {
    timelineAppearances.remove(normalizeCharacterId(characterId));
    String normalizedSlot = normalizeDisplaySlotId(displaySlot);
    CharacterPosition baseTarget = fallbackPositionFor(characterId, position);
    CharacterPosition target = displayPositionFor(baseTarget, normalizedSlot);
    String resolvedExpression = normalizeExpression(expression, "neutral");
    CharacterPosition existingPos = findTargetPosition(characterId, normalizedSlot);
    CharacterSlot existingSlot = existingPos == null ? null : visibleCharacters.get(existingPos);
    int resolvedLayerOrder = resolveLayerOrder(baseTarget, layerOrder, existingSlot != null ? existingSlot.getLayerOrder() : null);
    removeConflictingSlots(characterId, normalizedSlot, target);
    detachedCharacters.remove(stateKey(characterId, normalizedSlot));
    if (normalizedSlot.isEmpty()) {
      detachTimelineDisplacedOccupant(target, characterId, normalizedSlot);
    }
    clearVisibleSlotState(target);
    visibleCharacters.put(target, new CharacterSlot(characterId, resolvedExpression, resolvedLayerOrder, normalizedSlot));
    pendingExpressionSwitches.remove(target);
    expressionTransitions.remove(stateKey(characterId, normalizedSlot));
    CharacterVisual visual = ensureCharacterVisual(target);
    visual.setImmediate(1.0, 0.0, 0.0);
    if (normalizedSlot.isEmpty() && isCharacterGlobalPositionEnabled(characterId)) {
      characterDefinedPositions.put(characterId, baseTarget);
    }
  }

  /**
   * Shows a character that a timeline had moved away before another one took its position. Used when loading or
   * rolling back, after the other characters are shown and before their timeline poses are applied.
   *
   * @param position position the character had before it was moved away
   * @param expression expression, or blank for {@code neutral}
   * @param layerOrder drawing order, higher in front; {@code null} for the default one
   * @param displaySlot named slot of a display preset, or {@code null}
   */
  public void restoreDetachedCharacter(CharacterPosition position,
                                       String characterId,
                                       String expression,
                                       Integer layerOrder,
                                       String displaySlot) {
    String slotId = normalizeDisplaySlotId(displaySlot);
    CharacterPosition base = position.getBasePosition();
    CharacterVisual visual = new CharacterVisual();
    visual.setImmediate(1.0, 0.0, 0.0);
    detachedCharacters.put(stateKey(characterId, slotId), new DetachedCharacterSlot(
        displayPositionFor(base, slotId),
        new CharacterSlot(characterId, normalizeExpression(expression, "neutral"),
            resolveLayerOrder(base, layerOrder, null), slotId),
        visual));
  }

  /** Removes the character at a position at once. */
  public void hideCharacter(CharacterPosition position) {
    removeSlot(position);
  }

  /**
   * Removes a character at once.
   *
   * @param characterId the character; may be blank with a slot
   * @param displaySlot named slot to clear, or {@code null}
   */
  public void hideCharacter(String characterId, String displaySlot) {
    String key = stateKey(characterId, displaySlot);
    if (key.isEmpty()) return;
    CharacterPosition position = findTargetPosition(characterId, displaySlot);
    if (position != null) {
      removeSlot(position);
      return;
    }
    detachedCharacters.remove(key);
    expressionTransitions.remove(key);
    timelineDisplacements.remove(key);
    timelineTransforms.remove(key);
    timelineAppearances.remove(key);
  }

  /** Removes all characters at once, with everything timelines did to them. */
  public void clearAllCharacters() {
    visibleCharacters.clear();
    detachedCharacters.clear();
    characterVisuals.clear();
    pendingExpressionSwitches.clear();
    expressionTransitions.clear();
    eyeFocusRequests.clear();
    timelineDisplacements.clear();
    timelineTransforms.clear();
    timelineAppearances.clear();
  }

  /** Shows or moves a character with the default animation. */
  public void showCharacterAnimated(CharacterPosition position, String characterId, String expression) {
    showCharacterAnimated(position, characterId, expression, null);
  }

  /** Shows or moves a character with the default animation. */
  public void showCharacterAnimated(CharacterPosition position, String characterId, String expression, Integer layerOrder) {
    showCharacterAnimated(position, characterId, expression, layerOrder, null, 0);
  }

  /**
   * Shows or moves a character. See {@link #showCharacterAnimated(CharacterPosition, String, String, Integer,
   * Easing.Type, long, String, long)}.
   */
  public void showCharacterAnimated(CharacterPosition position, String characterId, String expression,
                                     Integer layerOrder, Easing.Type easingType, long customDurationMs) {
    showCharacterAnimated(position, characterId, expression, layerOrder, easingType, customDurationMs, null);
  }

  /**
   * Shows or moves a character. See {@link #showCharacterAnimated(CharacterPosition, String, String, Integer,
   * Easing.Type, long, String, long)}.
   */
  public void showCharacterAnimated(CharacterPosition position,
                                    String characterId,
                                    String expression,
                                    Integer layerOrder,
                                    Easing.Type easingType,
                                    long customDurationMs,
                                    String displaySlot) {
    showCharacterAnimated(
        position,
        characterId,
        expression,
        layerOrder,
        easingType,
        customDurationMs,
        displaySlot,
        -1L);
  }

  /**
   * Shows a character with an entrance or, if it is already on stage, moves it.
   *
   * @param position where it goes, or {@code null} for its last position
   * @param expression expression, or blank to keep the current one
   * @param layerOrder drawing order, higher in front; {@code null} for the current or default one
   * @param easingType course of the movement, or {@code null} for the default
   * @param customDurationMs duration in milliseconds; 0 or less for the default
   * @param displaySlot named slot of a display preset, or {@code null}
   * @param expressionDurationMs duration of an expression change in milliseconds; negative for the default
   */
  public void showCharacterAnimated(CharacterPosition position,
                                    String characterId,
                                    String expression,
                                    Integer layerOrder,
                                    Easing.Type easingType,
                                    long customDurationMs,
                                    String displaySlot,
                                    long expressionDurationMs) {
    timelineAppearances.remove(normalizeCharacterId(characterId));
    String normalizedSlot = normalizeDisplaySlotId(displaySlot);
    CharacterPosition baseTarget = fallbackPositionFor(characterId, position);
    CharacterPosition target = displayPositionFor(baseTarget, normalizedSlot);
    CharacterPosition existingPos = findTargetPosition(characterId, normalizedSlot);
    CharacterSlot existingSlot = existingPos == null ? null : visibleCharacters.get(existingPos);
    String fallbackExpression = existingSlot != null
        ? withPendingExpression(existingPos, existingSlot).getExpression()
        : "neutral";
    String resolvedExpression = normalizeExpression(expression, fallbackExpression);
    long resolvedExpressionDurationMs = expressionDurationMs >= 0L
        ? expressionDurationMs
        : DEFAULT_EXPRESSION_TRANSITION_MS;
    int resolvedLayerOrder = resolveLayerOrder(baseTarget, layerOrder, existingSlot != null ? existingSlot.getLayerOrder() : null);

    if (existingPos != null && existingSlot != null && existingPos.equals(target)) {
      updateVisibleSlotExpression(target, existingSlot, resolvedExpression, resolvedLayerOrder,
          resolvedExpressionDurationMs, null);
      pendingExpressionSwitches.remove(target);
      CharacterVisual visual = ensureCharacterVisual(target);
      if (visual.isRemoveOnComplete()) {
        visual.startReturning(customDurationMs > 0 ? customDurationMs : CHARACTER_TWEEN_MS, easingType);
      }
      if (normalizedSlot.isEmpty() && isCharacterGlobalPositionEnabled(characterId)) {
        characterDefinedPositions.put(characterId, baseTarget);
      }
      return;
    }

    if (isCharacterGlobalPositionEnabled(characterId) && existingPos != null && existingSlot != null && !existingPos.equals(target)) {
      // Move the same sprite between slots, then fade expression if needed.
      long moveDur = customDurationMs > 0 ? customDurationMs : CHARACTER_MOVE_MS;
      String movingExpression = normalizeExpression(existingSlot.getExpression(), resolvedExpression);
      CharacterVisual before = ensureCharacterVisual(existingPos);
      VnCharacterSlide slide = before.slideFrom(existingPos, settledPose(existingSlot, before));
      removeSlot(existingPos);
      visibleCharacters.put(target, new CharacterSlot(characterId, movingExpression, resolvedLayerOrder, normalizedSlot));
      CharacterVisual visual = ensureCharacterVisual(target);
      visual.startAnimation(
          1.0, 1.0, before.getOffsetX(), 0.0, before.getOffsetY(), 0.0, moveDur, false, easingType);
      visual.setSlide(slide, 1.0);
      pendingExpressionSwitches.remove(target);
      if (!resolvedExpression.equals(movingExpression)) {
        pendingExpressionSwitches.put(target, new PendingExpressionSwitch(
            characterId,
            normalizedSlot,
            resolvedExpression,
            moveDur,
            resolvedExpressionDurationMs,
            null));
      }
      if (normalizedSlot.isEmpty()) {
        characterDefinedPositions.put(characterId, baseTarget);
      }
      return;
    }

    long tweenDur = customDurationMs > 0 ? customDurationMs : CHARACTER_TWEEN_MS;
    removeConflictingSlots(characterId, normalizedSlot, target);
    detachedCharacters.remove(stateKey(characterId, normalizedSlot));
    if (normalizedSlot.isEmpty()) {
      detachTimelineDisplacedOccupant(target, characterId, normalizedSlot);
    }
    clearVisibleSlotState(target);
    visibleCharacters.put(target, new CharacterSlot(characterId, resolvedExpression, resolvedLayerOrder, normalizedSlot));
    pendingExpressionSwitches.remove(target);
    expressionTransitions.remove(stateKey(characterId, normalizedSlot));
    CharacterVisual visual = ensureCharacterVisual(target);
    double startX = entranceOffsetX(target);
    visual.startAnimation(0.0, 1.0, startX, 0.0, 0.0, 0.0, tweenDur, false, easingType);
    if (normalizedSlot.isEmpty() && isCharacterGlobalPositionEnabled(characterId)) {
      characterDefinedPositions.put(characterId, baseTarget);
    }
  }

  /**
   * Moves the character in a named display slot. See {@link #moveDisplaySlotAnimated(String,
   * CharacterPosition, String, Easing.Type, long, long)}.
   */
  public boolean moveDisplaySlotAnimated(String displaySlot,
                                         CharacterPosition position,
                                         String expression,
                                         Easing.Type easingType,
                                         long customDurationMs) {
    return moveDisplaySlotAnimated(displaySlot, position, expression, easingType, customDurationMs, -1L);
  }

  /**
   * Moves the character in a named display slot.
   *
   * @param expression expression to change to, or {@code null} to keep the current one
   * @param easingType course of the movement, or {@code null} for the default
   * @param customDurationMs duration in milliseconds; 0 or less for the default
   * @param expressionDurationMs duration of the expression change in milliseconds; negative for the default
   * @return whether there was a character in the slot
   */
  public boolean moveDisplaySlotAnimated(String displaySlot,
                                         CharacterPosition position,
                                         String expression,
                                         Easing.Type easingType,
                                         long customDurationMs,
                                         long expressionDurationMs) {
    CharacterPosition existingPos = findDisplaySlotPosition(displaySlot);
    CharacterSlot existingSlot = existingPos == null ? null : visibleCharacters.get(existingPos);
    if (existingSlot == null) return false;
    showCharacterAnimated(position,
        existingSlot.getCharacterId(),
        expression,
        null,
        easingType,
        customDurationMs,
        existingSlot.getDisplaySlot(),
        expressionDurationMs);
    return true;
  }

  /** Fades out the character at a position. It is removed when the animation ends. */
  public void hideCharacterAnimated(CharacterPosition position) {
    if (position == null || !visibleCharacters.containsKey(position)) return;
    CharacterVisual visual = ensureCharacterVisual(position);
    visual.startLeaving(entranceOffsetX(position));
  }

  /** Fades out a character. It is removed when the animation ends. */
  public void hideCharacterAnimated(String characterId) {
    hideCharacterAnimated(characterId, null);
  }

  /**
   * Fades out a character. It is removed when the animation ends.
   *
   * @param characterId the character; may be blank with a slot
   * @param displaySlot named slot to clear, or {@code null}
   */
  public void hideCharacterAnimated(String characterId, String displaySlot) {
    String id = normalizeCharacterId(characterId);
    String slot = normalizeDisplaySlotId(displaySlot);
    if (id.isEmpty() && slot.isEmpty()) return;
    CharacterPosition position = findTargetPosition(id, slot);
    if (position != null) {
      hideCharacterAnimated(position);
      return;
    }
    DetachedCharacterSlot detached = detachedCharacters.get(stateKey(id, slot));
    if (detached == null) return;
    CharacterVisual visual = detached.getVisual();
    visual.startLeaving(entranceOffsetX(detached.getBasePosition()));
  }

  /** Fades out the character in a named display slot. */
  public void hideDisplaySlotAnimated(String displaySlot) {
    hideCharacterAnimated(null, displaySlot);
  }

  /** Returns the animation state at a position, or {@code null} if there is none. */
  public CharacterVisual getCharacterVisual(CharacterPosition position) {
    return characterVisuals.get(position);
  }

  /** Returns the animation state at a position, creating it if necessary. */
  public CharacterVisual getOrCreateCharacterVisual(CharacterPosition position) {
    return ensureCharacterVisual(position);
  }

  /**
   * Moves all character animations on and removes the characters that have left.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateCharacterAnimations(long deltaMs) {
    if (!characterVisuals.isEmpty()) {
      var it = characterVisuals.entrySet().iterator();
      while (it.hasNext()) {
        var entry = it.next();
        CharacterVisual visual = entry.getValue();
        visual.update(deltaMs);
        if (visual.isFinished() && visual.isRemoveOnComplete()) {
          CharacterSlot slot = visibleCharacters.remove(entry.getKey());
          pendingExpressionSwitches.remove(entry.getKey());
          if (slot != null) {
            String key = stateKey(slot);
            expressionTransitions.remove(key);
            eyeFocusRequests.remove(slot.getCharacterId());
            detachedCharacters.remove(key);
            timelineDisplacements.remove(key);
            timelineTransforms.remove(key);
            timelineAppearances.remove(key);
          }
          it.remove();
        }
      }
    }

    if (!detachedCharacters.isEmpty()) {
      var it = detachedCharacters.entrySet().iterator();
      while (it.hasNext()) {
        var entry = it.next();
        CharacterVisual visual = entry.getValue().getVisual();
        visual.update(deltaMs);
        if (visual.isFinished() && visual.isRemoveOnComplete()) {
          CharacterSlot slot = entry.getValue().getSlot();
          if (slot != null) eyeFocusRequests.remove(slot.getCharacterId());
          expressionTransitions.remove(entry.getKey());
          timelineDisplacements.remove(entry.getKey());
          timelineTransforms.remove(entry.getKey());
          timelineAppearances.remove(entry.getKey());
          it.remove();
        }
      }
    }

    if (!expressionTransitions.isEmpty()) {
      var it = expressionTransitions.entrySet().iterator();
      while (it.hasNext()) {
        var entry = it.next();
        String stateKey = entry.getKey();
        ExpressionTransition transition = entry.getValue();
        if (findStateKeyPosition(stateKey) == null && !detachedCharacters.containsKey(stateKey)) {
          it.remove();
          continue;
        }
        transition.update(deltaMs);
        if (transition.isFinished()) {
          it.remove();
        }
      }
    }

    // Start delayed expression swaps after advancing transitions that were
    // already active at the beginning of this frame. A newly-started
    // crossfade must not consume the movement frame's entire delta.
    if (!pendingExpressionSwitches.isEmpty()) {
      var it = pendingExpressionSwitches.entrySet().iterator();
      while (it.hasNext()) {
        var entry = it.next();
        CharacterPosition position = entry.getKey();
        PendingExpressionSwitch pending = entry.getValue();
        if (!pending.tick(deltaMs)) continue;

        CharacterSlot slot = visibleCharacters.get(position);
        if (slot == null || !pending.matches(slot)) {
          it.remove();
          continue;
        }
        updateVisibleSlotExpression(position, slot, pending.expression, slot.getLayerOrder(),
            pending.transitionDurationMs, pending.easingType);
        it.remove();
      }
    }
  }

  /** Sets whether a character keeps its position when it is shown again later. */
  public void setCharacterGlobalPositionEnabled(String characterId, boolean enabled) {
    if (characterId == null || characterId.isBlank()) return;
    String id = characterId.trim();
    if (enabled) {
      globalPositionCharacters.add(id);
      CharacterPosition current = findCharacterPosition(id);
      if (current != null) characterDefinedPositions.put(id, current);
    } else {
      globalPositionCharacters.remove(id);
      characterDefinedPositions.remove(id);
    }
  }

  public boolean isCharacterGlobalPositionEnabled(String characterId) {
    if (characterId == null || characterId.isBlank()) return false;
    return globalPositionCharacters.contains(characterId.trim());
  }

  /** Returns a copy of the ids of the characters that keep their positions. */
  public Set<String> getGlobalPositionCharactersSnapshot() {
    return new HashSet<>(globalPositionCharacters);
  }

  /** Returns a copy of the remembered positions by character id. */
  public Map<String, CharacterPosition> getCharacterDefinedPositionsSnapshot() {
    return new HashMap<>(characterDefinedPositions);
  }

  /** Replaces the remembered positions, for example when loading a save. {@code null} means none. */
  public void setGlobalPositionState(Set<String> globalCharacters, Map<String, CharacterPosition> definedPositions) {
    globalPositionCharacters.clear();
    characterDefinedPositions.clear();

    if (globalCharacters != null) {
      for (String id : globalCharacters) {
        if (id != null && !id.isBlank()) {
          globalPositionCharacters.add(id.trim());
        }
      }
    }

    if (definedPositions != null) {
      for (var entry : definedPositions.entrySet()) {
        String id = entry.getKey();
        CharacterPosition position = entry.getValue();
        if (id == null || id.isBlank() || position == null) continue;
        characterDefinedPositions.put(id.trim(), position);
      }
    }
  }

  /** Sets where a character appears if it is shown without a position. */
  public void setCharacterDefinedPosition(String characterId, CharacterPosition position) {
    if (characterId == null || characterId.isBlank() || position == null) return;
    characterDefinedPositions.put(characterId.trim(), position);
  }

  /**
   * Returns where a character appears if it is shown without a position, or {@code null} if nothing is
   * remembered.
   */
  public CharacterPosition getCharacterDefinedPosition(String characterId) {
    if (characterId == null || characterId.isBlank()) return null;
    return characterDefinedPositions.get(characterId.trim());
  }

  /** Returns where a character stands, or {@code null} if it isn't at any position. */
  public CharacterPosition getCharacterPosition(String characterId) {
    return findCharacterPosition(characterId);
  }

  /**
   * Returns where a character stands.
   *
   * @param displaySlot named slot to look in, or {@code null}
   */
  public CharacterPosition getCharacterPosition(String characterId, String displaySlot) {
    return findTargetPosition(characterId, displaySlot);
  }

  /** Returns the position of a named display slot, or {@code null} if nobody is in it. */
  public CharacterPosition getDisplaySlotPosition(String displaySlot) {
    return findDisplaySlotPosition(displaySlot);
  }

  /** Returns the drawing order of a character, or 0 if it isn't on stage. */
  public int getCharacterLayerOrder(String characterId) {
    CharacterPosition position = findCharacterPosition(characterId);
    CharacterSlot slot = position == null ? null : visibleCharacters.get(position);
    if (slot == null) {
      DetachedCharacterSlot detached = getDetachedCharacter(characterId);
      slot = detached == null ? null : detached.getSlot();
    }
    return slot == null ? 0 : slot.getLayerOrder();
  }

  /** Returns how far finished timelines moved a character, or {@code null} if they didn't. */
  public TimelineDisplacement getTimelineDisplacement(String characterId) {
    if (characterId == null || characterId.isBlank()) return null;
    return timelineDisplacements.get(characterId.trim());
  }

  /**
   * Where finished timelines left the character. It has no value for a direction in which a running timeline
   * still moves the character, because the recorded displacement is already the end of that movement.
   */
  public TimelineDisplacement getSettledTimelineDisplacement(String characterId) {
    TimelineDisplacement displacement = getTimelineDisplacement(characterId);
    if (displacement == null) return null;
    boolean settledX = displacement.hasX() && !isMovedByRunningTimeline(characterId, TimelineData.Property.X);
    boolean settledY = displacement.hasY() && !isMovedByRunningTimeline(characterId, TimelineData.Property.Y);
    return new TimelineDisplacement(displacement.getX(), displacement.getY(), settledX, settledY);
  }

  private boolean isMovedByRunningTimeline(String characterId, TimelineData.Property direction) {
    for (TimelineRunner runner : activeTimelines) {
      if (runner.isFinished()) continue;
      for (TimelineData.Track track : runner.getTimeline().getTracks()) {
        if (track != null && track.getEntityName() != null && track.hasKeyframes(direction)
            && track.getEntityName().trim().equals(characterId.trim())) {
          return true;
        }
      }
    }
    return false;
  }

  /** What timelines did to each character, as it will be once the running timelines have finished. */
  public Map<String, VnTimelinePose> getFinalTimelinePoses() {
    Map<String, TimelineTransform> currentTransforms = new HashMap<>(timelineTransforms);
    Map<String, TimelineAppearance> currentAppearances = new HashMap<>(timelineAppearances);
    Map<String, VnTimelinePose> poses = new HashMap<>();
    try {
      for (TimelineRunner runner : activeTimelines) {
        if (!runner.isFinished()) runner.reportLastFrame();
      }
      Set<String> characterIds = new HashSet<>(timelineDisplacements.keySet());
      characterIds.addAll(timelineTransforms.keySet());
      characterIds.addAll(timelineAppearances.keySet());
      for (String id : characterIds) poses.put(id, timelinePose(id));
    } finally {
      timelineTransforms.clear();
      timelineTransforms.putAll(currentTransforms);
      timelineAppearances.clear();
      timelineAppearances.putAll(currentAppearances);
    }
    return poses;
  }

  private VnTimelinePose timelinePose(String id) {
    TimelineDisplacement moved = timelineDisplacements.get(id);
    TimelineTransform transform = timelineTransforms.get(id);
    TimelineAppearance appearance = timelineAppearances.getOrDefault(id, TimelineAppearance.USUAL);
    return new VnTimelinePose(
        moved != null && moved.hasX() ? moved.getX() : null,
        moved != null && moved.hasY() ? moved.getY() : null,
        transform != null && transform.hasScaleX() ? transform.getScaleX() : null,
        transform != null && transform.hasScaleY() ? transform.getScaleY() : null,
        transform != null && transform.hasRotation() ? transform.getRotationDeg() : null,
        transform != null && transform.hasPivotX() ? transform.getPivotX() : null,
        transform != null && transform.hasPivotY() ? transform.getPivotY() : null,
        appearance.alpha(),
        appearance.visible(),
        appearance.effects());
  }

  /** Puts characters back as timelines had left them. Show the characters first, because showing resets this. */
  public void applyTimelinePoses(Map<String, VnTimelinePose> poses) {
    poses.forEach((id, pose) -> {
      recordTimelineDisplacement(id, orZero(pose.x()), orZero(pose.y()), pose.x() != null, pose.y() != null);
      recordTimelineTransform(id, 0.0, 0.0, false, false,
          orZero(pose.scaleX()), orZero(pose.scaleY()), pose.scaleX() != null, pose.scaleY() != null,
          orZero(pose.rotationDeg()), pose.rotationDeg() != null,
          orZero(pose.pivotX()), orZero(pose.pivotY()), pose.pivotX() != null, pose.pivotY() != null);
      if (pose.alpha() < 1.0) recordTimelineAlpha(id, pose.alpha());
      if (!pose.visible()) recordTimelineVisibility(id, false);
      if (!pose.effects().isEmpty()) recordTimelineEffects(id, pose.effects());
    });
  }

  private static double orZero(Double value) {
    return value == null ? 0.0 : value;
  }

  /**
   * Remembers how far a timeline moved a character, so that it stays there.
   *
   * @param x horizontal distance from its position in pixels
   * @param y vertical distance from its position in pixels
   * @param hasX whether {@code x} is set; if not, the earlier value is kept
   * @param hasY whether {@code y} is set; if not, the earlier value is kept
   */
  public void recordTimelineDisplacement(String characterId, double x, double y, boolean hasX, boolean hasY) {
    String id = normalizeCharacterId(characterId);
    if (id.isEmpty() || (!hasX && !hasY)) return;

    TimelineDisplacement existing = timelineDisplacements.get(id);
    double resolvedX = existing != null ? existing.getX() : 0.0;
    double resolvedY = existing != null ? existing.getY() : 0.0;
    boolean resolvedHasX = existing != null && existing.hasX();
    boolean resolvedHasY = existing != null && existing.hasY();

    if (hasX && Double.isFinite(x)) {
      resolvedX = x;
      resolvedHasX = true;
    }
    if (hasY && Double.isFinite(y)) {
      resolvedY = y;
      resolvedHasY = true;
    }
    timelineDisplacements.put(id, new TimelineDisplacement(resolvedX, resolvedY, resolvedHasX, resolvedHasY));
    recordTimelineTransform(
        id,
        resolvedX,
        resolvedY,
        resolvedHasX,
        resolvedHasY,
        1.0,
        1.0,
        false,
        false,
        0.0,
        false,
        0.5,
        1.0,
        false,
        false);
  }

  /** Returns what finished timelines changed about a character, or {@code null} if nothing. */
  public TimelineTransform getTimelineTransform(String characterId) {
    if (characterId == null || characterId.isBlank()) return null;
    return timelineTransforms.get(characterId.trim());
  }

  /**
   * Remembers what a timeline changed about a character, so that it stays that way. Values whose flag is
   * {@code false} keep their earlier state.
   *
   * @param x horizontal distance from its position in pixels
   * @param y vertical distance from its position in pixels
   * @param rotationDeg rotation in degrees
   * @param pivotX horizontal center of rotation as a fraction of the sprite's width
   * @param pivotY vertical center of rotation as a fraction of the sprite's height
   */
  public void recordTimelineTransform(
      String characterId,
      double x,
      double y,
      boolean hasX,
      boolean hasY,
      double scaleX,
      double scaleY,
      boolean hasScaleX,
      boolean hasScaleY,
      double rotationDeg,
      boolean hasRotation,
      double pivotX,
      double pivotY,
      boolean hasPivotX,
      boolean hasPivotY) {
    String id = normalizeCharacterId(characterId);
    if (id.isEmpty() || (!hasX && !hasY && !hasScaleX && !hasScaleY && !hasRotation && !hasPivotX && !hasPivotY)) {
      return;
    }

    TimelineTransform existing = timelineTransforms.get(id);
    double resolvedX = existing != null ? existing.getX() : 0.0;
    double resolvedY = existing != null ? existing.getY() : 0.0;
    double resolvedScaleX = existing != null ? existing.getScaleX() : 1.0;
    double resolvedScaleY = existing != null ? existing.getScaleY() : 1.0;
    double resolvedRotation = existing != null ? existing.getRotationDeg() : 0.0;
    double resolvedPivotX = existing != null ? existing.getPivotX() : 0.5;
    double resolvedPivotY = existing != null ? existing.getPivotY() : 1.0;
    boolean resolvedHasX = existing != null && existing.hasX();
    boolean resolvedHasY = existing != null && existing.hasY();
    boolean resolvedHasScaleX = existing != null && existing.hasScaleX();
    boolean resolvedHasScaleY = existing != null && existing.hasScaleY();
    boolean resolvedHasRotation = existing != null && existing.hasRotation();
    boolean resolvedHasPivotX = existing != null && existing.hasPivotX();
    boolean resolvedHasPivotY = existing != null && existing.hasPivotY();

    if (hasX && Double.isFinite(x)) {
      resolvedX = x;
      resolvedHasX = true;
    }
    if (hasY && Double.isFinite(y)) {
      resolvedY = y;
      resolvedHasY = true;
    }
    if (hasScaleX && Double.isFinite(scaleX)) {
      resolvedScaleX = scaleX;
      resolvedHasScaleX = true;
    }
    if (hasScaleY && Double.isFinite(scaleY)) {
      resolvedScaleY = scaleY;
      resolvedHasScaleY = true;
    }
    if (hasRotation && Double.isFinite(rotationDeg)) {
      resolvedRotation = rotationDeg;
      resolvedHasRotation = true;
    }
    if (hasPivotX && Double.isFinite(pivotX)) {
      resolvedPivotX = pivotX;
      resolvedHasPivotX = true;
    }
    if (hasPivotY && Double.isFinite(pivotY)) {
      resolvedPivotY = pivotY;
      resolvedHasPivotY = true;
    }

    timelineTransforms.put(id, new TimelineTransform(
        resolvedX,
        resolvedY,
        resolvedHasX,
        resolvedHasY,
        resolvedScaleX,
        resolvedScaleY,
        resolvedHasScaleX,
        resolvedHasScaleY,
        resolvedRotation,
        resolvedHasRotation,
        resolvedPivotX,
        resolvedPivotY,
        resolvedHasPivotX,
        resolvedHasPivotY));
  }

  /** How opaque timelines have made the whole character, from 0 (hidden) to 1. Showing the character resets it. */
  public double getTimelineOpacity(String characterId) {
    TimelineAppearance appearance = timelineAppearances.get(normalizeCharacterId(characterId));
    if (appearance == null) return 1.0;
    return appearance.visible() ? appearance.alpha() : 0.0;
  }

  /** The blur, colors, matrix and depth that timelines gave the whole character. Showing the character resets them. */
  public VnTimelineEffects getTimelineEffects(String characterId) {
    TimelineAppearance appearance = timelineAppearances.get(normalizeCharacterId(characterId));
    return appearance == null ? VnTimelineEffects.NONE : appearance.effects();
  }

  /** Replaces the effects that timelines gave the whole character. */
  public void recordTimelineEffects(String characterId, VnTimelineEffects effects) {
    String id = normalizeCharacterId(characterId);
    if (id.isEmpty()) return;
    TimelineAppearance existing = timelineAppearances.getOrDefault(id, TimelineAppearance.USUAL);
    timelineAppearances.put(id, new TimelineAppearance(existing.alpha(), existing.visible(), effects));
  }

  /** Records the transparency a timeline gave the whole character. */
  public void recordTimelineAlpha(String characterId, double alpha) {
    String id = normalizeCharacterId(characterId);
    if (id.isEmpty() || !Double.isFinite(alpha)) return;
    TimelineAppearance existing = timelineAppearances.getOrDefault(id, TimelineAppearance.USUAL);
    timelineAppearances.put(id, new TimelineAppearance(Scalars.clamp01(alpha), existing.visible(), existing.effects()));
  }

  /** Records whether a timeline hid the whole character. */
  public void recordTimelineVisibility(String characterId, boolean visible) {
    String id = normalizeCharacterId(characterId);
    if (id.isEmpty()) return;
    TimelineAppearance existing = timelineAppearances.getOrDefault(id, TimelineAppearance.USUAL);
    timelineAppearances.put(id, new TimelineAppearance(existing.alpha(), visible, existing.effects()));
  }

  /** Returns the expression a character shows, or {@code null} if it isn't on stage. */
  public String getCharacterExpression(String characterId) {
    return getCharacterExpression(characterId, null);
  }

  /**
   * Returns the expression a character shows, or {@code null} if it isn't on stage.
   *
   * @param displaySlot named slot to look in, or {@code null}
   */
  public String getCharacterExpression(String characterId, String displaySlot) {
    CharacterPosition position = findTargetPosition(characterId, displaySlot);
    CharacterSlot slot = position == null ? null : visibleCharacters.get(position);
    if (slot == null) {
      DetachedCharacterSlot detached = getDetachedCharacter(characterId, displaySlot);
      slot = detached == null ? null : detached.getSlot();
    }
    return slot == null ? null : slot.getExpression();
  }

  /**
   * Changes a character's expression with the default crossfade.
   *
   * @return whether the character is on stage
   */
  public boolean setCharacterExpression(String characterId, String expression) {
    return setCharacterExpression(characterId, expression, DEFAULT_EXPRESSION_TRANSITION_MS);
  }

  /**
   * Changes a character's expression.
   *
   * @param transitionDurationMs duration of the crossfade in milliseconds
   * @return whether the character is on stage
   */
  public boolean setCharacterExpression(String characterId, String expression, long transitionDurationMs) {
    return setCharacterExpression(characterId, expression, transitionDurationMs, null);
  }

  /**
   * Changes a character's expression.
   *
   * @param transitionDurationMs duration of the crossfade in milliseconds
   * @param easingType course of the crossfade, or {@code null} for the default
   * @return whether the character is on stage
   */
  public boolean setCharacterExpression(String characterId, String expression, long transitionDurationMs, Easing.Type easingType) {
    return setCharacterExpression(characterId, null, expression, transitionDurationMs, easingType);
  }

  /**
   * Changes a character's expression.
   *
   * @param characterId the character; may be blank with a slot
   * @param displaySlot named slot to change, or {@code null}
   * @param expression expression, or blank for {@code neutral}
   * @param transitionDurationMs duration of the crossfade in milliseconds
   * @param easingType course of the crossfade, or {@code null} for the default
   * @return whether the character is on stage
   */
  public boolean setCharacterExpression(String characterId,
                                        String displaySlot,
                                        String expression,
                                        long transitionDurationMs,
                                        Easing.Type easingType) {
    String id = normalizeCharacterId(characterId);
    String slotId = normalizeDisplaySlotId(displaySlot);
    if (id.isEmpty() && slotId.isEmpty()) return false;
    String resolvedExpression = normalizeExpression(expression, "neutral");

    CharacterPosition position = findTargetPosition(id, slotId);
    if (position != null) {
      CharacterSlot slot = visibleCharacters.get(position);
      if (slot == null) return false;
      updateVisibleSlotExpression(position, slot, resolvedExpression, slot.getLayerOrder(), transitionDurationMs, easingType);
      pendingExpressionSwitches.remove(position);
      ensureCharacterVisual(position);
      return true;
    }

    String key = stateKey(id, slotId);
    DetachedCharacterSlot detached = detachedCharacters.get(key);
    if (detached == null || detached.getSlot() == null) return false;
    CharacterSlot slot = detached.getSlot();
    beginExpressionTransition(stateKey(slot), slot.getCharacterId(), slot.getExpression(), resolvedExpression, transitionDurationMs, easingType);
    detachedCharacters.put(key, new DetachedCharacterSlot(
        detached.getBasePosition(),
        new CharacterSlot(slot.getCharacterId(), resolvedExpression, slot.getLayerOrder(), slot.getDisplaySlot()),
        detached.getVisual()));
    return true;
  }

  /** Returns a character's running expression change, or {@code null} if there is none. */
  public ExpressionTransition getExpressionTransition(String characterId) {
    String key = stateKey(characterId, null);
    if (key.isEmpty()) return null;
    ExpressionTransition transition = expressionTransitions.get(key);
    return transition != null && !transition.isFinished() ? transition : null;
  }

  /** Returns the running expression change of a character on stage, or {@code null} if there is none. */
  public ExpressionTransition getExpressionTransition(CharacterSlot slot) {
    String key = stateKey(slot);
    if (key.isEmpty()) return null;
    ExpressionTransition transition = expressionTransitions.get(key);
    return transition != null && !transition.isFinished() ? transition : null;
  }

  /** Makes a character look at something until this is cleared or replaced. */
  public void setEyeFocusRequest(EyeFocusRequest request) {
    if (request == null || request.characterId().isBlank()) return;
    eyeFocusRequests.put(request.characterId(), request);
  }

  /** Ends what {@link #setEyeFocusRequest} started. */
  public void clearEyeFocusRequest(String characterId) {
    if (characterId == null || characterId.isBlank()) return;
    eyeFocusRequests.remove(characterId.trim());
  }

  /** Returns what a character is looking at, or {@code null} if nothing is set. */
  public EyeFocusRequest getEyeFocusRequest(String characterId) {
    if (characterId == null || characterId.isBlank()) return null;
    return eyeFocusRequests.get(characterId.trim());
  }

  /** Returns a copy of all requests by character id. */
  public Map<String, EyeFocusRequest> getEyeFocusRequestsSnapshot() {
    return new HashMap<>(eyeFocusRequests);
  }

  private CharacterVisual ensureCharacterVisual(CharacterPosition position) {
    return characterVisuals.computeIfAbsent(position, k -> new CharacterVisual());
  }

  private void removeSlot(CharacterPosition position) {
    if (position == null) return;
    CharacterSlot slot = visibleCharacters.get(position);
    visibleCharacters.remove(position);
    characterVisuals.remove(position);
    pendingExpressionSwitches.remove(position);
    if (slot != null) {
      String key = stateKey(slot);
      expressionTransitions.remove(key);
      eyeFocusRequests.remove(slot.getCharacterId());
      detachedCharacters.remove(key);
      timelineDisplacements.remove(key);
      timelineTransforms.remove(key);
      timelineAppearances.remove(key);
    }
  }

  /**
   * Unslotted characters keep legacy one-slot-per-character behavior. Named display slots are
   * independent instances and only replace an older occupant of the same display slot.
   */
  private void removeConflictingSlots(String characterId, String displaySlot, CharacterPosition keepPosition) {
    if (visibleCharacters.isEmpty()) return;
    String normalizedSlot = normalizeDisplaySlotId(displaySlot);
    String normalizedCharacter = normalizeCharacterId(characterId);
    var it = visibleCharacters.entrySet().iterator();
    while (it.hasNext()) {
      var entry = it.next();
      if (entry.getKey().equals(keepPosition)) continue;
      CharacterSlot slot = entry.getValue();
      if (slot == null) continue;
      boolean remove = normalizedSlot.isEmpty()
          ? slot.getDisplaySlot().isEmpty() && !normalizedCharacter.isEmpty() && normalizedCharacter.equals(slot.getCharacterId())
          : normalizedSlot.equals(slot.getDisplaySlot());
      if (!remove) continue;
      clearSlotState(slot);
      characterVisuals.remove(entry.getKey());
      pendingExpressionSwitches.remove(entry.getKey());
      it.remove();
    }
    detachedCharacters.remove(stateKey(characterId, normalizedSlot));
  }

  private CharacterPosition fallbackPositionFor(String characterId, CharacterPosition requested) {
    if (requested != null) return requested.getBasePosition();
    CharacterPosition defined = getCharacterDefinedPosition(characterId);
    return defined != null ? defined : CharacterPosition.CENTER;
  }

  private CharacterPosition findCharacterPosition(String characterId) {
    if (characterId == null || characterId.isBlank()) return null;
    String id = characterId.trim();
    for (var entry : visibleCharacters.entrySet()) {
      CharacterSlot slot = entry.getValue();
      if (slot != null && slot.getDisplaySlot().isEmpty() && id.equals(slot.getCharacterId())) {
        return entry.getKey();
      }
    }
    return null;
  }

  private CharacterPosition findTargetPosition(String characterId, String displaySlot) {
    String slot = normalizeDisplaySlotId(displaySlot);
    return slot.isEmpty() ? findCharacterPosition(characterId) : findDisplaySlotPosition(slot);
  }

  private CharacterPosition findDisplaySlotPosition(String displaySlot) {
    String slotId = normalizeDisplaySlotId(displaySlot);
    if (slotId.isEmpty()) return null;
    for (var entry : visibleCharacters.entrySet()) {
      CharacterSlot slot = entry.getValue();
      if (slot != null && slotId.equals(slot.getDisplaySlot())) {
        return entry.getKey();
      }
    }
    return null;
  }

  private CharacterPosition findStateKeyPosition(String stateKey) {
    if (stateKey == null || stateKey.isBlank()) return null;
    for (var entry : visibleCharacters.entrySet()) {
      CharacterSlot slot = entry.getValue();
      if (slot != null && stateKey.equals(stateKey(slot))) {
        return entry.getKey();
      }
    }
    return null;
  }

  private CharacterPosition displayPositionFor(CharacterPosition basePosition, String displaySlot) {
    String slot = normalizeDisplaySlotId(displaySlot);
    CharacterPosition base = basePosition == null ? CharacterPosition.CENTER : basePosition.getBasePosition();
    return slot.isEmpty() ? base : CharacterPosition.slotted(base, slot);
  }

  private void detachTimelineDisplacedOccupant(CharacterPosition target, String incomingCharacterId, String incomingDisplaySlot) {
    if (target == null) return;
    CharacterSlot occupant = visibleCharacters.get(target);
    if (occupant == null) return;

    String occupantId = stateKey(occupant);
    String incomingId = stateKey(incomingCharacterId, incomingDisplaySlot);
    if (occupantId.isEmpty() || occupantId.equals(incomingId)) return;
    if (!hasTimelineDisplacementAwayFromSlot(occupantId)) return;

    CharacterVisual visual = characterVisuals.get(target);
    detachedCharacters.put(occupantId, new DetachedCharacterSlot(
        target, withPendingExpression(target, occupant), snapshotVisual(visual)));
    visibleCharacters.remove(target);
    characterVisuals.remove(target);
    pendingExpressionSwitches.remove(target);
  }

  private void updateVisibleSlotExpression(
      CharacterPosition position,
      CharacterSlot slot,
      String resolvedExpression,
      int layerOrder,
      long transitionDurationMs,
      Easing.Type easingType) {
    if (slot == null || position == null) return;
    String previousExpression = normalizeExpression(slot.getExpression(), "neutral");
    String nextExpression = normalizeExpression(resolvedExpression, previousExpression);
    visibleCharacters.put(position, new CharacterSlot(slot.getCharacterId(), nextExpression, layerOrder, slot.getDisplaySlot()));
    beginExpressionTransition(stateKey(slot), slot.getCharacterId(), previousExpression, nextExpression, transitionDurationMs, easingType);
  }

  private void beginExpressionTransition(
      String stateKey,
      String characterId,
      String previousExpression,
      String nextExpression,
      long transitionDurationMs,
      Easing.Type easingType) {
    String id = stateKey == null ? "" : stateKey.trim();
    if (id.isEmpty()) return;
    String from = normalizeExpression(previousExpression, "neutral");
    String to = normalizeExpression(nextExpression, from);
    if (transitionDurationMs <= 0L || from.equals(to)) {
      expressionTransitions.remove(id);
      return;
    }
    LayeredCharacterResolver.ExpressionLayerDiff layerDiff = computeExpressionLayerDiff(characterId, from, to);
    expressionTransitions.put(id, new ExpressionTransition(from, to, transitionDurationMs, easingType, layerDiff));
  }

  private LayeredCharacterResolver.ExpressionLayerDiff computeExpressionLayerDiff(
      String characterId, String fromExpression, String toExpression) {
    if (scenario == null || characterId == null || characterId.isBlank()) return null;
    VnCharacter character = scenario.getCharacter(characterId);
    if (character == null) return null;
    List<String> fromLayerIds = character.getExpressionLayerIds(fromExpression);
    List<String> toLayerIds = character.getExpressionLayerIds(toExpression);
    if (fromLayerIds.isEmpty() || toLayerIds.isEmpty()) return null;
    return LayeredCharacterResolver.diffExpressionLayers(fromLayerIds, toLayerIds);
  }

  private boolean hasTimelineDisplacementAwayFromSlot(String characterId) {
    TimelineDisplacement displacement = getTimelineDisplacement(characterId);
    if (displacement == null) return false;
    return (displacement.hasX() && Math.abs(displacement.getX()) >= TIMELINE_SLOT_DETACH_THRESHOLD_PX)
        || (displacement.hasY() && Math.abs(displacement.getY()) >= TIMELINE_SLOT_DETACH_THRESHOLD_PX);
  }

  private CharacterVisual snapshotVisual(CharacterVisual visual) {
    CharacterVisual copy = new CharacterVisual();
    if (visual == null) return copy;
    copy.setImmediate(visual.getAlpha(), visual.getOffsetX(), visual.getOffsetY());
    return copy;
  }

  private String normalizeCharacterId(String characterId) {
    return characterId == null ? "" : characterId.trim();
  }

  public String normalizeDisplaySlotId(String displaySlot) {
    return displaySlot == null ? "" : displaySlot.trim();
  }

  private String stateKey(CharacterSlot slot) {
    return slot == null ? "" : stateKey(slot.getCharacterId(), slot.getDisplaySlot());
  }

  private String stateKey(String characterId, String displaySlot) {
    String slot = normalizeDisplaySlotId(displaySlot);
    if (!slot.isEmpty()) return "slot:" + slot;
    return normalizeCharacterId(characterId);
  }

  private void clearVisibleSlotState(CharacterPosition position) {
    CharacterSlot existing = position == null ? null : visibleCharacters.get(position);
    if (existing != null) clearSlotState(existing);
  }

  private void clearSlotState(CharacterSlot slot) {
    if (slot == null) return;
    String key = stateKey(slot);
    expressionTransitions.remove(key);
    detachedCharacters.remove(key);
    timelineDisplacements.remove(key);
    timelineTransforms.remove(key);
    timelineAppearances.remove(key);
    eyeFocusRequests.remove(slot.getCharacterId());
  }

  private String normalizeExpression(String expression, String fallback) {
    if (expression == null || expression.isBlank()) return fallback == null ? "neutral" : fallback;
    return expression.trim();
  }

  /**
   * What finished timelines did to a character, as it is drawn now. Running timelines are left out, because they
   * go on moving the character by themselves.
   */
  private VnCharacterSlide.Pose settledPose(CharacterSlot slot, CharacterVisual visual) {
    // Timeline changes belong to the character, so moving one of its display slots does not reset them.
    if (!slot.getDisplaySlot().isEmpty()) return VnCharacterSlide.Pose.NONE;
    String id = slot.getCharacterId();
    TimelineDisplacement moved = getSettledTimelineDisplacement(id);
    TimelineTransform transform = getTimelineTransform(id);
    boolean movedX = moved != null && moved.hasX() && !visual.isOffsetX();
    boolean movedY = moved != null && moved.hasY() && !visual.isOffsetY();
    boolean scaledX = transform != null && transform.hasScaleX()
        && !isMovedByRunningTimeline(id, TimelineData.Property.SCALE_X);
    boolean scaledY = transform != null && transform.hasScaleY()
        && !isMovedByRunningTimeline(id, TimelineData.Property.SCALE_Y);
    boolean turned = transform != null && transform.hasRotation()
        && !isMovedByRunningTimeline(id, TimelineData.Property.ROTATION);
    return new VnCharacterSlide.Pose(
        movedX ? moved.getX() : 0.0,
        movedY ? moved.getY() : 0.0,
        scaledX ? transform.getScaleX() : 1.0,
        scaledY ? transform.getScaleY() : 1.0,
        turned ? transform.getRotationDeg() : 0.0,
        transform != null && transform.hasPivotX() ? transform.getPivotX() : 0.5,
        transform != null && transform.hasPivotY() ? transform.getPivotY() : 1.0);
  }

  private double entranceOffsetX(CharacterPosition position) {
    return position.getEntranceOffsetX();
  }

  private int resolveLayerOrder(CharacterPosition position, Integer requestedLayerOrder, Integer fallbackLayerOrder) {
    if (requestedLayerOrder != null) return requestedLayerOrder;
    if (fallbackLayerOrder != null) return fallbackLayerOrder;
    return position != null ? position.getDefaultLayerOrder() : 0;
  }

  /**
   * What a character looks at: a point or another character.
   *
   * @param characterId character whose eyes move
   * @param expression expression whose eye layers are used; blank means {@code neutral}
   * @param targetCharacterId character to look at; empty if a point is given
   * @param targetX horizontal position of the point on the canvas in pixels, or {@code null}
   * @param targetY vertical position of the point on the canvas in pixels, or {@code null}
   * @param durationMs duration in milliseconds
   * @param strength factor for the movement of the eyes
   * @param deadZone distance within which the eyes look straight ahead, as a fraction of the sprite's size
   */
  public record EyeFocusRequest(
      String characterId,
      String expression,
      String targetCharacterId,
      Double targetX,
      Double targetY,
      long durationMs,
      double strength,
      double deadZone
  ) {
    public EyeFocusRequest {
      characterId = characterId == null ? "" : characterId.trim();
      expression = expression == null || expression.isBlank() ? "neutral" : expression.trim();
      targetCharacterId = targetCharacterId == null ? "" : targetCharacterId.trim();
      durationMs = Math.max(0L, durationMs);
      strength = Double.isFinite(strength) ? strength : 1.0;
      deadZone = Double.isFinite(deadZone) ? deadZone : 0.12;
    }

    /** Returns whether both coordinates are set. A point takes precedence over a character. */
    public boolean hasPointTarget() {
      return targetX != null && targetY != null
          && Double.isFinite(targetX)
          && Double.isFinite(targetY);
    }

    public boolean hasCharacterTarget() {
      return targetCharacterId != null && !targetCharacterId.isBlank();
    }
  }

  public boolean isWaitingForInput() { return waitingForInput; }
  public void setWaitingForInput(boolean waiting) { this.waitingForInput = waiting; }

  public int getTextRevealProgress() { return textRevealProgress; }
  public void setTextRevealProgress(int progress) { this.textRevealProgress = progress; }
  public void incrementTextReveal(int amount) { this.textRevealProgress += amount; }

  public void setVariable(String key, Object value) { variables.put(key, value); }
  public Object getVariable(String key) { return variables.get(key); }
  public VnPersistentStore getPersistentStore() { return persistentStore; }

  /** Returns a value shared by all saves of the game, or {@code null} if it isn't set. */
  public Object getPersistentValue(String key) {
    return persistentStore.get(key);
  }

  /** Sets a value that is shared by all saves of the game and saves it to disk. */
  public void setPersistentValue(String key, Object value) {
    persistentStore.put(key, value);
    syncPersistentVariableMirror();
  }

  /** Removes a value shared by all saves of the game. */
  public void removePersistentValue(String key) {
    persistentStore.remove(key);
    syncPersistentVariableMirror();
  }

  /**
   * Adds to a number shared by all saves of the game.
   *
   * @return the new value
   */
  public double addPersistentValue(String key, double delta) {
    double result = persistentStore.add(key, delta);
    syncPersistentVariableMirror();
    return result;
  }

  public DialoguePresentationMode getDialoguePresentationMode() {
    return DialoguePresentationMode.fromVariable(variables.get(VAR_DIALOGUE_PRESENTATION_MODE));
  }

  public void setDialoguePresentationMode(DialoguePresentationMode mode) {
    DialoguePresentationMode resolved = mode == null ? DialoguePresentationMode.STANDARD : mode;
    variables.put(VAR_DIALOGUE_PRESENTATION_MODE, resolved.token());
  }

  public void resetDialoguePresentationMode() {
    setDialoguePresentationMode(DialoguePresentationMode.STANDARD);
  }

  /** Returns where a character's speech bubble goes. {@code AUTO} if nothing is set. */
  public BubbleAnchor getBubbleAnchorPreference(String characterId) {
    if (characterId == null || characterId.isBlank()) return BubbleAnchor.AUTO;
    return BubbleAnchor.fromVariable(variables.get(VAR_BUBBLE_ANCHOR_PREFIX + characterId.trim()));
  }

  /** Sets where a character's speech bubble goes. {@code null} means {@code AUTO}. */
  public void setBubbleAnchorPreference(String characterId, BubbleAnchor anchor) {
    if (characterId == null || characterId.isBlank()) return;
    String key = VAR_BUBBLE_ANCHOR_PREFIX + characterId.trim();
    BubbleAnchor resolved = anchor == null ? BubbleAnchor.AUTO : anchor;
    if (resolved == BubbleAnchor.AUTO) {
      variables.remove(key);
    } else {
      variables.put(key, resolved.token());
    }
  }

  /** Returns how far a character's speech bubble is moved horizontally. */
  public double getBubbleOffsetXPreference(String characterId) {
    return readBubbleOffset(characterId, VAR_BUBBLE_OFFSET_X_PREFIX);
  }

  /** Returns how far a character's speech bubble is moved vertically. */
  public double getBubbleOffsetYPreference(String characterId) {
    return readBubbleOffset(characterId, VAR_BUBBLE_OFFSET_Y_PREFIX);
  }

  /** Sets how far a character's speech bubble is moved from its normal place. */
  public void setBubbleOffsetPreference(String characterId, double x, double y) {
    if (characterId == null || characterId.isBlank()) return;
    String id = characterId.trim();
    variables.put(VAR_BUBBLE_OFFSET_X_PREFIX + id, x);
    variables.put(VAR_BUBBLE_OFFSET_Y_PREFIX + id, y);
  }

  /** Puts a character's speech bubble back in its normal place. */
  public void clearBubblePlacementPreference(String characterId) {
    if (characterId == null || characterId.isBlank()) return;
    String id = characterId.trim();
    variables.remove(VAR_BUBBLE_ANCHOR_PREFIX + id);
    variables.remove(VAR_BUBBLE_OFFSET_X_PREFIX + id);
    variables.remove(VAR_BUBBLE_OFFSET_Y_PREFIX + id);
  }

  /**
   * Goes to a label without running the step there. Does nothing if there is no such label. Use {@link
   * VnScene#jumpToLabel} to continue the story there.
   *
   * @return whether the label exists
   */
  public boolean jumpToLabel(String label) {
    Integer index = scenario == null ? null : scenario.getLabelIndex(label);
    if (index == null) return false;
    currentNodeIndex = index;
    return true;
  }

  /** Returns whether the story is at its end, or there is no scenario. */
  public boolean isScenarioComplete() {
    if (scenario == null) return true;
    VnNode node = getCurrentNode();
    return node == null || node.getType() == VnNodeType.END;
  }

  public VnHistory getHistory() { return history; }
  public VnSettings getSettings() { return settings; }

  public boolean isSkipMode() { return skipMode; }
  public void setSkipMode(boolean skip) { this.skipMode = skip; }

  public boolean isAutoPlayMode() { return autoPlayMode; }
  public void setAutoPlayMode(boolean auto) { this.autoPlayMode = auto; }

  public long getAutoPlayTimer() { return autoPlayTimer; }
  public void setAutoPlayTimer(long timer) { this.autoPlayTimer = timer; }
  public void incrementAutoPlayTimer(long delta) { this.autoPlayTimer += delta; }
  public void resetAutoPlayTimer() { this.autoPlayTimer = 0; }

  public boolean isNodeRead(int nodeIndex) { return readNodes.contains(nodeIndex); }
  /** Remembers that the player has seen a node, which lets it be skipped. */
  public void markNodeAsRead(int nodeIndex) {
    Integer node = nodeIndex;
    if (readNodes.add(node)) readNodeChain = readNodeChain.plus(node);
  }

  public VnTransition getActiveTransition() { return activeTransition; }
  /** Starts a visual transition from the current background. */
  public void setActiveTransition(VnTransition transition) { 
    this.activeTransition = transition;
    this.transitionStartTime = System.currentTimeMillis();
    this.transitionPausedAt = 0L;
    this.previousBackgroundIdDuringTransition = this.currentBackgroundId;
  }
  public void clearActiveTransition() {
    this.activeTransition = null;
    this.transitionPausedAt = 0L;
  }
  
  public long getTransitionStartTime() { return transitionStartTime; }
  /** Returns how much of the transition is over, 0 through 1. 1 if there is none. */
  public float getTransitionProgress() {
    if (activeTransition == null) return 1.0f;
    long now = transitionPausedAt > 0L ? transitionPausedAt : System.currentTimeMillis();
    long elapsed = now - transitionStartTime;
    return Math.min(1.0f, elapsed / (float) activeTransition.getDurationMs());
  }

  /** Stops the running transition while the game is paused. */
  public void pauseVisualClock() {
    if (activeTransition != null && transitionPausedAt == 0L) {
      transitionPausedAt = System.currentTimeMillis();
    }
  }

  /** Lets a transition go on after {@link #pauseVisualClock()} from where it stopped. */
  public void resumeVisualClock() {
    if (transitionPausedAt <= 0L) return;
    transitionStartTime += Math.max(0L, System.currentTimeMillis() - transitionPausedAt);
    transitionPausedAt = 0L;
  }

  public String getPreviousBackgroundIdDuringTransition() { return previousBackgroundIdDuringTransition; }
  public void clearPreviousBackgroundIdDuringTransition() { this.previousBackgroundIdDuringTransition = null; }

  public boolean isUiHidden() { return uiHidden; }
  public void setUiHidden(boolean hidden) { this.uiHidden = hidden; }
  public void toggleUiHidden() { this.uiHidden = !this.uiHidden; }

  public boolean isHistoryOverlayShown() { return historyOverlayShown; }
  public void setHistoryOverlayShown(boolean shown) { this.historyOverlayShown = shown; }
  public void toggleHistoryOverlay() { this.historyOverlayShown = !this.historyOverlayShown; }

  public int getHistoryScroll() { return Math.max(0, historyScroll); }
  public void clearHistoryScroll() { this.historyScroll = 0; }
  /**
   * Scrolls the history. It isn't limited at its far end.
   *
   * @param delta lines to scroll, positive towards older ones
   */
  public void scrollHistoryByLines(int delta) {
    this.historyScroll = Math.max(0, this.historyScroll + delta);
  }

  // Save slot overlay
  public boolean isSaveSlotOverlayShown() { return saveSlotOverlayShown; }
  public void setSaveSlotOverlayShown(boolean shown) { this.saveSlotOverlayShown = shown; }
  /**
   * Opens the save slots with the first one selected.
   *
   * @param isSaveMode {@code true} to save, {@code false} to load
   */
  public void showSaveSlotOverlay(boolean isSaveMode) {
    this.saveSlotOverlayShown = true;
    this.saveSlotOverlayIsSaveMode = isSaveMode;
    this.saveSlotSelected = 0;
  }
  public void hideSaveSlotOverlay() { this.saveSlotOverlayShown = false; }
  public boolean isSaveSlotOverlaySaveMode() { return saveSlotOverlayIsSaveMode; }
  public int getSaveSlotSelected() { return saveSlotSelected; }
  /** Selects a save slot, 0 through 9. */
  public void setSaveSlotSelected(int slot) { this.saveSlotSelected = Math.max(0, Math.min(9, slot)); }
  /** Moves the selection. It wraps around at both ends. */
  public void moveSaveSlotSelection(int delta) {
    int newSlot = saveSlotSelected + delta;
    if (newSlot < 0) newSlot = 9;
    if (newSlot > 9) newSlot = 0;
    this.saveSlotSelected = newSlot;
  }

  public String getHudMessage() { return hudMessage; }
  public long getHudMessageExpireAt() { return hudMessageExpireAt; }
  /**
   * Shows a message over the story, replacing the current one. Variables in it are filled in now.
   *
   * @param durationMs duration in milliseconds, measured in real time
   */
  public void showHudMessage(String message, long durationMs) {
    this.hudMessage = VnTextFormatter.format(message, variables);
    this.hudMessageExpireAt = System.currentTimeMillis() + Math.max(0, durationMs);
  }

  /**
   * Shakes the screen, weaker towards the end.
   *
   * @param intensity largest movement in pixels
   */
  public void triggerScreenShake(float intensity, long durationMs) {
    this.screenShakeIntensity = Math.max(0f, intensity);
    this.screenShakeDurationMs = Math.max(0L, durationMs);
    this.screenShakeRemainingMs = this.screenShakeDurationMs;
  }

  /** Returns how strongly the screen shakes now, or 0 if it doesn't. */
  public float getScreenShakeMagnitude() {
    if (screenShakeRemainingMs <= 0 || screenShakeDurationMs <= 0) return 0f;
    float t = screenShakeRemainingMs / (float) screenShakeDurationMs;
    return screenShakeIntensity * t;
  }

  /**
   * Covers the screen with a color that fades away. The color channels range from 0 through 1.
   *
   * @param strength opacity at the start
   */
  public void triggerFlash(float r, float g, float b, float strength, long durationMs) {
    this.flashR = Scalars.clamp01(r);
    this.flashG = Scalars.clamp01(g);
    this.flashB = Scalars.clamp01(b);
    this.flashStrength = Math.max(0f, strength);
    this.flashDurationMs = Math.max(0L, durationMs);
    this.flashRemainingMs = this.flashDurationMs;
  }

  /** Returns the opacity of the flash now, or 0 if there is none. */
  public float getFlashAlpha() {
    if (flashRemainingMs <= 0 || flashDurationMs <= 0) return 0f;
    float t = flashRemainingMs / (float) flashDurationMs;
    return flashStrength * t;
  }

  public float getFlashR() { return flashR; }
  public float getFlashG() { return flashG; }
  public float getFlashB() { return flashB; }

  /**
   * Moves the shake and flash on.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateScreenEffects(long deltaMs) {
    if (screenShakeRemainingMs > 0) {
      screenShakeRemainingMs = Math.max(0L, screenShakeRemainingMs - deltaMs);
    }
    if (flashRemainingMs > 0) {
      flashRemainingMs = Math.max(0L, flashRemainingMs - deltaMs);
    }
  }

  // ── Particle effects ──────────────────────────────────────────────────
  private VnParticleCommand activeParticleCommand;
  private long activeParticleRemainingMs = 0L;

  public VnParticleCommand getActiveParticleCommand() { return activeParticleCommand; }
  public long getActiveParticleRemainingMs() { return activeParticleRemainingMs; }

  /** Starts a particle effect, or ends the current one if {@code null}. */
  public void setActiveParticleCommand(VnParticleCommand cmd) {
    this.activeParticleCommand = cmd;
    this.activeParticleRemainingMs = cmd == null ? 0L : cmd.getDurationMs();
  }

  /**
   * Continues a particle effect after a load or rollback.
   *
   * @param cmd the effect, or {@code null} for none
   * @param remainingMs what is left of its duration in milliseconds; ignored for an effect without an end
   */
  public void restoreParticleEffect(VnParticleCommand cmd, long remainingMs) {
    setActiveParticleCommand(cmd);
    if (activeParticleRemainingMs > 0L && remainingMs > 0L) {
      activeParticleRemainingMs = Math.min(activeParticleRemainingMs, remainingMs);
    }
  }

  public void clearParticleEffect() {
    this.activeParticleCommand = null;
    this.activeParticleRemainingMs = 0L;
  }

  /**
   * Counts down the duration of the particle effect and ends it when it is over. An effect with a duration of
   * 0 has no end.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateParticleEffect(long deltaMs) {
    if (activeParticleCommand == null || activeParticleRemainingMs <= 0L) return;
    activeParticleRemainingMs = Math.max(0L, activeParticleRemainingMs - Math.max(0L, deltaMs));
    if (activeParticleRemainingMs <= 0L) {
      activeParticleCommand = null;
    }
  }

  public Map<String, Object> getVariables() { return variables; }
  /** Returns the id of the stage lighting in use, or {@code null} if there is none. */
  public String getActiveStagePresetId() {
    Object value = variables.get(VAR_ACTIVE_STAGE_PRESET_ID);
    return value == null ? null : String.valueOf(value);
  }
  /** Sets the stage lighting. A blank id switches it off. */
  public void setActiveStagePresetId(String stagePresetId) {
    if (stagePresetId == null || stagePresetId.isBlank()) {
      variables.remove(VAR_ACTIVE_STAGE_PRESET_ID);
    } else {
      variables.put(VAR_ACTIVE_STAGE_PRESET_ID, stagePresetId.trim());
    }
  }
  /** Replaces all story variables, for example when loading a save. {@code null} means none. */
  public void setVariables(Map<String, Object> vars) {
    this.variables.clear();
    if (vars != null) this.variables.putAll(vars);
    syncPersistentVariableMirror();
  }

  public Object getRpgState() { return rpgState; }
  public void setRpgState(Object rpgState) { this.rpgState = rpgState; }

  /** Returns a copy of the indexes of the nodes the player has seen. */
  public Set<Integer> getReadNodes() { return new HashSet<>(readNodes); }
  public void setReadNodes(Set<Integer> read) {
    this.readNodes.clear();
    if (read != null) this.readNodes.addAll(read);
    this.readNodeChain = ReadNodeChain.of(this.readNodes);
  }

  /** Returns the read nodes without copying them. */
  public ReadNodeChain getReadNodeChain() { return readNodeChain; }

  /** Goes back to the nodes that had been read when the chain was taken from this state. */
  public void setReadNodeChain(ReadNodeChain chain) {
    this.readNodes.clear();
    this.readNodes.addAll(chain.toSet());
    this.readNodeChain = chain;
  }

  // --- Call stack for CALL/RETURN subroutine support ---

  /**
   * Remembers where to return after a call.
   *
   * @param returnIndex index of the node to continue with
   */
  public void pushCallStack(int returnIndex) {
    callStack.add(returnIndex);
  }

  /**
   * Removes the last return position.
   *
   * @return its node index, or -1 if there is none
   */
  public int popCallStack() {
    if (callStack.isEmpty()) return -1;
    return callStack.remove(callStack.size() - 1);
  }

  public boolean hasCallStack() {
    return !callStack.isEmpty();
  }

  public int getCallStackDepth() {
    return callStack.size();
  }

  public void clearCallStack() {
    callStack.clear();
  }

  /** Returns a copy of the return positions, the latest last. */
  public List<Integer> getCallStackSnapshot() {
    return new ArrayList<>(callStack);
  }

  public void setCallStack(List<Integer> stack) {
    callStack.clear();
    if (stack != null) callStack.addAll(stack);
  }

  // --- Rollback system ---

  public VnRollbackStack getRollbackStack() {
    return rollbackStack;
  }

  /**
   * Remembers the current state so that the player can go back to it.
   *
   * @param speaker speaker of the line being shown
   * @param text the line
   */
  public void captureRollbackState(String speaker, String text) {
    rollbackStack.capture(this, speaker, text);
  }

  /** Returns whether there is an earlier line to go back to. */
  public boolean canRollback() {
    return rollbackStack.canRollback(currentNodeIndex);
  }

  /** Returns whether the player has gone back and can go forward again. */
  public boolean canRollforward() {
    return rollbackStack.canRollforward();
  }

  /** A character on stage. */
  public static class CharacterSlot {
    private final String characterId;
    private final String expression;
    private final int layerOrder;
    private final String displaySlot;

    public CharacterSlot(String characterId, String expression) {
      this(characterId, expression, 0);
    }

    public CharacterSlot(String characterId, String expression, int layerOrder) {
      this(characterId, expression, layerOrder, null);
    }

    public CharacterSlot(String characterId, String expression, int layerOrder, String displaySlot) {
      this.characterId = characterId;
      this.expression = expression;
      this.layerOrder = layerOrder;
      this.displaySlot = displaySlot == null ? "" : displaySlot.trim();
    }

    public String getCharacterId() { return characterId; }
    public String getExpression() { return expression; }
    public int getLayerOrder() { return layerOrder; }
    public String getDisplaySlot() { return displaySlot; }
  }

  /** A character that has lost its position to another one but is still shown where a timeline moved it. */
  public static class DetachedCharacterSlot {
    private final CharacterPosition basePosition;
    private final CharacterSlot slot;
    private final CharacterVisual visual;

    public DetachedCharacterSlot(CharacterPosition basePosition, CharacterSlot slot, CharacterVisual visual) {
      this.basePosition = basePosition == null ? CharacterPosition.CENTER : basePosition;
      this.slot = slot;
      this.visual = visual == null ? new CharacterVisual() : visual;
    }

    public CharacterPosition getBasePosition() { return basePosition; }
    public CharacterSlot getSlot() { return slot; }
    public CharacterVisual getVisual() { return visual; }
  }

  /** How far timelines moved a character from its position, in pixels. */
  public static class TimelineDisplacement {
    private final double x;
    private final double y;
    private final boolean hasX;
    private final boolean hasY;

    public TimelineDisplacement(double x, double y, boolean hasX, boolean hasY) {
      this.x = Double.isFinite(x) ? x : 0.0;
      this.y = Double.isFinite(y) ? y : 0.0;
      this.hasX = hasX;
      this.hasY = hasY;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public boolean hasX() { return hasX; }
    public boolean hasY() { return hasY; }
  }

  /**
   * What timelines changed about a character's position, size and rotation. Each value has a flag that tells
   * whether it was set.
   */
  public static class TimelineTransform {
    private final double x;
    private final double y;
    private final boolean hasX;
    private final boolean hasY;
    private final double scaleX;
    private final double scaleY;
    private final boolean hasScaleX;
    private final boolean hasScaleY;
    private final double rotationDeg;
    private final boolean hasRotation;
    private final double pivotX;
    private final double pivotY;
    private final boolean hasPivotX;
    private final boolean hasPivotY;

    public TimelineTransform(
        double x,
        double y,
        boolean hasX,
        boolean hasY,
        double scaleX,
        double scaleY,
        boolean hasScaleX,
        boolean hasScaleY,
        double rotationDeg,
        boolean hasRotation,
        double pivotX,
        double pivotY,
        boolean hasPivotX,
        boolean hasPivotY) {
      this.x = Double.isFinite(x) ? x : 0.0;
      this.y = Double.isFinite(y) ? y : 0.0;
      this.hasX = hasX;
      this.hasY = hasY;
      this.scaleX = Double.isFinite(scaleX) ? scaleX : 1.0;
      this.scaleY = Double.isFinite(scaleY) ? scaleY : 1.0;
      this.hasScaleX = hasScaleX;
      this.hasScaleY = hasScaleY;
      this.rotationDeg = Double.isFinite(rotationDeg) ? rotationDeg : 0.0;
      this.hasRotation = hasRotation;
      this.pivotX = Double.isFinite(pivotX) ? pivotX : 0.5;
      this.pivotY = Double.isFinite(pivotY) ? pivotY : 1.0;
      this.hasPivotX = hasPivotX;
      this.hasPivotY = hasPivotY;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public boolean hasX() { return hasX; }
    public boolean hasY() { return hasY; }
    public double getScaleX() { return scaleX; }
    public double getScaleY() { return scaleY; }
    public boolean hasScaleX() { return hasScaleX; }
    public boolean hasScaleY() { return hasScaleY; }
    public double getRotationDeg() { return rotationDeg; }
    public boolean hasRotation() { return hasRotation; }
    public double getPivotX() { return pivotX; }
    public double getPivotY() { return pivotY; }
    public boolean hasPivotX() { return hasPivotX; }
    public boolean hasPivotY() { return hasPivotY; }
  }

  private record TimelineAppearance(double alpha, boolean visible, VnTimelineEffects effects) {
    static final TimelineAppearance USUAL = new TimelineAppearance(1.0, true, VnTimelineEffects.NONE);
  }

  /** The animation of a character as it enters, moves or leaves. Offsets are in pixels. */
  public static class CharacterVisual {
    private static final double MIN_OFFSET = 1e-6;

    private double alpha = 1.0;
    private double offsetX = 0.0;
    private double offsetY = 0.0;
    private double startAlpha = 1.0;
    private double endAlpha = 1.0;
    private double startOffsetX = 0.0;
    private double startOffsetY = 0.0;
    private double endOffsetX = 0.0;
    private double endOffsetY = 0.0;
    private long durationMs = 1;
    private long elapsedMs = 0;
    private boolean animating = false;
    private boolean removeOnComplete = false;
    private Easing.Type easingType = null;
    private VnCharacterSlide slide = null;
    private double slideStart = 0.0;
    /** The part of the slide that is still ahead, from 1 at the start to 0 at the end. */
    private double slideLeft = 0.0;

    public double getAlpha() { return alpha; }
    public double getOffsetX() { return offsetX; }
    public double getOffsetY() { return offsetY; }
    public boolean isRemoveOnComplete() { return removeOnComplete; }
    public boolean isFinished() { return !animating; }
    public boolean isOffsetX() { return Math.abs(offsetX) > MIN_OFFSET; }
    public boolean isOffsetY() { return Math.abs(offsetY) > MIN_OFFSET; }

    /**
     * How far a slide from another position still keeps the character from {@code target}, its new position.
     *
     * @param coordinate where a position is on the screen, horizontally or vertically
     */
    public double getSlideDistance(CharacterPosition target, ToDoubleFunction<CharacterPosition> coordinate) {
      return slide == null || target == null ? 0.0 : slideLeft * slide.distanceFrom(target, coordinate);
    }

    /** What is left of the changes that timelines had made before the character started to slide. */
    public TimelineTransform getSlideTransform() {
      if (slide == null) return null;
      VnCharacterSlide.Pose pose = slide.pose().remaining(slideLeft);
      return new TimelineTransform(pose.x(), pose.y(), true, true, pose.scaleX(), pose.scaleY(), true, true,
          pose.rotationDeg(), true, pose.pivotX(), pose.pivotY(), true, true);
    }

    private VnCharacterSlide slideFrom(CharacterPosition position, VnCharacterSlide.Pose pose) {
      return slide == null
          ? VnCharacterSlide.from(position, pose)
          : slide.interruptedAt(position, slideLeft, pose);
    }

    private void setSlide(VnCharacterSlide slide, double left) {
      this.slide = slide;
      slideStart = left;
      slideLeft = left;
    }

    /** Fades the character out while it moves to {@code endOffsetX}. A slide that is not over yet still ends. */
    private void startLeaving(double endOffsetX) {
      VnCharacterSlide unfinished = slide;
      double left = slideLeft;
      startAnimation(alpha, 0.0, offsetX, endOffsetX, offsetY, 0.0, CHARACTER_TWEEN_MS, true);
      setSlide(unfinished, left);
    }

    /** Undoes {@link #startLeaving} from wherever the character is now. */
    private void startReturning(long durationMs, Easing.Type easingType) {
      VnCharacterSlide unfinished = slide;
      double left = slideLeft;
      startAnimation(alpha, 1.0, offsetX, 0.0, offsetY, 0.0, durationMs, false, easingType);
      setSlide(unfinished, left);
    }

    /** Moves the character. An animation that is still running stops moving it, but finishes its fade. */
    public void setOffsetX(double offsetX) {
      this.offsetX = offsetX;
      startOffsetX = offsetX;
      endOffsetX = offsetX;
    }

    /** Like {@link #setOffsetX}, for the vertical direction. */
    public void setOffsetY(double offsetY) {
      this.offsetY = offsetY;
      startOffsetY = offsetY;
      endOffsetY = offsetY;
    }
    public void setAlpha(double alpha) { this.alpha = alpha; }

    /** Ends any animation and sets the values. */
    public void setImmediate(double alpha, double offsetX, double offsetY) {
      this.alpha = alpha;
      this.offsetX = offsetX;
      this.offsetY = offsetY;
      this.animating = false;
      this.removeOnComplete = false;
      setSlide(null, 0.0);
    }

    /** Starts an animation with the default easing. */
    public void startAnimation(double startAlpha, double endAlpha,
                               double startOffsetX, double endOffsetX,
                               double startOffsetY, double endOffsetY,
                               long durationMs, boolean removeOnComplete) {
      startAnimation(startAlpha, endAlpha, startOffsetX, endOffsetX, startOffsetY, endOffsetY, durationMs, removeOnComplete, null);
    }

    /**
     * Starts an animation, replacing one that is still running.
     *
     * @param durationMs duration in milliseconds, at least 1
     * @param removeOnComplete whether the character leaves the stage at the end
     * @param easingType course of the animation, or {@code null} for the default
     */
    public void startAnimation(double startAlpha, double endAlpha,
                               double startOffsetX, double endOffsetX,
                               double startOffsetY, double endOffsetY,
                               long durationMs, boolean removeOnComplete,
                               Easing.Type easingType) {
      this.startAlpha = startAlpha;
      this.endAlpha = endAlpha;
      this.startOffsetX = startOffsetX;
      this.endOffsetX = endOffsetX;
      this.startOffsetY = startOffsetY;
      this.endOffsetY = endOffsetY;
      this.durationMs = Math.max(1L, durationMs);
      this.elapsedMs = 0L;
      this.animating = true;
      this.removeOnComplete = removeOnComplete;
      this.easingType = easingType;
      this.alpha = startAlpha;
      this.offsetX = startOffsetX;
      this.offsetY = startOffsetY;
      setSlide(null, 0.0);
    }

    /**
     * Moves the animation on.
     *
     * @param deltaMs time passed in milliseconds
     */
    public void update(long deltaMs) {
      if (!animating) return;
      elapsedMs += deltaMs;
      if (elapsedMs >= durationMs) {
        elapsedMs = durationMs;
      }
      double t = elapsedMs / (double) durationMs;
      double k = Easing.apply(easingType != null ? easingType : Easing.Type.EASE_OUT_QUAD, t);
      alpha = lerp(startAlpha, endAlpha, k);
      offsetX = lerp(startOffsetX, endOffsetX, k);
      offsetY = lerp(startOffsetY, endOffsetY, k);
      slideLeft = slideStart * (1.0 - k);
      if (elapsedMs >= durationMs) {
        setSlide(null, 0.0);
        animating = false;
        alpha = endAlpha;
        offsetX = endOffsetX;
        offsetY = endOffsetY;
      }
    }

    private double lerp(double a, double b, double t) {
      return a + (b - a) * t;
    }
  }

  /** A crossfade between two expressions. */
  public static class ExpressionTransition {
    private final String fromExpression;
    private final String toExpression;
    private final long durationMs;
    private final Easing.Type easingType;
    private final LayeredCharacterResolver.ExpressionLayerDiff layerDiff;
    private long elapsedMs = 0L;

    private ExpressionTransition(String fromExpression, String toExpression, long durationMs, Easing.Type easingType) {
      this(fromExpression, toExpression, durationMs, easingType, null);
    }

    private ExpressionTransition(String fromExpression, String toExpression, long durationMs, Easing.Type easingType,
        LayeredCharacterResolver.ExpressionLayerDiff layerDiff) {
      this.fromExpression = fromExpression == null || fromExpression.isBlank() ? "neutral" : fromExpression.trim();
      this.toExpression = toExpression == null || toExpression.isBlank() ? "neutral" : toExpression.trim();
      this.durationMs = Math.max(1L, durationMs);
      this.easingType = easingType;
      this.layerDiff = layerDiff;
    }

    public String getFromExpression() { return fromExpression; }
    public String getToExpression() { return toExpression; }
    /** Per-layer diff between the from/to expressions, or {@code null} when the character has no layer data. */
    public LayeredCharacterResolver.ExpressionLayerDiff getLayerDiff() { return layerDiff; }
    public boolean isFinished() { return elapsedMs >= durationMs; }

    /** Returns how much of the crossfade is over, with easing applied. */
    public double getProgress() {
      double raw = elapsedMs / (double) durationMs;
      double clamped = Math.max(0.0, Math.min(1.0, raw));
      return Easing.apply(easingType != null ? easingType : Easing.Type.EASE_OUT_QUAD, clamped);
    }

    private void update(long deltaMs) {
      elapsedMs = Math.min(durationMs, elapsedMs + Math.max(0L, deltaMs));
    }

    /** Returns whether this crossfade leads to the given expression. */
    public boolean appliesTo(String expression) {
      return toExpression.equals(expression);
    }
  }

  private static class PendingExpressionSwitch {
    private final String characterId;
    private final String displaySlot;
    private final String expression;
    private final long transitionDurationMs;
    private final Easing.Type easingType;
    private long remainingMs;

    private PendingExpressionSwitch(String characterId,
                                    String displaySlot,
                                    String expression,
                                    long delayMs,
                                    long transitionDurationMs,
                                    Easing.Type easingType) {
      this.characterId = characterId;
      this.displaySlot = displaySlot == null ? "" : displaySlot.trim();
      this.expression = expression == null || expression.isBlank() ? "neutral" : expression.trim();
      this.transitionDurationMs = Math.max(0L, transitionDurationMs);
      this.easingType = easingType;
      this.remainingMs = Math.max(1L, delayMs);
    }

    private boolean tick(long deltaMs) {
      remainingMs = Math.max(0L, remainingMs - Math.max(0L, deltaMs));
      return remainingMs <= 0L;
    }

    private boolean matches(CharacterSlot slot) {
      if (slot == null) return false;
      String slotId = slot.getDisplaySlot() == null ? "" : slot.getDisplaySlot().trim();
      return characterId.equals(slot.getCharacterId()) && displaySlot.equals(slotId);
    }
  }

  // --- Timeline runner management ---

  public void addTimelineRunner(TimelineRunner runner) {
    if (runner != null) activeTimelines.add(runner);
  }

  /**
   * Moves all running timelines on and removes those that have finished.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateTimelineRunners(long deltaMs) {
    if (activeTimelines.isEmpty()) return;
    List<TimelineRunner> snapshot = new ArrayList<>(activeTimelines);
    List<TimelineRunner> finished = new ArrayList<>();
    for (TimelineRunner runner : snapshot) {
      if (runner == null) continue;
      runner.update(deltaMs);
      if (runner.isFinished()) finished.add(runner);
    }
    activeTimelines.removeAll(finished);
  }

  public boolean hasActiveTimelines() {
    return !activeTimelines.isEmpty();
  }

  /** Stops every running timeline except the given ones. */
  public void keepOnlyTimelines(java.util.Collection<TimelineRunner> runners) {
    activeTimelines.retainAll(runners);
  }

  public List<TimelineRunner> getActiveTimelines() {
    return activeTimelines;
  }

  /** Returns an unmodifiable view of the open screens, the topmost last. */
  public List<VnOverlayScreenSpec> getOverlayScreens() {
    return java.util.Collections.unmodifiableList(overlayScreens);
  }

  public boolean hasOverlayScreen(String id) {
    if (id == null || id.isBlank()) return false;
    for (VnOverlayScreenSpec screen : overlayScreens) {
      if (screen != null && id.trim().equals(screen.getId())) return true;
    }
    return false;
  }

  public boolean hasOverlayScreens() {
    return !overlayScreens.isEmpty();
  }

  /** Returns whether an open screen keeps the player from using the story. */
  public boolean hasModalOverlayScreen() {
    for (int i = overlayScreens.size() - 1; i >= 0; i--) {
      VnOverlayScreenSpec screen = overlayScreens.get(i);
      if (screen != null && screen.isModal()) return true;
    }
    return false;
  }

  /** Returns the topmost open screen, or {@code null} if there is none. */
  public VnOverlayScreenSpec getTopOverlayScreen() {
    return overlayScreens.isEmpty() ? null : overlayScreens.get(overlayScreens.size() - 1);
  }

  /** Opens a screen on top, replacing one with the same id. */
  public void showOverlayScreen(VnOverlayScreenSpec screen) {
    showOverlayScreen(screen, -1);
  }

  /** Opens a screen from a VNS command. The source lets saves refer to the game's own screen definition. */
  public void showOverlayScreen(VnOverlayScreenSpec screen, int sourceNode) {
    if (screen == null) return;
    hideOverlayScreen(screen.getId());
    overlayScreens.add(screen);
    if (sourceNode >= 0) overlaySources.put(screen.getId(), sourceNode);
  }

  /** The command that opened this screen, or -1 for a screen opened outside VNS. */
  public int getOverlaySourceNode(String id) {
    return overlaySources.getOrDefault(id, -1);
  }

  /** Closes a screen without a result. */
  public void hideOverlayScreen(String id) {
    if (id == null || id.isBlank()) return;
    overlaySources.remove(id.trim());
    overlayScreens.removeIf(screen -> screen != null && id.trim().equals(screen.getId()));
  }

  public void clearOverlayScreens() {
    overlayScreens.clear();
    overlaySources.clear();
  }

  /** Replaces the grouping and clears the old branch's screens and short effects before restoring screens. */
  public void restoreStageEffects(Map<String, String> groups) {
    dynamicGroups.clear();
    dynamicGroups.putAll(groups);
    clearOverlayScreens();
    clearActiveTransition();
    clearPreviousBackgroundIdDuringTransition();
    triggerScreenShake(0f, 0);
    triggerFlash(1f, 1f, 1f, 0f, 0);
  }

  /**
   * Closes a screen and stores its result in its return variable and in {@code screen.return}.
   *
   * @param id the screen, or blank for the topmost one
   * @param returnValue the result; {@code null} counts as empty
   */
  public void returnOverlayScreen(String id, String returnValue) {
    VnOverlayScreenSpec target = null;
    if (id != null && !id.isBlank()) {
      for (int i = overlayScreens.size() - 1; i >= 0; i--) {
        VnOverlayScreenSpec screen = overlayScreens.get(i);
        if (screen != null && id.trim().equals(screen.getId())) {
          target = screen;
          break;
        }
      }
    } else {
      target = getTopOverlayScreen();
    }
    if (target == null) return;
    String returnKey = target.getReturnKey();
    if (returnKey != null && !returnKey.isBlank()) {
      variables.put(returnKey, returnValue == null ? "" : returnValue);
      variables.put("screen.return", returnValue == null ? "" : returnValue);
    }
    hideOverlayScreen(target.getId());
  }

  /** Closes the topmost screen. One that was called returns an empty result. */
  public void dismissTopOverlayScreen() {
    VnOverlayScreenSpec top = getTopOverlayScreen();
    if (top == null) return;
    if (top.isCallScreen()) {
      returnOverlayScreen(top.getId(), "");
    } else {
      hideOverlayScreen(top.getId());
    }
  }

  /**
   * Moves the timers of the open screens on. Screens whose time is up or whose condition no longer holds are
   * closed with their timer action.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateOverlayScreens(long deltaMs) {
    if (overlayScreens.isEmpty()) return;
    List<VnOverlayScreenSpec> expired = new ArrayList<>();
    for (VnOverlayScreenSpec screen : overlayScreens) {
      if (screen instanceof VnReactiveOverlayScreenSpec reactive && !reactive.isVisibleNow()) {
        expired.add(screen);
        continue;
      }
      if (screen != null && screen.tick(deltaMs)) expired.add(screen);
    }
    for (VnOverlayScreenSpec screen : expired) {
      String action = screen.getTimerAction() == null ? "hide" : screen.getTimerAction().trim().toLowerCase(Locale.ROOT);
      if ("return".equals(action)) {
        returnOverlayScreen(screen.getId(), screen.getTimerTarget());
      } else {
        hideOverlayScreen(screen.getId());
      }
    }
  }

  private double readBubbleOffset(String characterId, String prefix) {
    if (characterId == null || characterId.isBlank()) return 0.0;
    Object value = variables.get(prefix + characterId.trim());
    if (value instanceof Number n) return n.doubleValue();
    if (value instanceof String s) {
      return WarnOnce.number(s, 0.0, prefix + characterId.trim());
    }
    return 0.0;
  }

  private void syncPersistentVariableMirror() {
    for (String key : mirroredPersistentVariables) {
      variables.remove(key);
    }
    mirroredPersistentVariables.clear();
    for (Map.Entry<String, Object> entry : persistentStore.snapshot().entrySet()) {
      String key = entry.getKey();
      if (key == null || key.isBlank()) continue;
      String mirrorKey = "persistent." + key.trim();
      mirroredPersistentVariables.add(mirrorKey);
      variables.put(mirrorKey, entry.getValue());
    }
  }
}
