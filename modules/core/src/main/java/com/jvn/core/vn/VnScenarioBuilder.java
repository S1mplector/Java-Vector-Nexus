package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.animation.Easing;
import com.jvn.core.vn.stage.VnStagePreset;

/**
 * Fluent builder for creating VN scenarios programmatically
 */
public class VnScenarioBuilder {
  private final VnScenario.Builder scenarioBuilder;
  private String lastLabel = null;

  public VnScenarioBuilder(String scenarioId) {
    this.scenarioBuilder = VnScenario.builder(scenarioId);
  }

  /** Sets the source line stamped onto subsequently emitted nodes. */
  public VnScenarioBuilder sourceLine(int line) {
    scenarioBuilder.sourceLine(line);
    return this;
  }

  public VnScenarioBuilder addCharacter(String id, String displayName) {
    VnCharacter character = VnCharacter.builder(id)
      .displayName(displayName)
      .build();
    scenarioBuilder.addCharacter(character);
    return this;
  }

  /**
   * Declares a character without images.
   *
   * @param scale size relative to the default, 0.1 through 3
   * @throws IllegalArgumentException if the scale is out of range
   */
  public VnScenarioBuilder addCharacter(String id, String displayName, double scale) {
    VnCharacter character = VnCharacter.builder(id)
      .displayName(displayName)
      .scale(scale)
      .build();
    scenarioBuilder.addCharacter(character);
    return this;
  }

  /**
   * Declares a character with its images.
   *
   * @param expressionPaths images; the first is {@code neutral}, and the others are named {@code
   *     expression1}, {@code expression2} and so on
   */
  public VnScenarioBuilder addCharacterWithExpressions(String id, String displayName, 
                                                       String... expressionPaths) {
    VnCharacter.Builder builder = VnCharacter.builder(id).displayName(displayName);
    
    // First path is neutral, rest are named by index
    if (expressionPaths.length > 0) {
      builder.addExpression("neutral", expressionPaths[0]);
      for (int i = 1; i < expressionPaths.length; i++) {
        builder.addExpression("expression" + i, expressionPaths[i]);
      }
    }
    
    scenarioBuilder.addCharacter(builder.build());
    return this;
  }

  /**
   * Add a fully built character. If a character with the same id already exists, it will be replaced.
   */
  public VnScenarioBuilder addCharacter(VnCharacter character) {
    scenarioBuilder.addCharacter(character);
    return this;
  }

  /** Declares a background. */
  public VnScenarioBuilder addBackground(String id, String imagePath) {
    scenarioBuilder.addBackground(new VnBackground(id, imagePath));
    return this;
  }

  /** Declares a stage lighting. Ignored if it is {@code null} or has no id. */
  public VnScenarioBuilder addStagePreset(VnStagePreset stagePreset) {
    scenarioBuilder.addStagePreset(stagePreset);
    return this;
  }

  /**
   * Declares a group.
   *
   * @param parentId group that contains it, or {@code null}
   */
  public VnScenarioBuilder addGroup(String id, String parentId) {
    scenarioBuilder.addGroup(new VnGroup(id, parentId));
    return this;
  }

  /** Sets a label at the next step, as a target for jumps. */
  public VnScenarioBuilder label(String labelName) {
    this.lastLabel = labelName;
    scenarioBuilder.addLabel(labelName);
    return this;
  }

  /** Changes the background. */
  public VnScenarioBuilder background(String backgroundId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.BACKGROUND)
        .backgroundId(backgroundId)
        .build()
    );
    return this;
  }

  /**
   * Adds a line.
   *
   * @param speaker name shown; empty for narration
   */
  public VnScenarioBuilder dialogue(String speaker, String text) {
    return dialogue(speaker, text, null);
  }

  /**
   * Adds a line.
   *
   * @param speaker name shown; empty for narration
   * @param voiceTrackId voice recording to play, or {@code null}
   */
  public VnScenarioBuilder dialogue(String speaker, String text, String voiceTrackId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.DIALOGUE)
        .dialogue(DialogueLine.builder()
          .speakerName(speaker)
          .text(text)
          .voiceTrackId(voiceTrackId)
          .build())
        .build()
    );
    return this;
  }

  /** Adds a line that also shows a character. */
  public VnScenarioBuilder dialogue(String speaker, String text, String characterId, 
                                    String expression, CharacterPosition position) {
    return dialogue(speaker, text, characterId, expression, position, null);
  }

  /**
   * Adds a line that also shows a character.
   *
   * @param voiceTrackId voice recording to play, or {@code null}
   */
  public VnScenarioBuilder dialogue(String speaker, String text, String characterId,
                                    String expression, CharacterPosition position,
                                    String voiceTrackId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.DIALOGUE)
        .dialogue(DialogueLine.builder()
          .speakerName(speaker)
          .text(text)
          .characterId(characterId)
          .expression(expression)
          .position(position)
          .voiceTrackId(voiceTrackId)
          .build())
        .build()
    );
    return this;
  }

  public VnScenarioBuilder dialogue(DialogueLine line) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.DIALOGUE)
        .dialogue(line)
        .build()
    );
    return this;
  }

  /** Offers choices after which the story goes on with the next step, whichever is taken. */
  public VnScenarioBuilder choice(String... choices) {
    List<Choice> choiceList = new ArrayList<>();
    for (String choiceText : choices) {
      choiceList.add(Choice.builder().text(choiceText).build());
    }
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.CHOICE)
        .choices(choiceList)
        .build()
    );
    return this;
  }

  /**
   * Offers choices that jump to labels.
   *
   * @param choiceData for each choice its text and, optionally, the label to jump to
   */
  public VnScenarioBuilder choiceWithTargets(String[][] choiceData) {
    // choiceData format: [["choice text", "target label"], ...]
    List<Choice> choiceList = new ArrayList<>();
    for (String[] data : choiceData) {
      String text = data[0];
      String target = data.length > 1 ? data[1] : null;
      choiceList.add(Choice.builder().text(text).targetLabel(target).build());
    }
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.CHOICE)
        .choices(choiceList)
        .build()
    );
    return this;
  }

  /** Offers choices. {@code null} means none. */
  public VnScenarioBuilder choiceNodes(List<Choice> choiceList) {
    if (choiceList == null) choiceList = new ArrayList<>();
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.CHOICE)
        .choices(choiceList)
        .build()
    );
    return this;
  }

  public VnScenarioBuilder choice(Choice... choices) {
    return choiceNodes(choices == null ? new ArrayList<>() : java.util.Arrays.asList(choices));
  }

  /** Continues at a label. */
  public VnScenarioBuilder jump(String labelName) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.JUMP)
        .jumpLabel(labelName)
        .build()
    );
    return this;
  }

  /** Ends the story. */
  public VnScenarioBuilder end() {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.END).build()
    );
    return this;
  }

  public VnScenario build() {
    return scenarioBuilder.build();
  }

  // --- Enhancements below: actions and timing ---

  public VnScenarioBuilder show(String characterId, String expression, CharacterPosition position) {
    return show(characterId, expression, position, null);
  }

  public VnScenarioBuilder show(String characterId, String expression, CharacterPosition position, Integer layerOrder) {
    return show(characterId, expression, position, layerOrder, null);
  }

  /**
   * Shows a character at once.
   *
   * @param position where to show it, or {@code null} for its last position
   * @param layerOrder drawing order, higher in front; {@code null} for the default
   * @param displaySlot named slot of a display preset, or {@code null}
   */
  public VnScenarioBuilder show(String characterId,
                                 String expression,
                                 CharacterPosition position,
                                 Integer layerOrder,
                                 String displaySlot) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.SHOW)
        .characterToShow(characterId)
        .showExpression(expression)
        .showPosition(position)
        .showLayerOrder(layerOrder)
        .displaySlot(displaySlot)
        .build()
    );
    return this;
  }

  public VnScenarioBuilder hide(String characterId) {
    return hide(characterId, null);
  }

  /**
   * Hides a character.
   *
   * @param displaySlot named slot to clear, or {@code null}
   */
  public VnScenarioBuilder hide(String characterId, String displaySlot) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.HIDE)
        .characterToHide(characterId)
        .displaySlot(displaySlot)
        .build()
    );
    return this;
  }

  public VnScenarioBuilder move(String characterId, CharacterPosition position, String expression,
                                 Easing.Type easingType, long durationMs) {
    return move(characterId, position, expression, easingType, durationMs, null);
  }

  /**
   * Moves a character. See {@link #move(String, CharacterPosition, String, Easing.Type, long, String, long)}.
   */
  public VnScenarioBuilder move(String characterId,
                                 CharacterPosition position,
                                 String expression,
                                 Easing.Type easingType,
                                 long durationMs,
                                 String displaySlot) {
    return move(characterId, position, expression, easingType, durationMs, displaySlot, -1L);
  }

  /**
   * Moves a character.
   *
   * @param expression expression to change to, or {@code null} to keep the current one
   * @param easingType course of the movement, or {@code null} for the default
   * @param durationMs duration in milliseconds; 0 or less for the default
   * @param displaySlot named slot to move, or {@code null}
   * @param expressionDurationMs duration of the expression change in milliseconds; negative for the default
   */
  public VnScenarioBuilder move(String characterId,
                                 CharacterPosition position,
                                 String expression,
                                 Easing.Type easingType,
                                 long durationMs,
                                 String displaySlot,
                                 long expressionDurationMs) {
    VnNode.Builder b = VnNode.builder(VnNodeType.MOVE)
        .characterToShow(characterId)
        .showPosition(position)
        // Without an expression, the character keeps the current one.
        .showExpression(expression)
        .displaySlot(displaySlot);
    if (easingType != null) b.moveEasingType(easingType);
    if (durationMs > 0) b.moveDurationMs(durationMs);
    if (expressionDurationMs >= 0L) b.expressionDurationMs(expressionDurationMs);
    scenarioBuilder.addNode(b.build());
    return this;
  }

  /** Puts a character or group into a group from this point on. */
  public VnScenarioBuilder group(String targetId, String parentId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.GROUP)
        .groupTargetId(targetId)
        .groupParentId(parentId)
        .build()
    );
    return this;
  }

  /** Pauses the story for some milliseconds. */
  public VnScenarioBuilder waitMs(long ms) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.WAIT)
        .waitMs(ms)
        .build()
    );
    return this;
  }

  /** Plays music in place of the current track. */
  public VnScenarioBuilder playBgm(String trackId, boolean loop) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.PLAY_BGM)
          .trackId(trackId)
          .loop(loop)
          .build())
        .build()
    );
    return this;
  }

  public VnScenarioBuilder stopBgm() {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.STOP_BGM).build())
        .build()
    );
    return this;
  }

  /** Stops the music. */
  public VnScenarioBuilder fadeOutBgm() {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.FADE_OUT_BGM).build())
        .build()
    );
    return this;
  }

  /**
   * Fades the music out.
   *
   * @param durationMs duration in milliseconds; 0 or less stops it at once
   */
  public VnScenarioBuilder fadeOutBgm(long durationMs) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.FADE_OUT_BGM)
          .durationMs(Math.max(0, durationMs))
          .build())
        .build()
    );
    return this;
  }

  public VnScenarioBuilder playSfx(String trackId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.PLAY_SFX)
          .trackId(trackId)
          .loop(false)
          .build())
        .build()
    );
    return this;
  }

  public VnScenarioBuilder playVoice(String trackId) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.AUDIO)
        .audioCommand(VnAudioCommand.builder(VnAudioCommand.AudioCommandType.PLAY_VOICE)
          .trackId(trackId)
          .loop(false)
          .build())
        .build()
    );
    return this;
  }

  public VnScenarioBuilder transition(VnTransition.TransitionType type, long durationMs, String targetBackgroundId) {
    return transition(type, durationMs, targetBackgroundId, null);
  }

  /**
   * Adds a visual transition.
   *
   * @param targetBackgroundId background to change to, or {@code null} to keep the current one
   * @param maskAssetPath image that controls the course of a {@code MASK} transition, or {@code null}
   */
  public VnScenarioBuilder transition(VnTransition.TransitionType type, long durationMs, String targetBackgroundId, String maskAssetPath) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.TRANSITION)
        .transition(VnTransition.builder(type)
          .durationMs(durationMs)
          .targetBackgroundId(targetBackgroundId)
          .maskAssetPath(maskAssetPath)
          .build())
        .build()
    );
    return this;
  }

  // --- Subroutine support ---

  /** Continues at a label until {@link #returnFromCall()}, and then after this step. */
  public VnScenarioBuilder call(String labelName) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.CALL)
        .jumpLabel(labelName)
        .build()
    );
    return this;
  }

  /** Goes back to the step after the last {@link #call}. */
  public VnScenarioBuilder returnFromCall() {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.RETURN)
        .build()
    );
    return this;
  }

  // --- Particle effects ---
  /** Starts or ends a particle effect. */
  public VnScenarioBuilder particles(VnParticleCommand cmd) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.PARTICLE)
        .particleCommand(cmd)
        .build()
    );
    return this;
  }

  // --- Interop ---
  /**
   * Adds a command for a {@link VnInterop}.
   *
   * @param provider who handles it
   * @param payload its arguments, in a format that the provider defines
   */
  public VnScenarioBuilder external(String provider, String payload) {
    scenarioBuilder.addNode(
      VnNode.builder(VnNodeType.EXTERNAL)
        .external(new VnExternalCommand(provider, payload))
        .build()
    );
    return this;
  }
}
