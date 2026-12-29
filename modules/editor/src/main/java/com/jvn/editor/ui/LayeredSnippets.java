package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Writes the VNS lines that declare and show a chosen combination of layers. */
final class LayeredSnippets {

  private LayeredSnippets() {}

  /**
   * Writes a {@code @charlayer} line for each selected layer and the {@code @charpreset} that combines them. Declares
   * {@code fallbackPath} as the only layer if nothing usable is selected.
   */
  static CharpresetSnippet buildCharpresetSnippet(
      String characterId, String expression, String fallbackPath, List<LayerSelection> selected) {
    Map<String, Integer> layerIdCounts = new HashMap<>();
    StringBuilder declarations = new StringBuilder();
    StringBuilder presetSpec = new StringBuilder();
    List<String> layerRefs = new ArrayList<>();

    if (selected.isEmpty()) {
      String layerId = nextLayerId(layerIdCounts, "base");
      declarations.append("@charlayer ")
          .append(characterId).append(' ')
          .append(layerId).append(' ')
          .append(fallbackPath)
          .append('\n');
      presetSpec.append('$').append(layerId);
      layerRefs.add("base");
    } else {
      for (LayerSelection selection : selected) {
        LayerOption option = selection.option();
        if (option == null) continue;
        String relativePath = option.relativePath == null ? "" : option.relativePath.trim();
        if (relativePath.isBlank()) continue;

        String declaredLayerId = sanitizeId(option.layerId);
        String groupId = sanitizeId(selection.group());
        String labelId = sanitizeId(option.label);
        String baseLayerId = !declaredLayerId.isBlank()
            ? declaredLayerId
            : sanitizeId((groupId.isBlank() ? "layer" : groupId) + "_" + (labelId.isBlank() ? "variant" : labelId));
        if (baseLayerId.isBlank()) baseLayerId = "layer";
        String layerId = nextLayerId(layerIdCounts, baseLayerId);

        declarations.append("@charlayer ")
            .append(characterId).append(' ')
            .append(layerId).append(' ')
            .append(relativePath)
            .append('\n');
        String layerRef = !declaredLayerId.isBlank()
            ? layerId
            : !groupId.isBlank() && !labelId.isBlank()
            ? groupId + "=" + labelId
            : layerId;
        if (presetSpec.length() > 0) presetSpec.append(" | ");
        presetSpec.append('$').append(layerRef);
        layerRefs.add(layerRef);
      }
    }

    if (presetSpec.length() == 0) {
      String layerId = nextLayerId(layerIdCounts, "base");
      declarations.append("@charlayer ")
          .append(characterId).append(' ')
          .append(layerId).append(' ')
          .append(fallbackPath)
          .append('\n');
      presetSpec.append('$').append(layerId);
      layerRefs.add("base");
    }

    String presetLine = "@charpreset " + characterId + " " + expression + " " + presetSpec;
    return new CharpresetSnippet(declarations.toString(), presetLine, List.copyOf(layerRefs));
  }

  /** Writes a {@code [show]} line that names the layers directly, or the preset if there are none. */
  static String buildInlineCompositeShowSnippet(String characterId, CharpresetSnippet charpreset, String expression) {
    String inlineExpression = formatInlineLayerExpressionToken(charpreset.layerRefs());
    if (inlineExpression.isBlank()) {
      inlineExpression = formatPresetShowExpressionToken(expression);
    }
    return formatShowSnippet(characterId, inlineExpression);
  }

  /** Returns the reference to a preset, such as {@code @happy}. A blank name becomes neutral. */
  static String formatPresetShowExpressionToken(String expression) {
    String normalized = sanitizeId(expression);
    if (normalized.isBlank()) normalized = "neutral";
    return "@" + normalized;
  }

  /** Joins layer references for a {@code [show]} line, such as {@code $body+$eyes=open}. */
  static String formatInlineLayerExpressionToken(List<String> layerRefs) {
    if (layerRefs == null || layerRefs.isEmpty()) return "";
    StringBuilder out = new StringBuilder();
    for (String layerRef : layerRefs) {
      String normalized = normalizeLayerReferenceToken(layerRef);
      if (normalized.isBlank()) continue;
      if (out.length() > 0) out.append('+');
      out.append('$').append(normalized);
    }
    return out.toString();
  }

  /** Cleans up a layer ID or a {@code group=variant} reference. Returns an empty text if nothing is left. */
  private static String normalizeLayerReferenceToken(String layerRef) {
    String raw = layerRef == null ? "" : layerRef.trim();
    if (raw.isBlank()) return "";
    int eq = raw.indexOf('=');
    if (eq > 0 && eq < raw.length() - 1) {
      String group = sanitizeId(raw.substring(0, eq));
      String variant = sanitizeId(raw.substring(eq + 1));
      if (!group.isBlank() && !variant.isBlank()) {
        return group + "=" + variant;
      }
      if (!group.isBlank()) return group;
      return variant;
    }
    return sanitizeId(raw);
  }

  /** Writes a {@code [show]} line in the center, with placeholders for blank values. */
  static String formatShowSnippet(String characterId, String expressionToken) {
    String normalizedCharacterId = sanitizeId(characterId);
    if (normalizedCharacterId.isBlank()) normalizedCharacterId = "character_id";
    String normalizedExpression = expressionToken == null ? "" : expressionToken.trim();
    if (normalizedExpression.isBlank()) normalizedExpression = "@neutral";
    return "[show " + normalizedCharacterId + " center " + normalizedExpression + "]";
  }

  /** Returns the ID, with a number added from its second use on, and counts the use. */
  private static String nextLayerId(Map<String, Integer> counts, String base) {
    String normalizedBase = sanitizeId(base);
    if (normalizedBase.isBlank()) normalizedBase = "layer";
    int next = counts.getOrDefault(normalizedBase, 0) + 1;
    counts.put(normalizedBase, next);
    return next <= 1 ? normalizedBase : (normalizedBase + "_" + next);
  }

  /** The option chosen for a group. */
  record LayerSelection(String group, LayerOption option) {}

  /** Generated declarations. {@code layerRefs} are the references that the preset line uses. */
  record CharpresetSnippet(String declarations, String presetLine, List<String> layerRefs) {}
}
