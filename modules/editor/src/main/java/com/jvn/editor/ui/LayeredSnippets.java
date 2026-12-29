package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the VNS lines that declare and show a chosen combination of layers, for the user to paste into a
 * script. The texts are only built here; nothing is written to a file.
 */
final class LayeredSnippets {

  private LayeredSnippets() {}

  /**
   * Writes a {@code @charlayer} line for each selected layer and the {@code @charpreset} line that combines
   * them.
   *
   * <p>A layer keeps the ID that a script already declares for it. Otherwise the ID is made of its group and
   * label, and the preset refers to it as {@code $group=label}. If two layers would get the same ID, the later
   * ones get a number.
   *
   * @param characterId character the layers belong to, already in the form used in scripts
   * @param expression name of the preset, already in the form used in scripts
   * @param fallbackPath image to declare as the only layer, {@code base}, if nothing usable is selected
   * @param selected chosen layers from bottom to top. Those without an image are left out.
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

  /**
   * Writes a {@code [show]} line that names the layers directly, so that no preset has to be declared. Without
   * any layers, the line refers to the preset.
   *
   * @param charpreset declarations whose layers are shown
   * @param expression name of the preset to fall back to
   */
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

  /**
   * Writes a {@code [show]} line that places the character in the center.
   *
   * @param characterId character to show; a blank one becomes the placeholder {@code character_id}
   * @param expressionToken preset or layers to show; a blank one becomes {@code @neutral}
   */
  static String formatShowSnippet(String characterId, String expressionToken) {
    String normalizedCharacterId = sanitizeId(characterId);
    if (normalizedCharacterId.isBlank()) normalizedCharacterId = "character_id";
    String normalizedExpression = expressionToken == null ? "" : expressionToken.trim();
    if (normalizedExpression.isBlank()) normalizedExpression = "@neutral";
    return "[show " + normalizedCharacterId + " center " + normalizedExpression + "]";
  }

  /**
   * Returns an ID that is unique within one snippet. The first use of a name keeps it, the second one gets
   * {@code _2} and so on.
   *
   * @param counts how often each name was used, which is updated
   * @param base wanted ID
   */
  private static String nextLayerId(Map<String, Integer> counts, String base) {
    String normalizedBase = sanitizeId(base);
    if (normalizedBase.isBlank()) normalizedBase = "layer";
    int next = counts.getOrDefault(normalizedBase, 0) + 1;
    counts.put(normalizedBase, next);
    return next <= 1 ? normalizedBase : (normalizedBase + "_" + next);
  }

  /**
   * The option chosen for a group.
   *
   * @param group name of the group
   * @param option chosen image; {@code null} and options without a path are left out of the snippet
   */
  record LayerSelection(String group, LayerOption option) {}

  /**
   * Generated declarations.
   *
   * @param declarations the {@code @charlayer} lines, each with a line break at the end
   * @param presetLine the {@code @charpreset} line without a line break
   * @param layerRefs references to the layers as in the preset line, without {@code $}. If the fallback image
   *     is used, the only one is {@code base}.
   */
  record CharpresetSnippet(String declarations, String presetLine, List<String> layerRefs) {}
}
