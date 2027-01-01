package com.jvn.core.vn;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.localization.Localization;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.rollback.VnRollbackEntry;
import com.jvn.core.vn.text.TextParser;

/**
 * Scene implementation for visual novel gameplay.
 * Uses an iterative command loop for node processing with support for:
 * - Rollback/forward navigation
 * - CALL/RETURN subroutine execution
 * - Explicit node types (SHOW, HIDE, WAIT, AUDIO, TRANSITION)
 */
public class VnScene implements Scene {
  private static final int INSTANT_BUDGET = 1000;
  private static final int MAX_BATCHES = 100;
  private int pendingBatches;
  private java.util.function.IntPredicate breakpoint;
  private java.util.function.IntPredicate nodeBreakpoint;
  private java.util.function.Consumer<Choice> choiceObserver;
  private Runnable historyObserver;
  private boolean pausedBeforeNode;
  private boolean stopAtNextNode;
  private static final Logger log = LoggerFactory.getLogger(VnScene.class);

  private final VnState state;
  private VnScenario scenario;
  private double textRevealTimer;
  private AudioFacade audioFacade;
  private VnQuickSaveManager quickSaveManager;
  private boolean waitingNode = false;
  private long waitRemainingMs = 0;
  private VnInterop interop;
  // BGM fade state
  private boolean bgmFadeActive = false;
  private long bgmFadeRemainingMs = 0;
  private long bgmFadeDurationMs = 0;
  private float bgmFadeStartVol = 1.0f;
  // Transition blocking state
  private boolean transitionBlocking = false;
  private long transitionRemainingMs = 0;
  private BooleanSupplier interopBlockCondition;
  private List<TextParser.ControlTag> dialogueControlTags = List.of();
  private int dialogueControlNodeIndex = -1;
  private int nextDialogueControlIndex = 0;
  private boolean waitingAtTextTag = false;
  private long textTagWaitRemainingMs = 0;
  private boolean nowaitPending = false;
  private long nowaitRemainingMs = 0;
  private String cachedResolvedDialogueText;
  private TextParser.@Nullable RevealTiming dialogueRevealTiming;
  private int cachedResolvedDialogueNodeIndex = -1;
  /** Node being shown for the first time, or -1 when the current node was already read. */
  private int firstReadNodeIndex = -1;

  /**
   * Creates a story at its beginning, with its own state and settings. Nothing runs before the scene is
   * entered.
   */
  public VnScene(VnScenario scenario) {
    this(scenario, new VnState(), new VnQuickSaveManager());
  }

  /** Allows an isolated playtest to use memory-only state and no save manager. */
  VnScene(VnScenario scenario, VnState state, VnQuickSaveManager quickSaveManager) {
    this.scenario = scenario;
    this.state = state;
    this.state.setScenario(scenario);
    this.textRevealTimer = 0;
    this.quickSaveManager = quickSaveManager;
  }

  public VnState getState() {
    return state;
  }

  public void setAudioFacade(AudioFacade audio) {
    this.audioFacade = audio;
  }

  public AudioFacade getAudioFacade() {
    return audioFacade;
  }

  public void setQuickSaveManager(VnQuickSaveManager manager) {
    this.quickSaveManager = manager;
  }

  public VnQuickSaveManager getQuickSaveManager() {
    return quickSaveManager;
  }

  public void setInterop(VnInterop interop) { this.interop = interop; }
  public VnInterop getInterop() { return interop; }

  @Override
  public void onEnter() {
    // Process initial node
    processCurrentNode();
  }

  @Override
  public void onPause() {
    state.pauseVisualClock();
  }

  @Override
  public void onResume() {
    state.resumeVisualClock();
  }

  /**
   * Fast-forward state from node 0 to {@code targetIndex - 1}, applying only
   * non-interactive, non-blocking effects: backgrounds, character visibility,
   * transitions (for their target background), audio commands, and a safe subset
   * of external state commands (var/ui/audio/char/settings/mode/screen/history).
   * Call this <em>before</em> {@link #onEnter()} when jumping to a label so
   * visuals and ambient state are already in sync.
   */
  public void preflightState(int targetIndex) {
    if (scenario == null || targetIndex <= 0) return;
    int limit = Math.min(targetIndex, scenario.getNodes().size());
    for (int i = 0; i < limit; i++) {
      VnNode node = scenario.getNode(i);
      if (node == null) continue;
      switch (node.getType()) {
        case BACKGROUND:
          if (node.getBackgroundId() != null) {
            state.setCurrentBackgroundId(node.getBackgroundId());
          }
          break;
        case SHOW:
          if (node.getCharacterToShow() != null && node.getShowPosition() != null) {
            String expr = node.getShowExpression() != null ? node.getShowExpression() : "neutral";
            state.showCharacter(node.getShowPosition(), node.getCharacterToShow(), expr, node.getShowLayerOrder(), node.getDisplaySlot());
          }
          break;
        case MOVE:
          if (node.getShowPosition() != null && node.getCharacterToShow() != null) {
            String moveExpr = node.getShowExpression();
            if (moveExpr == null) moveExpr = state.getCharacterExpression(node.getCharacterToShow(), node.getDisplaySlot());
            if (moveExpr == null) moveExpr = "neutral";
            state.showCharacter(node.getShowPosition(), node.getCharacterToShow(), moveExpr, null, node.getDisplaySlot());
          } else if (node.getShowPosition() != null && node.getDisplaySlot() != null) {
            state.moveDisplaySlotAnimated(node.getDisplaySlot(), node.getShowPosition(), node.getShowExpression(), null, 0);
          }
          break;
        case HIDE:
          if (node.getCharacterToHide() != null || node.getDisplaySlot() != null) {
            state.hideCharacter(node.getCharacterToHide(), node.getDisplaySlot());
          }
          break;
        case TRANSITION:
          if (node.getTransition() != null && node.getTransition().getTargetBackgroundId() != null) {
            state.setCurrentBackgroundId(node.getTransition().getTargetBackgroundId());
          }
          break;
        case AUDIO:
          if (node.getAudioCommand() != null) {
            processAudioCommand(node.getAudioCommand());
          }
          break;
        case PARTICLE:
          if (node.getParticleCommand() != null) {
            if (node.getParticleCommand().isStop()) {
              state.clearParticleEffect();
            } else {
              state.setActiveParticleCommand(node.getParticleCommand());
            }
          }
          break;
        case EXTERNAL:
          if (node.getExternalCommand() != null) {
            String prov = node.getExternalCommand().getProvider();
            if (isPreflightInteropProvider(prov) && interop != null) {
              try {
                interop.handle(node.getExternalCommand(), this);
              } catch (Exception ex) {
                reportInteropException("preflight", node, ex);
              }
            }
          }
          break;
        default:
          break;
      }
    }
  }

  private boolean isPreflightInteropProvider(String provider) {
    if (provider == null || provider.isBlank()) return false;
    return switch (provider.trim().toLowerCase(Locale.ROOT)) {
      case "var", "ui", "audio", "char", "settings", "mode", "screen", "history", "stage" -> true;
      default -> false;
    };
  }

  @Override
  public void update(long deltaMs) {
    if (pausedBeforeNode) return;
    if (pendingBatches != 0) {
      if (pendingBatches < MAX_BATCHES || !hasActiveError()) {
        int batches = pendingBatches == MAX_BATCHES ? 0 : pendingBatches;
        runCommands(batches, false, false);
      }
      return;
    }
    // Update any active BGM fade regardless of node processing
    if (bgmFadeActive && audioFacade != null) {
      bgmFadeRemainingMs = Math.max(0, bgmFadeRemainingMs - deltaMs);
      float p = bgmFadeDurationMs <= 0 ? 1f : 1f - (bgmFadeRemainingMs / (float) bgmFadeDurationMs);
      p = Math.min(1f, Math.max(0f, p));
      float vol = bgmFadeStartVol * (1f - p);
      audioFacade.setBgmVolume(vol);
      if (bgmFadeRemainingMs <= 0) {
        audioFacade.stopBgm();
        // restore configured volume for future playback
        audioFacade.setBgmVolume(state.getSettings().getBgmVolume());
        bgmFadeActive = false;
      }
    }

    state.updateScreenEffects(deltaMs);
    state.updateParticleEffect(deltaMs);
    state.updateCharacterAnimations(deltaMs);
    state.updateOverlayScreens(deltaMs);
    state.updateTimelineRunners(deltaMs);

    VnNode currentNode = state.getCurrentNode();
    if (currentNode == null) return;

    // Handle timed wait nodes
    if (waitingNode) {
      waitRemainingMs -= deltaMs;
      if (waitRemainingMs <= 0) {
        waitingNode = false;
        state.advance();
        processCurrentNode();
      }
      return;
    }

    if (interopBlockCondition != null) {
      if (interopBlockCondition.getAsBoolean()) {
        interopBlockCondition = null;
        state.advance();
        processCurrentNode();
      }
      return;
    }

    // Update transition blocking
    if (transitionBlocking) {
      transitionRemainingMs -= deltaMs;
      if (transitionRemainingMs <= 0) {
        transitionBlocking = false;
        state.advance();
        processCurrentNode();
      }
    }

    // Update transitions (visual)
    if (state.getActiveTransition() != null) {
      if (state.getTransitionProgress() >= 1.0f) {
        state.clearActiveTransition();
        state.clearPreviousBackgroundIdDuringTransition();
      }
      return; // Don't process other updates during transitions
    }

    // Handle text reveal animation
    if (currentNode.getType() == VnNodeType.DIALOGUE) {
      DialogueLine dialogue = currentNode.getDialogue();
      if (dialogue != null) {
        String resolvedText = resolveDialogueTextCached(dialogue);
        ensureDialogueControlState(resolvedText);
        int textLength = TextParser.plainLength(resolvedText);
        
        // Skip mode: instant text
        if (state.isSkipMode() && (state.getSettings().isSkipUnreadText() || wasCurrentNodeReadBefore())) {
          state.setTextRevealProgress(textLength);
          state.setWaitingForInput(false);
          // Auto-advance in skip mode
          state.advance();
          processCurrentNode();
          return;
        }

        if (handleDialogueControlTags(deltaMs)) {
          return;
        }
        
        if (state.getTextRevealProgress() < textLength) {
          revealDialogueText(deltaMs, textLength);
          if (handleDialogueControlTags(0)) {
            return;
          }
        } else {
          if (handleDialogueControlTags(deltaMs)) {
            return;
          }
          state.setWaitingForInput(true);
          
          // Auto-play mode
          if (state.isAutoPlayMode()) {
            state.incrementAutoPlayTimer(deltaMs);
            if (state.getAutoPlayTimer() >= state.getSettings().getAutoPlayDelay()) {
              state.resetAutoPlayTimer();
              advance();
            }
          }
        }
      }
    } else if (currentNode.getType() == VnNodeType.CHOICE) {
      state.setWaitingForInput(true);
      // Disable skip/auto-play at choices
      if (state.isSkipMode() && !state.getSettings().isSkipAfterChoices()) {
        state.setSkipMode(false);
      }
      if (state.isAutoPlayMode()) {
        state.setAutoPlayMode(false);
      }
    }
  }

  /**
   * Advance to the next node.
   */
  public void advance() {
    if (pausedBeforeNode || pendingBatches != 0) return;
    VnNode current = state.getCurrentNode();
    if (current == null || current.getType() == VnNodeType.CHOICE || current.getType() == VnNodeType.END) return;

    if (releaseTextTagWait()) return;
    if (nowaitPending) {
      advanceAfterDialogueControl();
      return;
    }

    // If text is still revealing, complete it instantly, then advance
    if (current.getType() == VnNodeType.DIALOGUE) {
      DialogueLine dialogue = current.getDialogue();
      int textLength = dialogue == null ? 0 : TextParser.plainLength(resolveInterpolatedText(dialogue.getText()));
      if (state.getTextRevealProgress() < textLength) {
        state.setTextRevealProgress(textLength);
        skipDialogueControlTagsThrough(textLength);
      }
      stopDialogueVoiceIfPresent(current);
    }

    state.advance();
    processCurrentNode();
  }

  /**
   * Mouse/touch advance path.
   * If enabled in settings, a click first reveals the full current dialogue line,
   * and only a subsequent click advances.
   */
  public void advanceFromClick() {
    if (pausedBeforeNode || pendingBatches != 0) return;
    VnNode current = state.getCurrentNode();
    if (current == null) return;
    if (releaseTextTagWait()) return;
    if (nowaitPending) {
      advanceAfterDialogueControl();
      return;
    }
    if (current.getType() == VnNodeType.DIALOGUE
        && state.getSettings().isClickRevealBeforeAdvance()) {
      DialogueLine dialogue = current.getDialogue();
      String resolvedText = dialogue == null ? "" : resolveDialogueTextCached(dialogue);
      ensureDialogueControlState(resolvedText);
      int textLength = TextParser.plainLength(resolvedText);
      if (state.getTextRevealProgress() < textLength) {
        state.setTextRevealProgress(nextDialogueControlPositionOrEnd(textLength));
        handleDialogueControlTags(0);
        return;
      }
      if (handleDialogueControlTags(0)) return;
    }
    advance();
  }

  /**
   * Select a choice option
   */
  public void moveChoiceFocus(int direction) {
    VnNode node = state.getCurrentNode();
    if (node == null || node.getType() != VnNodeType.CHOICE || node.getChoices().isEmpty()) return;
    int count = node.getChoices().size();
    int index = state.getFocusedChoiceIndex();
    if (index < 0) index = direction < 0 ? 0 : -1;
    for (int i = 0; i < count; i++) {
      index = Math.floorMod(index + direction, count);
      Choice choice = node.getChoices().get(index);
      if (state.isChoiceAvailable(choice)) {
        state.setFocusedChoiceIndex(index);
        return;
      }
    }
  }

  /**
   * Takes one of the choices now offered. Does nothing if there are none, the index is out of range or the
   * choice isn't available.
   *
   * @param choiceIndex index in the node's list, which includes unavailable choices
   */
  public void selectChoice(int choiceIndex) {
    if (pausedBeforeNode || pendingBatches != 0) return;
    VnNode current = state.getCurrentNode();
    if (current == null || current.getType() != VnNodeType.CHOICE) return;

    if (choiceIndex >= 0 && choiceIndex < current.getChoices().size()) {
      Choice choice = current.getChoices().get(choiceIndex);
      if (!state.isChoiceAvailable(choice)) return;
      if (choiceObserver != null) choiceObserver.accept(choice);
      if (choice.getTargetLabel() != null) {
        if (moveToLabel(choice.getTargetLabel())) processCurrentNode();
      } else {
        state.advance();
        processCurrentNode();
      }
    }
  }

  /**
   * Iterative command loop - processes nodes until reaching an interactive or blocking node.
   * Replaces recursive processCurrentNode() for safer execution on long action chains.
   */
  private void processCurrentNode() {
    boolean step = stopAtNextNode;
    stopAtNextNode = false;
    runCommands(0, false, step);
  }

  /** Install an optional editor breakpoint predicate on one-based source lines. */
  public void setBreakpointPredicate(java.util.function.IntPredicate predicate) {
    breakpoint = predicate;
  }

  /** Called before a fresh node, including generated commands without a source line. */
  public void setNodeBreakpoint(java.util.function.IntPredicate predicate) {
    nodeBreakpoint = predicate;
  }

  /** Observe accepted input only, before the command changes the story position. */
  public void setChoiceObserver(java.util.function.Consumer<Choice> observer) {
    choiceObserver = observer;
  }

  /** Signals that history was restored outside normal execution. */
  public void setHistoryObserver(Runnable observer) {
    historyObserver = observer;
  }

  /** True before the stopped command has changed game state. */
  public boolean isPausedAtBreakpoint() { return pausedBeforeNode; }

  /** Execute this command once, then stop at the next instant command boundary if requested. */
  public void resumeBreakpoint(boolean singleStep) {
    if (pausedBeforeNode) runCommands(0, true, singleStep);
  }

  /** Step off an already displayed line without running all subsequent instant commands. */
  public void stepDialogue() {
    VnNode node = state.getCurrentNode();
    if (node == null || node.getType() != VnNodeType.DIALOGUE || pausedBeforeNode || pendingBatches != 0) return;
    stopAtNextNode = true;
    try {
      advance();
    } finally {
      stopAtNextNode = false;
    }
  }

  private void resetExecution() {
    stopAtNextNode = false;
    pausedBeforeNode = false;
    if (pendingBatches == MAX_BATCHES) clearActiveError();
    pendingBatches = 0;
  }

  private void runCommands(int completedBatches, boolean resume, boolean singleStep) {
    pausedBeforeNode = false;
    pendingBatches = 0;
    int instantCount = 0;
    while (instantCount < INSTANT_BUDGET) {
      // Whatever blocked the previous node must not advance the one entered now.
      clearNodeBlocking();
      VnNode node = state.getCurrentNode();
      if (node == null) return;
      if (!(resume && instantCount == 0)
          && ((nodeBreakpoint != null && nodeBreakpoint.test(state.getCurrentNodeIndex()))
              || singleStep || (breakpoint != null && node.getSourceLine() > 0
              && breakpoint.test(node.getSourceLine())))) {
        pausedBeforeNode = true;
        return;
      }

      state.setWaitingForInput(false);
      state.setTextRevealProgress(0);
      textRevealTimer = 0;
      state.resetAutoPlayTimer();
      resetDialogueControlState();

      // Mark node as read, remembering whether this is the first visit
      int nodeIndex = state.getCurrentNodeIndex();
      firstReadNodeIndex = state.isNodeRead(nodeIndex) ? -1 : nodeIndex;
      state.markNodeAsRead(nodeIndex);

      VnNodeType type = node.getType();

      // Handle each node type explicitly
      switch (type) {
        case DIALOGUE:
          processDialogueNode(node);
          return; // Interactive - stop loop

        case CHOICE:
          state.setFocusedChoiceIndex(-1);
          // Disable skip/auto-play at choices
          if (state.isSkipMode() && !state.getSettings().isSkipAfterChoices()) {
            state.setSkipMode(false);
          }
          if (state.isAutoPlayMode()) {
            state.setAutoPlayMode(false);
          }
          state.setWaitingForInput(true);
          return; // Interactive - stop loop

        case BACKGROUND:
          processBackgroundNode(node);
          state.advance();
          instantCount++;
          break; // Continue loop

        case TRANSITION:
          processTransitionNode(node);
          if (transitionBlocking) {
            return; // Blocking - stop loop
          }
          state.advance();
          instantCount++;
          break;

        case SHOW:
          processShowNode(node);
          state.advance();
          instantCount++;
          break;

        case HIDE:
          processHideNode(node);
          state.advance();
          instantCount++;
          break;

        case MOVE:
          processMoveNode(node);
          state.advance();
          instantCount++;
          break;

        case WAIT:
          processWaitNode(node);
          if (waitingNode) {
            return; // Blocking - stop loop
          }
          state.advance();
          instantCount++;
          break;

        case GROUP:
          processGroupNode(node);
          state.advance();
          instantCount++;
          break;

        case AUDIO:
          processAudioNode(node);
          state.advance();
          instantCount++;
          break;

        case JUMP:
          processJumpNode(node);
          instantCount++;
          break; // Continue loop (jump already updated index)

        case CALL:
          processCallNode(node);
          instantCount++;
          break; // Continue loop

        case RETURN:
          processReturnNode();
          instantCount++;
          break; // Continue loop

        case EXTERNAL:
          boolean shouldContinue = processExternalNode(node);
          if (!shouldContinue) {
            return; // External requested stop
          }
          instantCount++;
          break;

        case PARTICLE:
          processParticleNode(node);
          state.advance();
          instantCount++;
          break;

        case END:
          return; // Terminal - stop loop
      }
    }

    // Keep the next command pending, including when it is dialogue. Input cannot skip it.
    VnNode next = state.getCurrentNode();
    if (next == null) return;
    pendingBatches = completedBatches + 1;
    if (pendingBatches == MAX_BATCHES) {
      String message = "Possible script loop after " + (MAX_BATCHES * INSTANT_BUDGET)
          + " instant commands. Check jumps and loop conditions. Ignore to run another batch.";
      log.warn("{} (line {})", message, next.getSourceLine());
      setActiveError(VnErrorOverlay.runtimeError(sourceOf(next), next.getSourceLine(), message, null));
    }
  }

  private boolean wasCurrentNodeReadBefore() {
    int nodeIndex = state.getCurrentNodeIndex();
    return nodeIndex != firstReadNodeIndex && state.isNodeRead(nodeIndex);
  }

  private void clearNodeBlocking() {
    waitingNode = false;
    waitRemainingMs = 0;
    transitionBlocking = false;
    transitionRemainingMs = 0;
    interopBlockCondition = null;
  }

  private void processDialogueNode(VnNode node) {
    DialogueLine dialogue = node.getDialogue();
    if (dialogue == null) return;

    // Add to history
    String speaker = resolveInterpolatedText(dialogue.getSpeakerName());
    String text = resolveInterpolatedText(dialogue.getText());
    dialogueControlTags = TextParser.controlTags(text);
    dialogueControlNodeIndex = state.getCurrentNodeIndex();
    state.getHistory().addEntry(speaker, text, dialogue.getSpeakerColor());

    // Update character display
    if (dialogue.getCharacterId() != null) {
      state.showCharacter(
        dialogue.getPosition(),
        dialogue.getCharacterId(),
        dialogue.getExpression()
      );
    }

    if (audioFacade != null && dialogue.getVoiceTrackId() != null && !dialogue.getVoiceTrackId().isBlank()) {
      audioFacade.stopVoice();
      audioFacade.playVoice(dialogue.getVoiceTrackId());
    }

    // Capture rollback state after dialogue visuals are applied.
    state.captureRollbackState(speaker, text);
  }

  private void stopDialogueVoiceIfPresent(VnNode node) {
    if (audioFacade == null || node == null || node.getType() != VnNodeType.DIALOGUE) return;
    DialogueLine dialogue = node.getDialogue();
    if (dialogue == null || dialogue.getVoiceTrackId() == null || dialogue.getVoiceTrackId().isBlank()) return;
    audioFacade.stopVoice();
  }

  private void processBackgroundNode(VnNode node) {
    if (node.getBackgroundId() != null) {
      state.setCurrentBackgroundId(node.getBackgroundId());
    }
  }

  private String resolveInterpolatedText(String text) {
    return VnTextFormatter.format(Localization.translateText(text), state.getVariables());
  }

  private String resolveDialogueTextCached(DialogueLine dialogue) {
    if (dialogue == null) return "";
    int nodeIndex = state.getCurrentNodeIndex();
    if (cachedResolvedDialogueNodeIndex == nodeIndex && cachedResolvedDialogueText != null) {
      return cachedResolvedDialogueText;
    }
    cachedResolvedDialogueText = resolveInterpolatedText(dialogue.getText());
    cachedResolvedDialogueNodeIndex = nodeIndex;
    return cachedResolvedDialogueText;
  }

  private void ensureDialogueControlState(String resolvedText) {
    if (dialogueControlNodeIndex == state.getCurrentNodeIndex()) return;
    resetDialogueControlState();
    dialogueControlTags = TextParser.controlTags(resolvedText);
    dialogueControlNodeIndex = state.getCurrentNodeIndex();
  }

  private void resetDialogueControlState() {
    dialogueControlTags = List.of();
    dialogueControlNodeIndex = -1;
    nextDialogueControlIndex = 0;
    waitingAtTextTag = false;
    textTagWaitRemainingMs = 0;
    nowaitPending = false;
    nowaitRemainingMs = 0;
    cachedResolvedDialogueText = null;
    dialogueRevealTiming = null;
    cachedResolvedDialogueNodeIndex = -1;
  }

  private void revealDialogueText(long deltaMs, int textLength) {
    if (dialogueRevealTiming == null) dialogueRevealTiming = TextParser.revealTiming(cachedResolvedDialogueText);
    long textSpeed = state.getSettings().getTextSpeed();
    int progress = state.getTextRevealProgress();
    int stop = nextDialogueControlPositionOrEnd(textLength);

    // Reveal every character that is due, carrying leftover time so speed ignores frame rate.
    textRevealTimer += deltaMs;
    while (progress < stop) {
      double due = dialogueRevealTiming.millisBefore(progress, textSpeed);
      if (textRevealTimer < due) break;
      textRevealTimer -= due;
      progress++;
    }
    if (progress >= stop) textRevealTimer = 0;
    state.setTextRevealProgress(progress);
  }

  private boolean handleDialogueControlTags(long deltaMs) {
    if (waitingAtTextTag) {
      if (textTagWaitRemainingMs < 0) {
        state.setWaitingForInput(true);
        return true;
      }
      textTagWaitRemainingMs = Math.max(0, textTagWaitRemainingMs - Math.max(0, deltaMs));
      if (textTagWaitRemainingMs > 0) {
        state.setWaitingForInput(true);
        return true;
      }
      waitingAtTextTag = false;
      state.setWaitingForInput(false);
    }

    if (nowaitPending) {
      nowaitRemainingMs = Math.max(0, nowaitRemainingMs - Math.max(0, deltaMs));
      state.setWaitingForInput(false);
      if (nowaitRemainingMs <= 0) {
        advanceAfterDialogueControl();
      }
      return true;
    }

    int revealProgress = state.getTextRevealProgress();
    while (nextDialogueControlIndex < dialogueControlTags.size()) {
      TextParser.ControlTag tag = dialogueControlTags.get(nextDialogueControlIndex);
      if (tag.position() < revealProgress) {
        nextDialogueControlIndex++;
        continue;
      }
      if (tag.position() > revealProgress) {
        return false;
      }

      nextDialogueControlIndex++;
      if (tag.type() == TextParser.ControlTagType.WAIT) {
        Long durationMs = tag.durationMs();
        if (durationMs != null && durationMs <= 0) {
          continue;
        }
        waitingAtTextTag = true;
        textTagWaitRemainingMs = durationMs == null ? -1L : durationMs;
        state.setWaitingForInput(true);
        return true;
      }

      nowaitPending = true;
      nowaitRemainingMs = tag.durationMs() == null ? 0L : tag.durationMs();
      state.setWaitingForInput(false);
      if (nowaitRemainingMs <= 0) {
        advanceAfterDialogueControl();
      }
      return true;
    }

    return false;
  }

  private boolean releaseTextTagWait() {
    if (!waitingAtTextTag) return false;
    waitingAtTextTag = false;
    textTagWaitRemainingMs = 0;
    textRevealTimer = 0;
    state.setWaitingForInput(false);
    return true;
  }

  private int nextDialogueControlPositionOrEnd(int textLength) {
    int revealProgress = state.getTextRevealProgress();
    for (int i = nextDialogueControlIndex; i < dialogueControlTags.size(); i++) {
      int position = dialogueControlTags.get(i).position();
      if (position >= revealProgress) {
        return Math.min(position, textLength);
      }
    }
    return textLength;
  }

  private void skipDialogueControlTagsThrough(int textLength) {
    while (nextDialogueControlIndex < dialogueControlTags.size()
        && dialogueControlTags.get(nextDialogueControlIndex).position() <= textLength) {
      nextDialogueControlIndex++;
    }
  }

  private void advanceAfterDialogueControl() {
    VnNode current = state.getCurrentNode();
    stopDialogueVoiceIfPresent(current);
    resetDialogueControlState();
    state.advance();
    processCurrentNode();
  }

  /**
   * Process EXTERNAL node. Returns true if the command loop should continue.
   */
  private boolean processExternalNode(VnNode node) {
    VnExternalCommand cmd = node.getExternalCommand();
    VnInteropResult res = null;
    if (cmd != null && interop != null) {
      try {
        res = interop.handle(cmd, this);
      } catch (Exception ex) {
        reportInteropException("external", node, ex);
      }
    }
    if (res == null || res.shouldAdvance()) {
      state.advance();
    }
    return res == null || res.shouldContinueProcessing();
  }

  private String sourceOf(VnNode node) {
    return node == null || node.getSourceName() == null ? state.getSourceScriptName() : node.getSourceName();
  }

  private void reportInteropException(String context, VnNode node, Exception ex) {
    VnExternalCommand cmd = node.getExternalCommand();
    String provider = "unknown";
    if (cmd != null && cmd.getProvider() != null && !cmd.getProvider().isBlank()) {
      provider = cmd.getProvider();
    }
    String detail = ex == null ? "unknown error" : ex.getClass().getSimpleName();
    if (ex != null && ex.getMessage() != null && !ex.getMessage().isBlank()) {
      detail += ": " + ex.getMessage();
    }
    log.warn("VN {} interop failed for provider '{}'", context, provider, ex);
    state.showHudMessage("VN " + context + " [" + provider + "] failed: " + detail, 2200);
    setActiveError(VnErrorOverlay.interopError(provider, detail, ex, sourceOf(node), node.getSourceLine()));
  }

  /**
   * Goes to a label without running the step there. If there is no such label, the story stays where it is and
   * the error screen names the label. A command must then continue with the next step, because running the same
   * step again would repeat the failed jump.
   *
   * @return whether the label exists
   */
  public boolean moveToLabel(String label) {
    if (state.jumpToLabel(label)) {
      resetExecution();
      return true;
    }
    VnNode node = state.getCurrentNode();
    int line = node == null ? -1 : node.getSourceLine();
    String message = "Label '" + label + "' not found";
    log.warn("{} (jump in line {})", message, line);
    setActiveError(VnErrorOverlay.runtimeError(sourceOf(node), line, message, null));
    return false;
  }

  /** Jumps to the label of a step. Without a label, or if it doesn't exist, the next step follows. */
  private void processJumpNode(VnNode node) {
    if (node.getJumpLabel() == null || !moveToLabel(node.getJumpLabel())) {
      state.advance();
    }
  }

  /** Like {@link #processJumpNode}, but remembers the next step for the return, unless the jump fails. */
  private void processCallNode(VnNode node) {
    String targetLabel = node.getJumpLabel();
    int returnIndex = state.getCurrentNodeIndex() + 1;
    if (targetLabel != null && moveToLabel(targetLabel)) {
      state.pushCallStack(returnIndex);
    } else {
      state.advance();
    }
  }

  private void processReturnNode() {
    int returnIndex = state.popCallStack();
    if (returnIndex >= 0) {
      state.setCurrentNodeIndex(returnIndex);
    } else {
      // No call stack - treat as advance (or could be error)
      state.advance();
    }
  }

  private void processShowNode(VnNode node) {
    if (node.getCharacterToShow() != null && node.getShowPosition() != null) {
      if (node.getDisplaySlot() == null || node.getDisplaySlot().isBlank()) {
        state.setCharacterDefinedPosition(node.getCharacterToShow(), node.getShowPosition());
      }
      String expr = node.getShowExpression() != null ? node.getShowExpression() : "neutral";
      state.showCharacterAnimated(node.getShowPosition(),
          node.getCharacterToShow(),
          expr,
          node.getShowLayerOrder(),
          null,
          0,
          node.getDisplaySlot());
    }
  }

  private void processMoveNode(VnNode node) {
    if (node.getCharacterToShow() != null && node.getShowPosition() != null) {
      if (node.getDisplaySlot() == null || node.getDisplaySlot().isBlank()) {
        state.setCharacterDefinedPosition(node.getCharacterToShow(), node.getShowPosition());
      }
      String expr = node.getShowExpression() != null ? node.getShowExpression() : null;
      state.showCharacterAnimated(node.getShowPosition(), node.getCharacterToShow(), expr,
          null,
          node.getMoveEasingType(),
          node.getMoveDurationMs(),
          node.getDisplaySlot(),
          node.getExpressionDurationMs());
    } else if (node.getDisplaySlot() != null && node.getShowPosition() != null) {
      state.moveDisplaySlotAnimated(node.getDisplaySlot(),
          node.getShowPosition(),
          node.getShowExpression(),
          node.getMoveEasingType(),
          node.getMoveDurationMs(),
          node.getExpressionDurationMs());
    }
  }

  private void processHideNode(VnNode node) {
    String characterIdToHide = node.getCharacterToHide();
    String displaySlot = node.getDisplaySlot();
    if (characterIdToHide == null && (displaySlot == null || displaySlot.isBlank())) return;
    state.hideCharacterAnimated(characterIdToHide, displaySlot);
  }

  private void processWaitNode(VnNode node) {
    long waitMs = node.getWaitMs();
    if (waitMs > 0) {
      waitingNode = true;
      waitRemainingMs = waitMs;
    }
  }

  private void processGroupNode(VnNode node) {
    if (node.getGroupTargetId() != null) {
      if (node.getGroupParentId() == null || node.getGroupParentId().isBlank() || "none".equalsIgnoreCase(node.getGroupParentId()) || "root".equalsIgnoreCase(node.getGroupParentId())) {
        state.getDynamicGroups().remove(node.getGroupTargetId());
      } else {
        state.getDynamicGroups().put(node.getGroupTargetId(), node.getGroupParentId());
      }
    }
  }

  private void processAudioNode(VnNode node) {
    VnAudioCommand cmd = node.getAudioCommand();
    if (cmd != null) {
      processAudioCommand(cmd);
    }
  }

  private void processTransitionNode(VnNode node) {
    VnTransition transition = node.getTransition();
    if (transition != null) {
      state.setActiveTransition(transition);
      if (transition.getTargetBackgroundId() != null) {
        state.setCurrentBackgroundId(transition.getTargetBackgroundId());
      }
      // Block until transition completes
      transitionBlocking = true;
      transitionRemainingMs = transition.getDurationMs();
    }
  }

  private void processParticleNode(VnNode node) {
    VnParticleCommand cmd = node.getParticleCommand();
    if (cmd != null) {
      if (cmd.isStop()) {
        state.clearParticleEffect();
      } else {
        state.setActiveParticleCommand(cmd);
      }
    }
  }

  /** Starts music and remembers it, so that a save can bring it back. A crossfade lasts {@code fadeInMs}. */
  public void playMusic(VnMusic music, long fadeInMs) {
    if (music.isSilence()) {
      stopMusic();
      return;
    }
    state.setMusic(music);
    if (audioFacade == null) return;
    // A fade-out that is still running must not end the new track.
    bgmFadeActive = false;
    if (fadeInMs > 0) audioFacade.crossfadeBgm(music.trackId(), fadeInMs, music.loop(), music.volume());
    else audioFacade.playBgm(music.trackId(), music.loop(), music.volume());
    audioFacade.setBgmVolume(state.getSettings().getBgmVolume());
  }

  /** Stops the music and remembers that there is none. */
  public void stopMusic() {
    state.setMusic(VnMusic.SILENCE);
    if (audioFacade == null) return;
    cancelMusicFade();
    audioFacade.stopBgm();
  }

  /**
   * Makes the music match the state, such as after loading a save.
   *
   * @return false if the state does not say what should play, in which case nothing changes
   */
  public boolean restoreMusic() {
    VnMusic music = state.getMusic();
    if (music == null || audioFacade == null) return false;
    cancelMusicFade();
    if (music.isSilence()) audioFacade.stopBgm();
    else audioFacade.ensureBgmPlaying(music.trackId(), music.loop(), music.volume());
    return true;
  }

  private void cancelMusicFade() {
    if (!bgmFadeActive) return;
    bgmFadeActive = false;
    audioFacade.setBgmVolume(state.getSettings().getBgmVolume());
  }

  private void processAudioCommand(VnAudioCommand cmd) {

    switch (cmd.getType()) {
      case PLAY_BGM:
        playMusic(new VnMusic(cmd.getTrackId(), cmd.isLoop(), 1f), 0);
        break;
      case STOP_BGM:
        stopMusic();
        break;
      case FADE_OUT_BGM:
        long dur = Math.max(0, cmd.getDurationMs());
        if (dur <= 0) {
          stopMusic();
        } else {
          state.setMusic(VnMusic.SILENCE);
          if (audioFacade == null) break;
          bgmFadeActive = true;
          bgmFadeDurationMs = dur;
          bgmFadeRemainingMs = dur;
          bgmFadeStartVol = state.getSettings().getBgmVolume();
          // ensure we start from current setting
          audioFacade.setBgmVolume(bgmFadeStartVol);
        }
        break;
      case PLAY_SFX:
        if (audioFacade != null) audioFacade.playSfx(cmd.getTrackId());
        break;
      case PLAY_VOICE:
        if (audioFacade != null) audioFacade.playVoice(cmd.getTrackId());
        break;
    }
  }

  /** Switches skipping on or off. Switching it on ends auto-play. */
  public void toggleSkipMode() {
    state.setSkipMode(!state.isSkipMode());
    if (state.isSkipMode()) {
      state.setAutoPlayMode(false); // Can't have both
    }
  }

  /** Switches auto-play on or off. Switching it on ends skipping. */
  public void toggleAutoPlayMode() {
    state.setAutoPlayMode(!state.isAutoPlayMode());
    if (state.isAutoPlayMode()) {
      state.setSkipMode(false); // Can't have both
      state.resetAutoPlayTimer();
    }
  }

  /**
   * Saves to the quick save slot.
   *
   * @return whether that worked
   */
  public boolean quickSave() {
    return quickSaveManager != null && quickSaveManager.quickSave(state);
  }

  /** Call after a save was applied to this scene's state: nothing from before the load may keep running. */
  public void onStateLoaded() {
    if (historyObserver != null) historyObserver.run();
    resetExecution();
    clearNodeBlocking();
    state.keepOnlyTimelines(List.of());
    if (interop instanceof VnTimelineAccessorProvider provider && provider.getTimelineAccessor() != null) {
      provider.getTimelineAccessor().clear();
    }
    if (audioFacade == null) return;
    audioFacade.stopVoice();
    VnSettings s = state.getSettings();
    audioFacade.setBgmVolume(s.getBgmVolume());
    audioFacade.setSfxVolume(s.getSfxVolume());
    audioFacade.setVoiceVolume(s.getVoiceVolume());
    restoreMusic();
  }

  /**
   * Loads the quick save and continues from there.
   *
   * @return whether that worked; if not, nothing changes
   */
  public boolean quickLoad() {
    if (quickSaveManager == null) return false;
    boolean ok = quickSaveManager.applyQuickLoad(state, scenario);
    if (ok) {
      onStateLoaded();
      // Normalize node processing after loading state so the scene reflects the saved node immediately
      processCurrentNode();
    }
    return ok;
  }

  /**
   * Makes an autosave.
   *
   * @return whether that worked
   */
  public boolean autoSave() {
    return quickSaveManager != null && quickSaveManager.autoSave(state);
  }

  /**
   * Loads the latest autosave and continues from there.
   *
   * @return whether that worked; if not, nothing changes
   */
  public boolean autoLoadLatest() {
    if (quickSaveManager == null) return false;
    boolean ok = quickSaveManager.applyLatestAutoSave(state, scenario);
    if (ok) {
      onStateLoaded();
      processCurrentNode();
    }
    return ok;
  }

  public boolean hasQuickSave() {
    return quickSaveManager != null && quickSaveManager.hasQuickSave();
  }

  public VnScenario getScenario() {
    return scenario;
  }

  // --- Rollback support ---

  /**
   * Roll back to the previous dialogue state.
   * @return true if rollback was successful
   */
  public boolean rollback() {
    if (!canRollback()) return false;

    VnRollbackEntry previous = state.getRollbackStack().rollback(captureCurrentState());
    if (previous == null) return false;
    restoreRollbackEntry(previous);
    return true;
  }

  /**
   * Roll forward (redo) to the next state after a rollback.
   * @return true if roll-forward was successful
   */
  public boolean rollforward() {
    if (!state.canRollforward()) return false;

    restoreRollbackEntry(state.getRollbackStack().rollforward());
    return true;
  }

  private VnRollbackEntry captureCurrentState() {
    VnNode current = state.getCurrentNode();
    if (pausedBeforeNode || pendingBatches != 0) return VnRollbackEntry.capture(state, null, null, 0, true);
    String speaker = null;
    String text = null;
    if (current != null && current.getType() == VnNodeType.DIALOGUE) {
      DialogueLine dl = current.getDialogue();
      if (dl != null) {
        speaker = resolveInterpolatedText(dl.getSpeakerName());
        text = resolveInterpolatedText(dl.getText());
      }
    }
    return VnRollbackEntry.capture(state, speaker, text, waitingNode ? waitRemainingMs : 0);
  }

  private void restoreRollbackEntry(VnRollbackEntry entry) {
    resetExecution();
    if (audioFacade != null) audioFacade.stopVoice();
    // Auto-play is the player's current choice, not part of the story, and skipping would leave this line at once.
    boolean autoPlay = state.isAutoPlayMode();
    entry.applyTo(state);
    if (historyObserver != null) historyObserver.run();
    state.setSkipMode(false);
    state.setAutoPlayMode(autoPlay);
    state.resetAutoPlayTimer();
    clearNodeBlocking();
    waitRemainingMs = entry.getWaitRemainingMs();
    waitingNode = waitRemainingMs > 0;
    if (waitingNode) state.restoreRetainedDialogue();
    // A forward entry may have been captured while a screen call was waiting for a response.
    for (var screen : state.getOverlayScreens()) {
      if (screen.isCallScreen() && state.getOverlaySourceNode(screen.getId()) == state.getCurrentNodeIndex()) {
        state.restoreRetainedDialogue();
        beginInteropBlock(() -> !state.hasOverlayScreen(screen.getId()));
        break;
      }
    }
    resetDialogueControlState();
    // Cancel any audio fades
    if (bgmFadeActive && audioFacade != null) {
      bgmFadeActive = false;
      audioFacade.setBgmVolume(state.getSettings().getBgmVolume());
    }
    if (entry.isPendingCommand()) {
      processCurrentNode();
      return;
    }
    // A transition's target is already on stage. Resume at the next command instead of waiting forever.
    if (state.getCurrentNode() != null && state.getCurrentNode().getType() == VnNodeType.TRANSITION) {
      state.advance();
      processCurrentNode();
    }
  }

  /**
   * Check if rollback is available.
   */
  public boolean canRollback() {
    return pausedBeforeNode || pendingBatches != 0 ? state.getRollbackStack().size() > 0 : state.canRollback();
  }

  /**
   * Check if roll-forward is available.
   */
  public boolean canRollforward() {
    return state.canRollforward();
  }

  public void beginInteropBlock(BooleanSupplier condition) {
    this.interopBlockCondition = condition;
  }

  /**
   * Continues at a label and runs the step there. If there is no such label, the story stays where it is and
   * the error screen is shown. Does nothing if the label is blank.
   */
  public void jumpToLabel(String label) {
    if (label == null || label.isBlank()) return;
    if (moveToLabel(label)) processCurrentNode();
  }

  // ─── Error Overlay ─────────────────────────────────────────────────

  private VnErrorOverlay activeError;

  /** Set the active error overlay (displayed over the whole scene). */
  public void setActiveError(VnErrorOverlay error) {
    this.activeError = error;
  }

  /** Get the current error overlay, or null if none. */
  public VnErrorOverlay getActiveError() {
    return activeError;
  }

  /** Dismiss the current error overlay. */
  public void clearActiveError() {
    this.activeError = null;
  }

  /** Whether an error overlay is currently active and should be rendered. */
  public boolean hasActiveError() {
    return activeError != null;
  }
}
