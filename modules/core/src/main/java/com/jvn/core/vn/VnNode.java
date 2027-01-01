package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.animation.Easing;

/**
 * One step of a story, as the parser makes it from a script line. {@link VnScene} goes through the steps of a
 * {@link VnScenario} in order and carries them out.
 *
 * <p>One class serves all types of steps. The {@link #getType() type} decides which of the values matter; the
 * others keep their defaults and are ignored. For example, a line has a {@link #getDialogue dialogue}, and a
 * jump has a {@link #getJumpLabel label}.
 *
 * <p>Nodes are made with a {@link Builder}. They don't change afterwards, except that the list of choices can
 * be modified.
 */
public class VnNode {
  private final VnNodeType type;
  private final DialogueLine dialogue;
  private final List<Choice> choices;
  private final String backgroundId;
  private final String jumpLabel;
  private final VnAudioCommand audioCommand;
  private final VnTransition transition;
  private final long waitMs;
  private final String characterToShow;
  private final String characterToHide;
  private final CharacterPosition showPosition;
  private final String showExpression;
  private final Integer showLayerOrder;
  private final String displaySlot;
  private final Easing.Type moveEasingType;
  private final long moveDurationMs;
  private final long expressionDurationMs;
  private final VnExternalCommand externalCommand;
  private final VnParticleCommand particleCommand;
  private final String groupTargetId;
  private final String groupParentId;
  private final String sourceName;
  private final int sourceLine;

  private VnNode(Builder builder) {
    this.type = builder.type;
    this.dialogue = builder.dialogue;
    this.choices = builder.choices != null ? new ArrayList<>(builder.choices) : new ArrayList<>();
    this.backgroundId = builder.backgroundId;
    this.jumpLabel = builder.jumpLabel;
    this.audioCommand = builder.audioCommand;
    this.transition = builder.transition;
    this.waitMs = builder.waitMs;
    this.characterToShow = builder.characterToShow;
    this.characterToHide = builder.characterToHide;
    this.showPosition = builder.showPosition;
    this.showExpression = builder.showExpression;
    this.showLayerOrder = builder.showLayerOrder;
    this.displaySlot = builder.displaySlot;
    this.moveEasingType = builder.moveEasingType;
    this.moveDurationMs = builder.moveDurationMs;
    this.expressionDurationMs = builder.expressionDurationMs;
    this.externalCommand = builder.externalCommand;
    this.particleCommand = builder.particleCommand;
    this.groupTargetId = builder.groupTargetId;
    this.groupParentId = builder.groupParentId;
    this.sourceName = builder.sourceName;
    this.sourceLine = builder.sourceLine;
  }

  /** Returns what kind of step this is, and thus which of the other values are used. */
  public VnNodeType getType() { return type; }
  /** Returns the line of a {@link VnNodeType#DIALOGUE} step. */
  public DialogueLine getDialogue() { return dialogue; }
  /**
   * Returns the choices of a {@link VnNodeType#CHOICE} step, including those that aren't available. The list is
   * the node's own and never {@code null}.
   */
  public List<Choice> getChoices() { return choices; }
  /** Returns the background that a {@link VnNodeType#BACKGROUND} step shows. */
  public String getBackgroundId() { return backgroundId; }
  /** Returns the label at which a {@link VnNodeType#JUMP} or {@link VnNodeType#CALL} step continues. */
  public String getJumpLabel() { return jumpLabel; }
  /** Returns what an {@link VnNodeType#AUDIO} step plays or stops. */
  public VnAudioCommand getAudioCommand() { return audioCommand; }
  /** Returns the effect of a {@link VnNodeType#TRANSITION} step. */
  public VnTransition getTransition() { return transition; }
  /** Returns how long a {@link VnNodeType#WAIT} step pauses the story, in milliseconds. */
  public long getWaitMs() { return waitMs; }
  /**
   * Returns the character that a {@link VnNodeType#SHOW} or {@link VnNodeType#MOVE} step is about. {@code null}
   * for a move that only names a display slot.
   */
  public String getCharacterToShow() { return characterToShow; }
  /**
   * Returns the character that a {@link VnNodeType#HIDE} step removes, or {@code null} if it only names a
   * display slot.
   */
  public String getCharacterToHide() { return characterToHide; }
  /** Returns where a character is shown or moved to. Without a position, these steps do nothing. */
  public CharacterPosition getShowPosition() { return showPosition; }
  /**
   * Returns the expression to show. For {@link VnNodeType#MOVE}, {@code null} keeps the current one; for
   * {@link VnNodeType#SHOW}, it means {@code neutral}.
   */
  public String getShowExpression() { return showExpression; }
  /**
   * Returns the drawing order of a shown character, higher in front, or {@code null} for the default of its
   * position.
   */
  public Integer getShowLayerOrder() { return showLayerOrder; }
  /**
   * Returns the display slot that a character is shown in, moved in or hidden from, or {@code null} for the
   * character's usual appearance.
   */
  public String getDisplaySlot() { return displaySlot; }
  /** Returns the course of a movement, or {@code null} for the default. */
  public Easing.Type getMoveEasingType() { return moveEasingType; }
  /** Returns how long a movement takes in milliseconds. 0 means the default. */
  public long getMoveDurationMs() { return moveDurationMs; }
  /**
   * Returns how long the change of the expression takes during a {@link VnNodeType#MOVE} step.
   *
   * @return milliseconds, or {@code -1} for the default
   */
  public long getExpressionDurationMs() { return expressionDurationMs; }
  /** Returns the command that an {@link VnNodeType#EXTERNAL} step passes on. */
  public VnExternalCommand getExternalCommand() { return externalCommand; }
  /** Returns the effect that a {@link VnNodeType#PARTICLE} step starts or ends. */
  public VnParticleCommand getParticleCommand() { return particleCommand; }
  /** Returns the character or group that a {@link VnNodeType#GROUP} step puts into another group. */
  public String getGroupTargetId() { return groupTargetId; }
  /**
   * Returns the new group for a {@link VnNodeType#GROUP} step. Blank, {@code none} and {@code root} take the
   * target out of its group.
   */
  public String getGroupParentId() { return groupParentId; }
  /** Returns the line in the script that the step comes from, counted from 1, or 0 if it isn't known. */
  public int getSourceLine() { return sourceLine; }
  /** Script that emitted this command, including the path of an include, or null for generated nodes. */
  public String getSourceName() { return sourceName; }

  /**
   * Returns a copy of this node with another source line. New properties of a node must be added here too, or
   * they get lost.
   */
  VnNode withSourceLine(String source, int line) {
    return builder(type)
        .dialogue(dialogue)
        .choices(choices)
        .backgroundId(backgroundId)
        .jumpLabel(jumpLabel)
        .audioCommand(audioCommand)
        .transition(transition)
        .waitMs(waitMs)
        .characterToShow(characterToShow)
        .characterToHide(characterToHide)
        .showPosition(showPosition)
        .showExpression(showExpression)
        .showLayerOrder(showLayerOrder)
        .displaySlot(displaySlot)
        .moveEasingType(moveEasingType)
        .moveDurationMs(moveDurationMs)
        .expressionDurationMs(expressionDurationMs)
        .external(externalCommand)
        .particleCommand(particleCommand)
        .groupTargetId(groupTargetId)
        .groupParentId(groupParentId)
        .sourceName(source)
        .sourceLine(line)
        .build();
  }

  /**
   * Starts a node. Its expression is {@code neutral}, movements take their default time, and everything else is
   * empty.
   */
  public static Builder builder(VnNodeType type) { return new Builder(type); }

  /**
   * Collects the values of a node. Nothing is checked: set those that the node's type needs, and leave the
   * others alone.
   */
  public static class Builder {
    private final VnNodeType type;
    private DialogueLine dialogue;
    private List<Choice> choices;
    private String backgroundId;
    private String jumpLabel;
    private VnAudioCommand audioCommand;
    private VnTransition transition;
    private long waitMs;
    private String characterToShow;
    private String characterToHide;
    private CharacterPosition showPosition;
    private String showExpression = "neutral";
    private Integer showLayerOrder;
    private String displaySlot;
    private Easing.Type moveEasingType;
    private long moveDurationMs;
    private long expressionDurationMs = -1L;
    private VnExternalCommand externalCommand;
    private VnParticleCommand particleCommand;
    private String groupTargetId;
    private String groupParentId;
    private String sourceName;
    private int sourceLine;

    private Builder(VnNodeType type) { this.type = type; }

    public Builder dialogue(DialogueLine dialogue) { this.dialogue = dialogue; return this; }
    /** Sets the choices. The node takes a copy of the list. */
    public Builder choices(List<Choice> choices) { this.choices = choices; return this; }
    public Builder backgroundId(String id) { this.backgroundId = id; return this; }
    /** Sets the label where a jump or call continues. */
    public Builder jumpLabel(String label) { this.jumpLabel = label; return this; }
    public Builder audioCommand(VnAudioCommand cmd) { this.audioCommand = cmd; return this; }
    public Builder transition(VnTransition transition) { this.transition = transition; return this; }
    /** Sets the length of a pause in milliseconds. 0 or less doesn't pause. */
    public Builder waitMs(long ms) { this.waitMs = ms; return this; }
    /** Sets the character to show or move. */
    public Builder characterToShow(String id) { this.characterToShow = id; return this; }
    public Builder characterToHide(String id) { this.characterToHide = id; return this; }
    public Builder showPosition(CharacterPosition pos) { this.showPosition = pos; return this; }
    /**
     * Sets the expression. The default is {@code neutral}, so a move that keeps the current expression needs
     * {@code null}.
     */
    public Builder showExpression(String expr) { this.showExpression = expr; return this; }
    /** Sets the drawing order, higher in front, or {@code null} for the default. */
    public Builder showLayerOrder(Integer layerOrder) { this.showLayerOrder = layerOrder; return this; }
    public Builder displaySlot(String slot) { this.displaySlot = slot; return this; }
    public Builder moveEasingType(Easing.Type easing) { this.moveEasingType = easing; return this; }
    /** Sets how long a movement takes in milliseconds. 0 or less means the default. */
    public Builder moveDurationMs(long ms) { this.moveDurationMs = ms; return this; }
    /** Sets how long the change of the expression takes in milliseconds. Negative means the default. */
    public Builder expressionDurationMs(long ms) { this.expressionDurationMs = ms; return this; }
    public Builder external(VnExternalCommand cmd) { this.externalCommand = cmd; return this; }
    public Builder particleCommand(VnParticleCommand cmd) { this.particleCommand = cmd; return this; }
    public Builder groupTargetId(String targetId) { this.groupTargetId = targetId; return this; }
    public Builder groupParentId(String parentId) { this.groupParentId = parentId; return this; }
    /** Sets the line in the script, counted from 1. 0 means unknown. */
    private Builder sourceName(String source) { sourceName = source; return this; }
    public Builder sourceLine(int line) { this.sourceLine = line; return this; }
    public VnNode build() { return new VnNode(this); }
  }
}
