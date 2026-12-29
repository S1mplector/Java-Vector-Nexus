package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataDiagnostics;

/**
 * Checks a timeline against the story at the moment when it would be played. {@link TimelineDataDiagnostics}
 * finds problems in the timeline itself. This class adds what only a story knows: which characters are on
 * stage, which layers their expressions show, and which names the renderer can find.
 *
 * <p>Findings that make the timeline useless, such as a character that isn't on stage, block it. Others only
 * point out that something may not look as expected, for example because the moved layer isn't visible yet.
 */
public final class VnTimelineDiagnostics {
  /**
   * How serious a finding is. This doesn't decide whether the timeline plays; see {@link
   * Finding#blocksPlayback()}.
   */
  public enum Severity { INFO, WARNING, ERROR }

  /** The kinds of findings. */
  public enum Code {
    /** A problem in the timeline itself, found by {@link TimelineDataDiagnostics}. */
    TIMELINE_DATA,
    /** The timeline moves a character that isn't on stage. */
    CHARACTER_NOT_VISIBLE,
    /**
     * The timeline moves a layer that the current expression doesn't show. The movement applies once the layer
     * appears.
     */
    DEFERRED_LAYER_TARGET,
    /** The timeline moves a layer group of which no layer is visible now. */
    DEFERRED_GROUP_TARGET,
    /** The target's name contains an expression other than the current one. */
    STALE_EXPRESSION_ALIAS,
    /** The target's name contains the current expression, so it only works while that is shown. */
    EXPRESSION_SPECIFIC_TARGET,
    /** The target looks like a part of a character but matches no layer or group. */
    UNKNOWN_CHARACTER_TARGET,
    /** The moved layer has variants in a group, and the renderer guesses which of them takes over the movement. */
    EXACT_LAYER_REPLACEMENT_SCOPE,
    /** The movement of a layer lasts while another expression hides it, and applies again when it comes back. */
    PERSISTENT_LAYER_STATE
  }

  /**
   * One result of the check.
   *
   * @param code kind of finding
   * @param severity how serious it is
   * @param target name of the animated object, or {@code (timeline)} if it concerns all of it
   * @param description explanation for the author
   * @param quickFix suggested correction, or {@code null}
   * @param blocksPlayback whether the timeline must not be played
   */
  public record Finding(
      Code code,
      Severity severity,
      String target,
      String description,
      String quickFix,
      boolean blocksPlayback
  ) {
    /**
     * Replaces missing values: an unknown code becomes {@link Code#TIMELINE_DATA}, an unknown severity
     * {@link Severity#INFO}, and a blank target {@code (timeline)}.
     */
    public Finding {
      code = code == null ? Code.TIMELINE_DATA : code;
      severity = severity == null ? Severity.INFO : severity;
      target = target == null || target.isBlank() ? "(timeline)" : target.trim();
      description = description == null ? "" : description.trim();
      quickFix = quickFix == null || quickFix.isBlank() ? null : quickFix.trim();
    }
  }

  /**
   * The result of a check.
   *
   * @param findings everything that was found, unmodifiable
   */
  public record Report(List<Finding> findings) {
    /** Copies the list; {@code null} becomes empty. */
    public Report {
      findings = findings == null ? List.of() : List.copyOf(findings);
    }

    /** Returns whether at least one finding means that the timeline must not be played. */
    public boolean blocksPlayback() {
      return findings.stream().anyMatch(Finding::blocksPlayback);
    }

    /** Returns the findings that keep the timeline from being played, in the order in which they were found. */
    public List<Finding> blockingFindings() {
      return findings.stream().filter(Finding::blocksPlayback).toList();
    }

    /** Returns how many findings are warnings. Errors aren't included. */
    public long warningCount() {
      return findings.stream().filter(finding -> finding.severity() == Severity.WARNING).count();
    }
  }

  /**
   * What the check needs to know about a declared character.
   *
   * @param characterId id of the character
   * @param safeCharacter the id as it appears in timeline targets
   * @param expression expression now shown; {@code neutral} if the character isn't on stage
   * @param safeExpression the expression as it appears in timeline targets
   * @param character the character's declaration
   * @param activeLayers layers now shown, as they appear in timeline targets
   * @param visible whether the character is on stage
   */
  private record CharacterContext(
      String characterId,
      String safeCharacter,
      String expression,
      String safeExpression,
      VnCharacter character,
      Set<String> activeLayers,
      boolean visible
  ) {
  }

  private VnTimelineDiagnostics() {
  }

  /**
   * Checks a timeline against the characters that are on stage. Each target is checked once, however many
   * tracks move it. Targets that start with two underscores are internal and left out.
   *
   * @param data the timeline; may be {@code null}, which the general check reports
   * @param scenario story with the declared characters; without it, only the timeline itself is checked
   * @param state state of the story; without it, only the timeline itself is checked
   * @return the findings, never {@code null}
   */
  public static Report diagnose(TimelineData data, VnScenario scenario, VnState state) {
    List<Finding> findings = new ArrayList<>();
    addTimelineDataFindings(data, findings);
    if (data == null || scenario == null || state == null) {
      return new Report(findings);
    }

    Map<String, VnState.CharacterSlot> activeSlots = activeSlotsByCharacter(state);
    List<CharacterContext> contexts = new ArrayList<>();
    for (VnCharacter character : scenario.getCharacters().values()) {
      if (character == null || character.getId() == null || character.getId().isBlank()) continue;
      VnState.CharacterSlot slot = activeSlots.get(character.getId());
      String expression = slot == null || slot.getExpression() == null || slot.getExpression().isBlank()
          ? "neutral"
          : slot.getExpression();
      Set<String> activeLayers = new LinkedHashSet<>();
      if (slot != null) {
        for (String layerId : character.getExpressionLayerIds(expression)) {
          String safeLayer = selectorSafeName(layerId);
          if (!safeLayer.isBlank()) activeLayers.add(safeLayer);
        }
      }
      contexts.add(new CharacterContext(
          character.getId(),
          selectorSafeName(character.getId()),
          expression,
          selectorSafeName(expression),
          character,
          Collections.unmodifiableSet(activeLayers),
          slot != null));
    }
    contexts.sort(Comparator.comparingInt((CharacterContext context) -> context.safeCharacter().length()).reversed());

    Set<String> diagnosedTargets = new LinkedHashSet<>();
    for (TimelineData.Track track : data.getTracks()) {
      if (track == null || track.getEntityName() == null || track.getEntityName().isBlank()) continue;
      String target = track.getEntityName().trim();
      if (!diagnosedTargets.add(target) || target.startsWith("__")) continue;
      diagnoseTarget(target, contexts, findings);
    }
    return new Report(findings);
  }

  /**
   * Checks a single target. The first character whose id begins the target's name decides; longer ids come
   * first, so that {@code hero_dark} isn't mistaken for a layer of {@code hero}. A target that belongs to no
   * character isn't reported here, because it may be something else in the scene.
   *
   * @param target name used by the timeline
   * @param contexts the declared characters, those with the longest ids first
   * @param findings receives the result
   */
  private static void diagnoseTarget(
      String target,
      List<CharacterContext> contexts,
      List<Finding> findings
  ) {
    for (CharacterContext context : contexts) {
      if (context.safeCharacter().isBlank()) continue;
      if (target.equals(context.characterId()) || target.equals(context.safeCharacter())) {
        if (!context.visible()) {
          findings.add(blocking(
              Code.CHARACTER_NOT_VISIBLE,
              target,
              "Timeline targets character '" + context.characterId() + "', but that character is not currently shown",
              "Move the timeline after [show " + context.characterId() + " ...], or remove this target"));
        }
        return;
      }
      if (!target.startsWith(context.safeCharacter() + "_")) continue;

      if (!context.visible()) {
        findings.add(blocking(
            Code.CHARACTER_NOT_VISIBLE,
            target,
            "Timeline targets a layer of character '" + context.characterId() + "', but that character is not currently shown",
            "Move the timeline after [show " + context.characterId() + " ...]"));
        return;
      }
      if (context.character().getLayerIds().isEmpty()) return;

      if (diagnoseDeclaredLayer(target, context, findings)) return;
      if (diagnoseDeclaredGroup(target, context, findings)) return;

      findings.add(blocking(
          Code.UNKNOWN_CHARACTER_TARGET,
          target,
          "Timeline target looks like part of '" + context.characterId()
              + "' but does not match a declared layer or layer group",
          "Choose a stable target named " + context.safeCharacter()
              + "_<layer>, declare an @chargroup, or correct the target spelling"));
      return;
    }
  }

  /**
   * Checks a target that may be a layer of the character, and reports how reliable its name is.
   *
   * @return whether it names a declared layer
   */
  private static boolean diagnoseDeclaredLayer(
      String target,
      CharacterContext context,
      List<Finding> findings
  ) {
    for (String layerId : context.character().getLayerIds()) {
      String safeLayer = selectorSafeName(layerId);
      if (safeLayer.isBlank()) continue;
      String stableTarget = context.safeCharacter() + "_" + safeLayer;
      String currentTarget = context.safeCharacter() + "_" + context.safeExpression() + "_" + safeLayer;
      boolean exactStable = target.equals(stableTarget);
      boolean exactCurrent = target.equals(currentTarget);
      boolean expressionAlias = target.startsWith(context.safeCharacter() + "_")
          && target.endsWith("_" + safeLayer);
      if (!exactStable && !exactCurrent && !expressionAlias) continue;

      if (!context.activeLayers().contains(safeLayer)) {
        findings.add(new Finding(
            Code.DEFERRED_LAYER_TARGET,
            Severity.WARNING,
            target,
            "Declared layer '" + layerId + "' is not visible yet; its transform will be pre-armed for a later compatible [show]",
            "Keep this when intentional, or move the timeline after the compatible [show] to preview the motion immediately",
            false));
        return true;
      }
      if (!exactStable && !exactCurrent) {
        findings.add(new Finding(
            Code.STALE_EXPRESSION_ALIAS,
            Severity.WARNING,
            target,
            "Expression-qualified layer alias belongs to another composition and is being retained for compatibility",
            "Replace it with the stable target '" + stableTarget + "'",
            false));
        return true;
      }

      if (exactCurrent && !currentTarget.equals(stableTarget)) {
        findings.add(new Finding(
            Code.EXPRESSION_SPECIFIC_TARGET,
            Severity.WARNING,
            target,
            "Expression-qualified layer target only resolves while '" + context.expression() + "' is shown",
            "Prefer the stable target '" + stableTarget + "' for shared layers",
            false));
      }

      addExactLayerScopeWarning(layerId, stableTarget, context, findings);
      addPersistentLayerStateWarning(layerId, stableTarget, context, findings);
      return true;
    }
    return false;
  }

  /**
   * Checks a target that may be a layer group of the character, and reports how reliable its name is.
   *
   * @return whether it names a declared group
   */
  private static boolean diagnoseDeclaredGroup(
      String target,
      CharacterContext context,
      List<Finding> findings
  ) {
    for (VnCharacter.LayerGroup group : context.character().getLayerGroups().values()) {
      if (group == null) continue;
      String safeGroup = selectorSafeName(group.id());
      if (safeGroup.isBlank()) continue;
      String stableTarget = context.safeCharacter() + "_" + safeGroup;
      String currentTarget = context.safeCharacter() + "_" + context.safeExpression() + "_" + safeGroup;
      boolean exactStable = target.equals(stableTarget);
      boolean exactCurrent = target.equals(currentTarget);
      boolean expressionAlias = target.startsWith(context.safeCharacter() + "_")
          && target.endsWith("_" + safeGroup);
      if (!exactStable && !exactCurrent && !expressionAlias) continue;

      boolean memberVisible = group.layerIds().stream()
          .map(VnTimelineDiagnostics::selectorSafeName)
          .anyMatch(context.activeLayers()::contains);
      if (!memberVisible) {
        findings.add(new Finding(
            Code.DEFERRED_GROUP_TARGET,
            Severity.WARNING,
            target,
            "Layer group '" + group.id() + "' has no visible member yet; its transform will be pre-armed",
            "Keep this when intentional, or move the timeline after a compatible [show]",
            false));
        return true;
      }
      if (!exactStable && !exactCurrent) {
        findings.add(new Finding(
            Code.STALE_EXPRESSION_ALIAS,
            Severity.WARNING,
            target,
            "Expression-qualified group alias belongs to another composition and is being retained for compatibility",
            "Replace it with the stable group target '" + stableTarget + "'",
            false));
      } else if (exactCurrent && !currentTarget.equals(stableTarget)) {
        findings.add(new Finding(
            Code.EXPRESSION_SPECIFIC_TARGET,
            Severity.WARNING,
            target,
            "Expression-qualified group target only resolves while '" + context.expression() + "' is shown",
            "Prefer the stable group target '" + stableTarget + "'",
            false));
      }
      return true;
    }
    return false;
  }

  /** Reports that a layer has variants in a group of at least two layers. At most one group is named. */
  private static void addExactLayerScopeWarning(
      String layerId,
      String stableTarget,
      CharacterContext context,
      List<Finding> findings
  ) {
    for (VnCharacter.LayerGroup group : context.character().getLayerGroups().values()) {
      if (group == null || group.layerIds().size() < 2 || !group.containsLayerId(layerId)) continue;
      String groupTarget = context.safeCharacter() + "_" + selectorSafeName(group.id());
      findings.add(new Finding(
          Code.EXACT_LAYER_REPLACEMENT_SCOPE,
          Severity.INFO,
          stableTarget,
          "This exact layer has variants in group '" + group.id()
              + "'; the renderer will infer the replacement lane when the match is unique",
          "Use '" + groupTarget + "' only when you want an explicit override or the inferred lane is ambiguous",
          false));
      return;
    }
  }

  /** Reports that a layer's movement lasts, if there is an expression that doesn't show the layer. */
  private static void addPersistentLayerStateWarning(
      String layerId,
      String stableTarget,
      CharacterContext context,
      List<Finding> findings
  ) {
    String safeLayer = selectorSafeName(layerId);
    boolean hiddenByAnotherExpression = context.character().getExpressionLayerIdsByName().values().stream()
        .map(layerIds -> layerIds.stream().map(VnTimelineDiagnostics::selectorSafeName).toList())
        .anyMatch(layerIds -> !layerIds.contains(safeLayer));
    if (!hiddenByAnotherExpression) return;
    findings.add(new Finding(
        Code.PERSISTENT_LAYER_STATE,
        Severity.WARNING,
        stableTarget,
        "Layer proxy state persists while absent, follows a uniquely inferred replacement lane, and applies again if this layer returns",
        "Author an explicit reset before reusing $" + layerId
            + " when that persistence is not intended",
        false));
  }

  /** Takes over the findings of the general check. Its errors block the timeline. */
  private static void addTimelineDataFindings(TimelineData data, List<Finding> findings) {
    for (TimelineDataDiagnostics.Message message : TimelineDataDiagnostics.diagnose(data)) {
      Severity severity = switch (message.severity()) {
        case ERROR -> Severity.ERROR;
        case WARNING -> Severity.WARNING;
        case INFO -> Severity.INFO;
      };
      findings.add(new Finding(
          Code.TIMELINE_DATA,
          severity,
          message.target(),
          message.description(),
          message.quickFix(),
          severity == Severity.ERROR));
    }
  }

  /**
   * Returns the characters on stage by id, including those that lost their position to another character but
   * are still shown where a timeline moved them. If a character is shown several times, one of its appearances
   * is used.
   */
  private static Map<String, VnState.CharacterSlot> activeSlotsByCharacter(VnState state) {
    Map<String, VnState.CharacterSlot> slots = new LinkedHashMap<>();
    for (VnState.CharacterSlot slot : state.getVisibleCharacters().values()) {
      if (slot != null && slot.getCharacterId() != null && !slot.getCharacterId().isBlank()) {
        slots.put(slot.getCharacterId(), slot);
      }
    }
    for (VnState.DetachedCharacterSlot detached : state.getDetachedCharacters().values()) {
      VnState.CharacterSlot slot = detached == null ? null : detached.getSlot();
      if (slot != null && slot.getCharacterId() != null && !slot.getCharacterId().isBlank()) {
        slots.put(slot.getCharacterId(), slot);
      }
    }
    return slots;
  }

  /** Creates an error that keeps the timeline from being played. */
  private static Finding blocking(Code code, String target, String description, String quickFix) {
    return new Finding(code, Severity.ERROR, target, description, quickFix, true);
  }

  static String selectorSafeName(String raw) {
    String value = raw == null ? "" : raw.trim();
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      out.append(Character.isLetterOrDigit(ch) || ch == '_' || ch == '-' ? ch : '_');
    }
    String cleaned = out.toString().replaceAll("_+", "_");
    while (cleaned.startsWith("_")) cleaned = cleaned.substring(1);
    while (cleaned.endsWith("_")) cleaned = cleaned.substring(0, cleaned.length() - 1);
    return cleaned;
  }
}
