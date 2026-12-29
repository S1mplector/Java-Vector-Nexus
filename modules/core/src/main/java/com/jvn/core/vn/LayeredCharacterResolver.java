package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds the layers that a script means, and which layers correspond to one another in different expressions.
 *
 * <p>Characters can be built from layers such as a body, eyes and a mouth. Scripts refer to a layer as
 * {@code eyes_happy} or {@code eyes=happy}, with a character in front if it belongs to another one
 * ({@code shared.eyes=happy}), or with the wildcards {@code *} and {@code ?} for several layers.
 *
 * <p>When an expression changes, the renderer keeps layers that both expressions have and lets the others
 * replace one another. Layers rarely say what they replace, so {@link #inferReplacementLayerId} guesses it from
 * the body parts in their names. The same rule lets a timeline that moved one arm picture go on with the next
 * one.
 */
public final class LayeredCharacterResolver {
  /** Characters that separate the group of a layer id from its variant, besides {@code =}. */
  private static final char[] GROUP_VARIANT_SEPARATORS = {'_', '-', '/', '.', ':'};
  /** Words in a layer id that name a body part. */
  private static final Set<String> ANATOMICAL_TOKENS = Set.of(
      "body", "neck", "head", "face", "mouth", "eye", "eyes", "brow", "brows",
      "hair", "arm", "arms", "hand", "hands", "leg", "legs", "foot", "feet",
      "torso", "chest", "hip", "hips", "shoulder", "shoulders");
  /** Words that make a body part more specific if they follow it, as in {@code arm_left}. */
  private static final Set<String> LANE_MODIFIERS = Set.of(
      "front", "behind", "back", "rear", "left", "right", "upper", "lower");

  private LayeredCharacterResolver() {
  }

  /**
   * A reference split into its parts.
   *
   * @param characterId the character, or an empty text if unknown
   * @param localId the rest of the reference, such as a layer id or a pattern
   */
  public record CharacterRef(String characterId, String localId) {}
  /**
   * A layer that a reference stands for.
   *
   * @param characterId character that has the layer
   * @param layerId id of the layer
   * @param path image of the layer
   */
  public record LayerMatch(String characterId, String layerId, String path) {}
  /**
   * A layer that takes the place of another when the expression changes.
   *
   * @param fromLayerId layer of the old expression
   * @param toLayerId layer of the new expression
   */
  public record LayerChange(String fromLayerId, String toLayerId) {}
  /**
   * How the layers of two expressions differ.
   *
   * @param unchangedLayerIds layers in both expressions
   * @param changedPairs layers that replace one another
   * @param addedLayerIds layers only in the new expression, without a counterpart
   * @param removedLayerIds layers only in the old expression, without a counterpart
   */
  public record ExpressionLayerDiff(
      List<String> unchangedLayerIds,
      List<LayerChange> changedPairs,
      List<String> addedLayerIds,
      List<String> removedLayerIds) {}

  /**
   * Compares the layers of two expressions. The renderer uses this to leave unchanged layers alone during a
   * crossfade, while only the others fade.
   *
   * <p>For each layer that is only in the old expression, a replacement is sought among those that are only in
   * the new one, see {@link #inferReplacementLayerId}. Each new layer replaces at most one old layer.
   *
   * @param fromLayerIds layers of the old expression; {@code null} counts as empty
   * @param toLayerIds layers of the new expression; {@code null} counts as empty
   * @return the differences, never {@code null}. The lists keep the order of the expressions.
   */
  public static ExpressionLayerDiff diffExpressionLayers(List<String> fromLayerIds, List<String> toLayerIds) {
    List<String> from = fromLayerIds == null ? List.of() : fromLayerIds;
    List<String> to = toLayerIds == null ? List.of() : toLayerIds;
    Set<String> toSet = new LinkedHashSet<>(to);

    List<String> unchanged = new ArrayList<>();
    List<String> removedCandidates = new ArrayList<>();
    for (String layerId : from) {
      if (toSet.contains(layerId)) {
        unchanged.add(layerId);
      } else {
        removedCandidates.add(layerId);
      }
    }

    Set<String> fromSet = new LinkedHashSet<>(from);
    List<String> addedCandidates = new ArrayList<>();
    for (String layerId : to) {
      if (!fromSet.contains(layerId)) {
        addedCandidates.add(layerId);
      }
    }

    List<LayerChange> changedPairs = new ArrayList<>();
    List<String> removed = new ArrayList<>();
    List<String> remainingAdded = new ArrayList<>(addedCandidates);
    for (String removedId : removedCandidates) {
      String replacement = inferReplacementLayerId(removedId, remainingAdded);
      if (replacement != null) {
        changedPairs.add(new LayerChange(removedId, replacement));
        remainingAdded.remove(replacement);
      } else {
        removed.add(removedId);
      }
    }

    return new ExpressionLayerDiff(unchanged, changedPairs, remainingAdded, removed);
  }

  /**
   * Splits a reference such as {@code shared.eyes=happy} into character and layer. The first dot or colon
   * separates them, but only if it isn't at the start and comes before a {@code =}. Without one, the whole
   * reference is the layer.
   *
   * <p>Since layer ids may contain dots and colons themselves, an id such as {@code eyes.happy} is read as
   * character {@code eyes} with layer {@code happy}.
   *
   * @param rawRef the reference; {@code null} counts as empty
   * @param defaultCharacterId character to use if the reference names none; may be {@code null}
   * @return the parts, never {@code null}
   */
  public static CharacterRef parseReference(String rawRef, String defaultCharacterId) {
    String ref = rawRef == null ? "" : rawRef.trim();
    String characterId = defaultCharacterId == null ? "" : defaultCharacterId.trim();
    String localId = ref;

    int eq = ref.indexOf('=');
    int sep = characterSeparatorIndex(ref, eq);
    if (sep > 0) {
      characterId = ref.substring(0, sep).trim();
      localId = ref.substring(sep + 1).trim();
    }

    return new CharacterRef(characterId, localId);
  }

  /**
   * Returns the image of the first layer that a reference matches. With wildcards, this is the first layer in
   * alphabetical order.
   *
   * @param layersByCharacter image paths by layer id, by character id
   * @param defaultCharacterId character to use if the reference names none
   * @param rawRef the reference, such as {@code eyes=happy}
   * @return path of the image, or {@code null} if nothing matches
   */
  public static String resolveLayerPath(Map<String, ? extends Map<String, String>> layersByCharacter,
                                        String defaultCharacterId,
                                        String rawRef) {
    List<LayerMatch> matches = resolveLayerMatches(layersByCharacter, defaultCharacterId, rawRef);
    return matches.isEmpty() ? null : matches.get(0).path();
  }

  /**
   * Finds the layers that a reference stands for. A reference without wildcards gives at most one layer and may
   * be spelled in any of the ways in {@link #candidateLayerIds}. One with wildcards, such as {@code body_*},
   * gives all matching layers; it must match the declared spelling, including its case. Layer groups use this
   * to cover many variants without listing them.
   *
   * @param layersByCharacter image paths by layer id, by character id. Layers without a path are left out.
   * @param defaultCharacterId character to use if the reference names none
   * @param rawRef the reference; blank matches nothing
   * @return the layers, sorted by id; empty if there are none
   */
  public static List<LayerMatch> resolveLayerMatches(
      Map<String, ? extends Map<String, String>> layersByCharacter,
      String defaultCharacterId,
      String rawRef
  ) {
    if (layersByCharacter == null || rawRef == null || rawRef.isBlank()) return List.of();
    CharacterRef ref = parseReference(rawRef, defaultCharacterId);
    if (ref.characterId() == null || ref.characterId().isBlank()
        || ref.localId() == null || ref.localId().isBlank()) {
      return List.of();
    }
    Map<String, String> layerMap = layersByCharacter.get(ref.characterId());
    if (layerMap == null || layerMap.isEmpty()) return List.of();

    String localId = ref.localId();
    if (!containsGlob(localId)) {
      for (String candidate : candidateLayerIds(localId)) {
        String path = layerMap.get(candidate);
        if (path != null && !path.isBlank()) {
          return List.of(new LayerMatch(ref.characterId(), candidate, path.trim()));
        }
      }
      return List.of();
    }

    return layerMap.entrySet().stream()
        .filter(entry -> entry.getKey() != null && globMatches(localId, entry.getKey()))
        .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
        .sorted(Map.Entry.comparingByKey())
        .map(entry -> new LayerMatch(ref.characterId(), entry.getKey(), entry.getValue().trim()))
        .toList();
  }

  /** Returns whether a text contains the wildcards {@code *} or {@code ?}. */
  public static boolean containsGlob(String value) {
    return value != null && (value.indexOf('*') >= 0 || value.indexOf('?') >= 0);
  }

  /**
   * Joins {@code @chargroup} and {@code @charpreset} declarations that go on in the next line with a backslash
   * at the end. The lines that were joined become empty, so every other line keeps its number and errors are
   * still reported at the right place.
   *
   * @param source text of a script; {@code null} counts as empty
   * @return the script with one declaration per line and {@code \n} as line separator
   */
  public static String collapseLayerDirectiveContinuations(String source) {
    if (source == null || source.isEmpty()) return source == null ? "" : source;
    String[] lines = source.split("\\R", -1);
    for (int start = 0; start < lines.length; start++) {
      String trimmed = lines[start] == null ? "" : lines[start].trim();
      if (!startsLayerDirective(trimmed) || !hasTrailingContinuation(trimmed)) continue;
      StringBuilder logical = new StringBuilder(lines[start]);
      int cursor = start;
      while (hasTrailingContinuation(logical.toString().trim()) && cursor + 1 < lines.length) {
        String withoutSlash = removeTrailingContinuation(logical.toString());
        logical.setLength(0);
        logical.append(withoutSlash).append(' ').append(lines[++cursor].trim());
        lines[cursor] = "";
      }
      lines[start] = logical.toString();
      start = cursor;
    }
    return String.join("\n", lines);
  }

  /**
   * Returns whether a line begins a declaration that may go on in the next line.
   *
   * @param trimmed line without surrounding spaces
   */
  private static boolean startsLayerDirective(String trimmed) {
    if (trimmed == null) return false;
    return trimmed.regionMatches(true, 0, "@chargroup", 0, "@chargroup".length())
        || trimmed.regionMatches(true, 0, "@charpreset", 0, "@charpreset".length());
  }

  /** Returns whether the last character of a text, apart from whitespace, is a backslash. */
  private static boolean hasTrailingContinuation(String value) {
    if (value == null) return false;
    int index = value.length() - 1;
    while (index >= 0 && Character.isWhitespace(value.charAt(index))) index--;
    return index >= 0 && value.charAt(index) == '\\';
  }

  /**
   * Removes the backslash at the end of a line and the spaces before it. A line without one is returned as it
   * is.
   */
  private static String removeTrailingContinuation(String value) {
    if (value == null || value.isEmpty()) return "";
    int index = value.length() - 1;
    while (index >= 0 && Character.isWhitespace(value.charAt(index))) index--;
    if (index >= 0 && value.charAt(index) == '\\') {
      return value.substring(0, index).stripTrailing();
    }
    return value;
  }

  /**
   * Compares a text with a pattern in which {@code *} stands for any number of characters and {@code ?} for
   * exactly one. Case matters.
   *
   * @return whether the whole text matches; {@code false} if either is {@code null}
   */
  static boolean globMatches(String pattern, String value) {
    if (pattern == null || value == null) return false;
    int patternIndex = 0;
    int valueIndex = 0;
    int starIndex = -1;
    int starValueIndex = -1;
    while (valueIndex < value.length()) {
      if (patternIndex < pattern.length()
          && (pattern.charAt(patternIndex) == '?' || pattern.charAt(patternIndex) == value.charAt(valueIndex))) {
        patternIndex++;
        valueIndex++;
      } else if (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') {
        starIndex = patternIndex++;
        starValueIndex = valueIndex;
      } else if (starIndex >= 0) {
        patternIndex = starIndex + 1;
        valueIndex = ++starValueIndex;
      } else {
        return false;
      }
    }
    while (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') patternIndex++;
    return patternIndex == pattern.length();
  }

  /**
   * Returns the spellings under which a layer may be declared, the given one first. {@code eyes_happy} also
   * gives {@code eyes=happy}, {@code eyes-happy} and so on. Only the first separator of the id is varied.
   *
   * @param rawLayerId id from a script; may be {@code null}
   * @return the spellings without duplicates; empty for a blank id
   */
  public static List<String> candidateLayerIds(String rawLayerId) {
    String layerId = rawLayerId == null ? "" : rawLayerId.trim();
    if (layerId.isBlank()) {
      return List.of();
    }

    Set<String> candidates = new LinkedHashSet<>();
    candidates.add(layerId);

    GroupVariant groupVariant = parseGroupVariant(layerId);
    if (groupVariant != null) {
      candidates.add(groupVariant.groupId() + "=" + groupVariant.variantId());
      for (char separator : GROUP_VARIANT_SEPARATORS) {
        candidates.add(groupVariant.groupId() + separator + groupVariant.variantId());
      }
    }

    return new ArrayList<>(candidates);
  }

  /**
   * Finds the layer that a newly shown layer replaces, so that it can take over how that one was moved. Only
   * layers of the same body part are considered, see {@link #replacementLane}. Among them, the one whose name
   * begins with the most equal words wins, and then the one with the most words in common.
   *
   * <p>If two layers fit equally well, no guess is made. Layers in the same {@code @chargroup} don't need this
   * method, because the group moves them together.
   *
   * @param activeLayerId layer that is shown now
   * @param animatedLayerIds layers that may have been replaced
   * @return the replaced layer, or {@code null} if none fits or the best match isn't unique
   */
  public static String inferReplacementLayerId(
      String activeLayerId,
      Collection<String> animatedLayerIds
  ) {
    if (activeLayerId == null || activeLayerId.isBlank()
        || animatedLayerIds == null || animatedLayerIds.isEmpty()) {
      return null;
    }
    String active = activeLayerId.trim();
    String activeLane = replacementLane(active);
    if (activeLane.isBlank()) return null;

    List<ReplacementCandidate> candidates = new ArrayList<>();
    for (String rawCandidate : animatedLayerIds) {
      if (rawCandidate == null || rawCandidate.isBlank()) continue;
      String candidate = rawCandidate.trim();
      if (active.equals(candidate) || !activeLane.equals(replacementLane(candidate))) continue;
      candidates.add(new ReplacementCandidate(candidate, replacementScore(active, candidate)));
    }
    if (candidates.isEmpty()) return null;
    candidates.sort(Comparator
        .comparingInt(ReplacementCandidate::score).reversed()
        .thenComparing(ReplacementCandidate::layerId));
    ReplacementCandidate best = candidates.get(0);
    if (candidates.size() > 1 && candidates.get(1).score() == best.score()) return null;
    return best.layerId();
  }

  /**
   * Returns the body part that a layer shows, such as {@code arm_left}, taken from the words in its name.
   * Layers with the same part replace one another when the expression changes. A word such as {@code left} or
   * {@code upper} belongs to the part only if it directly follows it. If the name contains no known body part,
   * its first word is returned.
   *
   * @param rawLayerId id of the layer; may be {@code null}
   * @return the part in lower case; empty for an id without letters and digits
   */
  public static String replacementLane(String rawLayerId) {
    List<String> tokens = layerTokens(rawLayerId);
    if (tokens.isEmpty()) return "";
    for (int i = 0; i < tokens.size(); i++) {
      String token = tokens.get(i);
      if (!ANATOMICAL_TOKENS.contains(token)) continue;
      if (i + 1 < tokens.size() && LANE_MODIFIERS.contains(tokens.get(i + 1))) {
        return token + "_" + tokens.get(i + 1);
      }
      return token;
    }
    return tokens.get(0);
  }

  /**
   * Rates how similar two layer names are. Each equal word at the start counts 100, and each word that both
   * contain 1.
   */
  private static int replacementScore(String left, String right) {
    List<String> a = layerTokens(left);
    List<String> b = layerTokens(right);
    int prefix = 0;
    while (prefix < a.size() && prefix < b.size() && a.get(prefix).equals(b.get(prefix))) prefix++;
    Set<String> shared = new LinkedHashSet<>(a);
    shared.retainAll(b);
    return prefix * 100 + shared.size();
  }

  /** Splits a layer id into lower case words. Everything but the letters a to z and digits separates words. */
  private static List<String> layerTokens(String rawLayerId) {
    String normalized = rawLayerId == null ? "" : rawLayerId.trim().toLowerCase(java.util.Locale.ROOT);
    if (normalized.isBlank()) return List.of();
    List<String> tokens = new ArrayList<>();
    for (String token : normalized.split("[^a-z0-9]+")) {
      if (!token.isBlank()) tokens.add(token);
    }
    return tokens;
  }

  /**
   * Returns the index of the dot or colon after the character's name in a reference.
   *
   * @param ref the reference
   * @param eqIndex index of the first {@code =}, or negative if there is none. A separator after it belongs to
   *     the layer.
   * @return the index, or -1 if the reference names no character
   */
  private static int characterSeparatorIndex(String ref, int eqIndex) {
    if (ref == null || ref.isBlank()) {
      return -1;
    }
    int dot = ref.indexOf('.');
    int colon = ref.indexOf(':');
    int sep = -1;
    if (eqIndex >= 0) {
      if (dot > 0 && dot < eqIndex) sep = dot;
      if (colon > 0 && colon < eqIndex) sep = sep < 0 ? colon : Math.min(sep, colon);
      return sep;
    }
    if (dot > 0) sep = dot;
    if (colon > 0) sep = sep < 0 ? colon : Math.min(sep, colon);
    return sep;
  }

  /**
   * Splits a layer id into group and variant, such as {@code eyes} and {@code happy}. A {@code =} takes
   * precedence over the other separators.
   *
   * @return the parts, or {@code null} if the id has no separator with text on both sides
   */
  private static GroupVariant parseGroupVariant(String rawLayerId) {
    String layerId = rawLayerId == null ? "" : rawLayerId.trim();
    if (layerId.isBlank()) {
      return null;
    }

    int eq = layerId.indexOf('=');
    if (eq > 0 && eq < layerId.length() - 1) {
      String group = layerId.substring(0, eq).trim();
      String variant = layerId.substring(eq + 1).trim();
      if (!group.isBlank() && !variant.isBlank()) {
        return new GroupVariant(group, variant);
      }
    }

    int sep = firstGroupVariantSeparator(layerId);
    if (sep > 0 && sep < layerId.length() - 1) {
      String group = layerId.substring(0, sep).trim();
      String variant = layerId.substring(sep + 1).trim();
      if (!group.isBlank() && !variant.isBlank()) {
        return new GroupVariant(group, variant);
      }
    }

    return null;
  }

  /** Returns the index of the first separator that has text on both sides, or -1 if there is none. */
  private static int firstGroupVariantSeparator(String layerId) {
    int best = -1;
    for (char separator : GROUP_VARIANT_SEPARATORS) {
      int idx = layerId.indexOf(separator);
      if (idx > 0 && idx < layerId.length() - 1) {
        best = best < 0 ? idx : Math.min(best, idx);
      }
    }
    return best;
  }

  /**
   * A layer id split into its parts.
   *
   * @param groupId what the layer shows, such as {@code eyes}
   * @param variantId which variant of it, such as {@code happy}
   */
  private record GroupVariant(String groupId, String variantId) {}
  /** A layer that may have been replaced, with its rating from {@link #replacementScore}. */
  private record ReplacementCandidate(String layerId, int score) {}

  /**
   * Removes the options for parent, pivot and origin at the start of a group's declaration, such as
   * {@code parent=body pivot=0.5,1}, so that the list of layers is left.
   *
   * @param rawSpec text after the group's name; {@code null} counts as empty
   * @return the text from the first word that isn't such an option
   */
  public static String stripLeadingGroupOptions(String rawSpec) {
    String spec = rawSpec == null ? "" : rawSpec.trim();
    while (!spec.isBlank()) {
      int split = firstWhitespaceIndex(spec);
      String token = split < 0 ? spec : spec.substring(0, split);
      String lower = token.toLowerCase(Locale.ROOT);
      boolean option = lower.startsWith("parent=")
          || lower.startsWith("parent:")
          || lower.startsWith("in=")
          || lower.startsWith("in:")
          || lower.startsWith("pivot=")
          || lower.startsWith("pivot:")
          || lower.startsWith("origin=")
          || lower.startsWith("origin:");
      if (!option) return spec;
      spec = split < 0 ? "" : spec.substring(split + 1).trim();
    }
    return spec;
  }

  /**
   * Returns the index of the first whitespace character, or -1 if there is none or the text is {@code null}.
   */
  public static int firstWhitespaceIndex(String value) {
    if (value == null) return -1;
    for (int i = 0; i < value.length(); i++) {
      if (Character.isWhitespace(value.charAt(i))) return i;
    }
    return -1;
  }
}
