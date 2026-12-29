package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;
import static com.jvn.editor.ui.LayeredAssetNames.sanitizeLabel;
import static com.jvn.editor.ui.LayeredAssetNames.parentPath;
import static com.jvn.editor.ui.LayeredAssetNames.takeLastPathToken;
import static com.jvn.editor.ui.LayeredAssetNames.normalizeGroupToken;
import static com.jvn.editor.ui.LayeredAssetNames.deriveSetIdFromRelative;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jvn.core.vn.LayeredCharacterResolver;

/**
 * Collects the layered characters that a project's VNS scripts declare with {@code @charlayer},
 * {@code @chargroup} and {@code @charpreset}, and the complete sprites declared with {@code @charimg}.
 *
 * <p>The editor needs more than the game does: besides the layers of each preset, it wants to know which layers
 * are alternatives and which can be shown together. Scripts don't say this, so {@link #inferGroupLabel} guesses
 * it from the IDs, and presets that use two layers of the same group at once correct the guess.
 *
 * <p>Images aren't opened and don't need to exist. Loading reads all scripts, so it takes a moment for large
 * projects.
 */
public final class LayeredCharacterProjectCatalog {
  private static final Pattern CHARLAYER_PATTERN =
      Pattern.compile("^\\s*@charlayer\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern CHARGROUP_PATTERN =
      Pattern.compile("^\\s*@chargroup\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern CHARPRESET_PATTERN =
      Pattern.compile("^\\s*@charpreset\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

  private LayeredCharacterProjectCatalog() {}

  /**
   * Reads the declarations of every {@code .vns} file below the scripts folder. The files are read in the order
   * of their paths, and if something is declared twice, the last one counts.
   *
   * @param projectRoot project folder; may be {@code null}
   * @return the catalog. It is empty without a scripts folder, and also if any of the files can't be read.
   */
  static Catalog load(File projectRoot) {
    if (projectRoot == null || !projectRoot.isDirectory()) return Catalog.empty();
    Path scriptsRoot = ScriptEditorWorkspaceModel.resolveScriptsRoot(projectRoot);
    if (scriptsRoot == null || !Files.isDirectory(scriptsRoot)) return Catalog.empty();

    Map<String, String> sources = new LinkedHashMap<>();
    try (var stream = Files.walk(scriptsRoot, 16)) {
      List<Path> files = stream
          .filter(Files::isRegularFile)
          .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".vns"))
          .sorted(Comparator.comparing(path -> path.toString().toLowerCase(Locale.ROOT)))
          .toList();
      for (Path file : files) {
        String sourceName = scriptsRoot.relativize(file).toString().replace('\\', '/');
        sources.put(sourceName, Files.readString(file, StandardCharsets.UTF_8));
      }
    } catch (IOException ex) {
      return Catalog.empty();
    }
    return parseSources(sources);
  }

  /**
   * Returns the layers of every preset in a project, by character ID and then by preset name. Presets without a
   * usable layer are left out.
   *
   * <p>The {@code layerId} of the results is the group in which {@link #load} has put the layer, not the ID
   * from the script. Each group occurs at most once in a preset.
   *
   * @param projectRoot project folder; may be {@code null}
   * @return unmodifiable maps in the order of the declarations
   */
  public static Map<String, Map<String, List<ExpressionLayer>>> loadExpressionPresets(File projectRoot) {
    Catalog catalog = load(projectRoot);
    if (catalog.setsById().isEmpty()) return Map.of();

    LinkedHashMap<String, LinkedHashMap<String, List<ExpressionLayer>>> mutable = new LinkedHashMap<>();
    for (DeclaredSet set : catalog.setsById().values()) {
      if (set == null || set.characterId() == null || set.characterId().isBlank()
          || set.presets() == null || set.presets().isEmpty()) {
        continue;
      }
      LinkedHashMap<String, List<ExpressionLayer>> expressions =
          mutable.computeIfAbsent(set.characterId().trim(), key -> new LinkedHashMap<>());
      for (DeclaredPreset preset : set.presets().values()) {
        if (preset == null || preset.name() == null || preset.name().isBlank()
            || preset.selectionsByGroup() == null || preset.selectionsByGroup().isEmpty()) {
          continue;
        }
        List<ExpressionLayer> layers = preset.selectionsByGroup().entrySet().stream()
            .filter(entry -> entry.getKey() != null && !entry.getKey().isBlank()
                && entry.getValue() != null && !entry.getValue().isBlank())
            .map(entry -> new ExpressionLayer(entry.getKey().trim(), entry.getValue().trim()))
            .toList();
        if (!layers.isEmpty()) expressions.put(preset.name().trim(), layers);
      }
    }

    LinkedHashMap<String, Map<String, List<ExpressionLayer>>> resolved = new LinkedHashMap<>();
    for (Map.Entry<String, LinkedHashMap<String, List<ExpressionLayer>>> entry : mutable.entrySet()) {
      resolved.put(entry.getKey(), java.util.Collections.unmodifiableMap(entry.getValue()));
    }
    return java.util.Collections.unmodifiableMap(resolved);
  }

  /** Reads the declarations in script texts, given by file name. */
  static Catalog parseSources(Map<String, String> sources) {
    if (sources == null || sources.isEmpty()) return Catalog.empty();

    Map<String, Map<String, String>> spritesByCharacter = new LinkedHashMap<>();
    Map<String, LinkedHashMap<String, String>> layersByCharacter = new LinkedHashMap<>();
    Map<String, LinkedHashMap<String, String>> rawGroupsByCharacter = new LinkedHashMap<>();
    Map<String, LinkedHashMap<String, String>> rawPresetsByCharacter = new LinkedHashMap<>();

    List<Map.Entry<String, String>> orderedSources = new ArrayList<>(sources.entrySet());
    orderedSources.sort(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER));
    for (Map.Entry<String, String> entry : orderedSources) {
      parseSource(entry.getValue(), spritesByCharacter, layersByCharacter, rawGroupsByCharacter, rawPresetsByCharacter);
    }

    Map<String, LinkedHashMap<String, List<ResolvedLayer>>> resolvedPresetsByCharacter = new LinkedHashMap<>();
    Map<String, Set<String>> splitLayerIdsByCharacter = new LinkedHashMap<>();
    for (Map.Entry<String, LinkedHashMap<String, String>> entry : rawPresetsByCharacter.entrySet()) {
      String characterId = entry.getKey();
      LinkedHashMap<String, List<ResolvedLayer>> resolvedPresets = new LinkedHashMap<>();
      Map<String, List<ResolvedLayer>> memo = new LinkedHashMap<>();
      for (String presetId : entry.getValue().keySet()) {
        List<ResolvedLayer> resolved = resolvePreset(
            layersByCharacter,
            rawGroupsByCharacter,
            rawPresetsByCharacter,
            characterId,
            presetId,
            memo,
            new ArrayDeque<>());
        if (!resolved.isEmpty()) {
          resolvedPresets.put(presetId, List.copyOf(resolved));
        }
      }
      if (!resolvedPresets.isEmpty()) {
        resolvedPresetsByCharacter.put(characterId, resolvedPresets);
        splitLayerIdsByCharacter.put(characterId, findSplitLayerIds(characterId, resolvedPresets));
      }
    }

    Map<String, MutableDeclaredSet> setsById = new LinkedHashMap<>();
    for (Map.Entry<String, LinkedHashMap<String, String>> entry : layersByCharacter.entrySet()) {
      String characterId = entry.getKey();
      LinkedHashMap<String, String> layers = entry.getValue();
      if (layers == null || layers.isEmpty()) continue;

      String setId = chooseSetId(characterId, layers);
      if (setId.isBlank()) continue;
      MutableDeclaredSet set = uniqueSet(setsById, setId, characterId);

      Set<String> splitLayerIds = splitLayerIdsByCharacter.getOrDefault(characterId, Set.of());
      Map<String, String> finalGroupByLayerId = new LinkedHashMap<>();
      int order = 0;
      for (Map.Entry<String, String> layerEntry : layers.entrySet()) {
        String layerId = layerEntry.getKey() == null ? "" : layerEntry.getKey().trim();
        String relativePath = normalizeRelativePath(layerEntry.getValue());
        if (layerId.isBlank() || relativePath.isBlank()) continue;

        GroupLabel raw = inferGroupLabel(layerId, relativePath);
        String finalGroup = splitLayerIds.contains(layerId) ? sanitizeId(layerId) : raw.groupId();
        if (finalGroup.isBlank()) {
          finalGroup = raw.groupId().isBlank() ? sanitizeId(layerId) : raw.groupId();
        }
        if (finalGroup.isBlank()) finalGroup = "layer";

        String label = raw.label();
        if (label.isBlank()) {
          label = sanitizeLabel(layerId);
        }
        if (label.isBlank()) label = "default";

        finalGroupByLayerId.put(layerId, finalGroup);
        set.addOption(new DeclaredOption(layerId, finalGroup, label, relativePath, order++));
      }

      LinkedHashMap<String, List<ResolvedLayer>> resolvedPresets =
          resolvedPresetsByCharacter.getOrDefault(characterId, new LinkedHashMap<>());
      for (Map.Entry<String, List<ResolvedLayer>> presetEntry : resolvedPresets.entrySet()) {
        LinkedHashMap<String, String> selectionsByGroup = new LinkedHashMap<>();
        for (ResolvedLayer resolvedLayer : presetEntry.getValue()) {
          if (!Objects.equals(characterId, resolvedLayer.characterId())) continue;
          String layerId = resolvedLayer.layerId();
          if (layerId == null || layerId.isBlank()) continue;
          String groupId = finalGroupByLayerId.get(layerId);
          if (groupId == null || groupId.isBlank()) continue;
          String relativePath = normalizeRelativePath(resolvedLayer.relativePath());
          if (relativePath.isBlank()) continue;
          selectionsByGroup.put(groupId, relativePath);
        }
        if (!selectionsByGroup.isEmpty()) {
          set.addPreset(new DeclaredPreset(presetEntry.getKey(), selectionsByGroup));
        }
      }
    }

    LinkedHashMap<String, DeclaredSet> immutableSets = new LinkedHashMap<>();
    for (MutableDeclaredSet set : setsById.values()) {
      immutableSets.put(set.setId, set.freeze());
    }
    return new Catalog(immutableSets, spritesByCharacter);
  }

  /**
   * Guesses from a layer's ID which part of the character it shows and which variant of it. The first word is
   * the group and the rest the label, so {@code eyes_open} is the variant {@code open} of {@code eyes}. Two
   * kinds of IDs differ: {@code arm_left_up} is the variant {@code up} of {@code arm_left}, and
   * {@code body_arms_up} the variant {@code up} of {@code body_arms}. An ID of one word is both group and
   * label.
   *
   * @param layerId ID from the script. If it is blank, folder and file name are used instead.
   * @param relativePath path of the image; may be {@code null}
   */
  static GroupLabel inferGroupLabel(String layerId, String relativePath) {
    String normalizedLayerId = sanitizeId(layerId);
    if (!normalizedLayerId.isBlank()) {
      int eq = normalizedLayerId.indexOf('=');
      if (eq > 0 && eq < normalizedLayerId.length() - 1) {
        String group = normalizedLayerId.substring(0, eq);
        String label = sanitizeLabel(normalizedLayerId.substring(eq + 1));
        return new GroupLabel(group, label);
      }

      String[] tokens = normalizedLayerId.split("_+");
      if (tokens.length == 1) {
        return new GroupLabel(tokens[0], sanitizeLabel(tokens[0]));
      }
      if ("arm".equals(tokens[0]) && tokens.length >= 3) {
        return new GroupLabel(
            "arm_" + tokens[1],
            sanitizeLabel(String.join("_", java.util.Arrays.copyOfRange(tokens, 2, tokens.length))));
      }
      if ("body".equals(tokens[0]) && tokens.length >= 3 && tokens[1].contains("arm")) {
        return new GroupLabel(
            "body_arms",
            sanitizeLabel(String.join("_", java.util.Arrays.copyOfRange(tokens, 2, tokens.length))));
      }
      return new GroupLabel(
          tokens[0],
          sanitizeLabel(String.join("_", java.util.Arrays.copyOfRange(tokens, 1, tokens.length))));
    }

    String group = inferGroupFromSetSubfolder(relativePath);
    if (group.isBlank() && relativePath != null) {
      group = sanitizeId(takeLastPathToken(parentPath(relativePath)));
    }
    String label = "";
    if (relativePath != null && !relativePath.isBlank()) {
      String base = takeLastPathToken(relativePath);
      int dot = base.lastIndexOf('.');
      if (dot > 0) base = base.substring(0, dot);
      label = LayeredAssetNames.labelAfterGroup(base, group, LayeredAssetNames::normalizeGroupToken);
    }
    return new GroupLabel(group, label);
  }

  /**
   * Reads the declarations of one script. Lines that continue a layer directive are joined first, and lines
   * that don't fit any directive are skipped.
   *
   * @param spritesByCharacter receives the paths of complete sprites, by character and expression
   * @param layersByCharacter receives the paths of layers, by character and layer ID
   * @param rawGroupsByCharacter receives the text of each {@code @chargroup} after its name
   * @param rawPresetsByCharacter receives the text of each {@code @charpreset} after its name
   */
  private static void parseSource(String source,
                                  Map<String, Map<String, String>> spritesByCharacter,
                                  Map<String, LinkedHashMap<String, String>> layersByCharacter,
                                  Map<String, LinkedHashMap<String, String>> rawGroupsByCharacter,
                                  Map<String, LinkedHashMap<String, String>> rawPresetsByCharacter) {
    if (source == null || source.isBlank()) return;
    source = LayeredCharacterResolver.collapseLayerDirectiveContinuations(source);
    String[] lines = source.split("\\R");
    for (String line : lines) {
      if (line == null) continue;

      Matcher image = AssetDeclarationCatalog.CHAR_IMAGE.matcher(line);
      if (image.matches()) {
        String path = normalizeRelativePath(stripQuotes(AssetDeclarationCatalog.stripInlineComment(image.group(3))));
        // A pipe-separated composite is not a single interchangeable sprite.
        if (!path.isBlank() && !path.contains("|")) {
          spritesByCharacter.computeIfAbsent(image.group(1), key -> new LinkedHashMap<>())
              .put(image.group(2), path);
        }
        continue;
      }

      Matcher layerMatcher = CHARLAYER_PATTERN.matcher(line);
      if (layerMatcher.matches()) {
        String characterId = layerMatcher.group(1).trim();
        String layerId = layerMatcher.group(2).trim();
        String path = stripQuotes(layerMatcher.group(3).trim());
        if (characterId.isBlank() || layerId.isBlank() || path.isBlank()) continue;
        layersByCharacter.computeIfAbsent(characterId, key -> new LinkedHashMap<>()).put(layerId, path);
        continue;
      }

      Matcher groupMatcher = CHARGROUP_PATTERN.matcher(line);
      if (groupMatcher.matches()) {
        String characterId = groupMatcher.group(1).trim();
        String groupId = groupMatcher.group(2).trim();
        String spec = groupMatcher.group(3).trim();
        if (characterId.isBlank() || groupId.isBlank() || spec.isBlank()) continue;
        rawGroupsByCharacter.computeIfAbsent(characterId, key -> new LinkedHashMap<>()).put(groupId, spec);
        continue;
      }

      Matcher presetMatcher = CHARPRESET_PATTERN.matcher(line);
      if (presetMatcher.matches()) {
        String characterId = presetMatcher.group(1).trim();
        String presetId = presetMatcher.group(2).trim();
        String spec = presetMatcher.group(3).trim();
        if (characterId.isBlank() || presetId.isBlank() || spec.isBlank()) continue;
        rawPresetsByCharacter.computeIfAbsent(characterId, key -> new LinkedHashMap<>()).put(presetId, spec);
      }
    }
  }

  /**
   * Finds the layers of a preset. Its parts are separated by {@code |}: {@code $name} stands for a layer or
   * group, {@code @name} for all layers of another preset, and anything else is the path of an image. A preset
   * that contains itself, directly or through others, gets no layers at that place.
   *
   * @param memo layers of presets that were already resolved, which is extended
   * @param stack presets that are being resolved, to notice such circles
   * @return the layers from bottom to top; empty for an unknown preset
   */
  private static List<ResolvedLayer> resolvePreset(Map<String, LinkedHashMap<String, String>> layersByCharacter,
                                                   Map<String, LinkedHashMap<String, String>> rawGroupsByCharacter,
                                                   Map<String, LinkedHashMap<String, String>> rawPresetsByCharacter,
                                                   String characterId,
                                                   String presetId,
                                                   Map<String, List<ResolvedLayer>> memo,
                                                   Deque<String> stack) {
    String key = characterId + "/" + presetId;
    List<ResolvedLayer> cached = memo.get(key);
    if (cached != null) return cached;
    if (stack.contains(key)) return List.of();

    Map<String, String> presetMap = rawPresetsByCharacter.get(characterId);
    if (presetMap == null) return List.of();
    String spec = presetMap.get(presetId);
    if (spec == null || spec.isBlank()) return List.of();

    stack.push(key);
    List<ResolvedLayer> resolved = new ArrayList<>();
    try {
      for (String token : spec.split("\\|")) {
        if (token == null) continue;
        String part = token.trim();
        if (part.isEmpty()) continue;
        if (part.startsWith("$")) {
          resolved.addAll(resolveLayerOrGroupReference(
              layersByCharacter,
              rawGroupsByCharacter,
              characterId,
              part.substring(1).trim(),
              new ArrayDeque<>()));
        } else if (part.startsWith("@")) {
          LayeredCharacterResolver.CharacterRef ref =
              LayeredCharacterResolver.parseReference(part.substring(1).trim(), characterId);
          if (ref.characterId() == null || ref.characterId().isBlank()
              || ref.localId() == null || ref.localId().isBlank()) {
            continue;
          }
          resolved.addAll(resolvePreset(
              layersByCharacter,
              rawGroupsByCharacter,
              rawPresetsByCharacter,
              ref.characterId(),
              ref.localId(),
              memo,
              stack));
        } else {
          String path = normalizeRelativePath(stripQuotes(part));
          if (!path.isBlank()) {
            resolved.add(new ResolvedLayer(characterId, "", path));
          }
        }
      }
    } finally {
      stack.pop();
    }

    List<ResolvedLayer> immutable = List.copyOf(resolved);
    memo.put(key, immutable);
    return immutable;
  }

  /**
   * Finds the layers that {@code $name} stands for. Layers are tried first, then groups, which may contain
   * further groups. A group that contains itself gets no layers at that place.
   *
   * @param defaultCharacterId character to use if the reference doesn't name one
   * @param rawRef reference without {@code $}
   * @param groupStack groups that are being resolved, to notice such circles
   */
  private static List<ResolvedLayer> resolveLayerOrGroupReference(
      Map<String, LinkedHashMap<String, String>> layersByCharacter,
      Map<String, LinkedHashMap<String, String>> rawGroupsByCharacter,
      String defaultCharacterId,
      String rawRef,
      Deque<String> groupStack
  ) {
    List<LayeredCharacterResolver.LayerMatch> layerMatches =
        LayeredCharacterResolver.resolveLayerMatches(layersByCharacter, defaultCharacterId, rawRef);
    if (!layerMatches.isEmpty()) {
      return layerMatches.stream()
          .map(match -> new ResolvedLayer(
              match.characterId(), match.layerId(), normalizeRelativePath(match.path())))
          .toList();
    }

    LayeredCharacterResolver.CharacterRef ref = LayeredCharacterResolver.parseReference(rawRef, defaultCharacterId);
    if (ref.characterId() == null || ref.characterId().isBlank()
        || ref.localId() == null || ref.localId().isBlank()) {
      return List.of();
    }
    String key = ref.characterId() + "/" + ref.localId();
    if (groupStack.contains(key)) return List.of();
    Map<String, String> groups = rawGroupsByCharacter.get(ref.characterId());
    if (groups == null || groups.isEmpty()) return List.of();
    String spec = groups.get(ref.localId());
    if (spec == null || spec.isBlank()) return List.of();

    groupStack.push(key);
    List<ResolvedLayer> out = new ArrayList<>();
    try {
      String layerSpec = LayeredCharacterResolver.stripLeadingGroupOptions(spec);
      for (String token : layerSpec.split("\\|")) {
        if (token == null) continue;
        String part = token.trim();
        if (part.isEmpty() || !part.startsWith("$")) continue;
        out.addAll(resolveLayerOrGroupReference(
            layersByCharacter,
            rawGroupsByCharacter,
            ref.characterId(),
            part.substring(1).trim(),
            groupStack));
      }
    } finally {
      groupStack.pop();
    }
    return List.copyOf(out);
  }

  /**
   * Finds layers that need a group of their own, because a preset shows them together with another layer of
   * their guessed group. As alternatives, only one of them could be selected.
   *
   * <p>Not every such layer is split off. It must be shown together with at least two others, look like a base
   * that the others are laid over, or be one of only two layers in the group.
   *
   * @param characterId character whose layers are checked
   * @param resolvedPresets layers of all its presets
   * @return IDs of the layers to split off
   */
  private static Set<String> findSplitLayerIds(String characterId,
                                               Map<String, List<ResolvedLayer>> resolvedPresets) {
    Set<String> out = new LinkedHashSet<>();
    if (resolvedPresets == null || resolvedPresets.isEmpty()) return out;

    Map<String, LinkedHashSet<String>> layersByGroup = new LinkedHashMap<>();
    Map<String, Map<String, Set<String>>> cooccurrenceByGroup = new LinkedHashMap<>();

    for (List<ResolvedLayer> presetLayers : resolvedPresets.values()) {
      if (presetLayers == null || presetLayers.isEmpty()) continue;
      Map<String, List<String>> selectedLayerIdsByGroup = new LinkedHashMap<>();
      for (ResolvedLayer layer : presetLayers) {
        if (!Objects.equals(characterId, layer.characterId())) continue;
        if (layer.layerId() == null || layer.layerId().isBlank()) continue;
        GroupLabel inferred = inferGroupLabel(layer.layerId(), layer.relativePath());
        if (inferred.groupId().isBlank()) continue;
        layersByGroup.computeIfAbsent(inferred.groupId(), key -> new LinkedHashSet<>()).add(layer.layerId());
        selectedLayerIdsByGroup.computeIfAbsent(inferred.groupId(), key -> new ArrayList<>()).add(layer.layerId());
      }
      for (Map.Entry<String, List<String>> entry : selectedLayerIdsByGroup.entrySet()) {
        List<String> selected = entry.getValue();
        if (selected.size() < 2) continue;
        Map<String, Set<String>> cooccurs = cooccurrenceByGroup.computeIfAbsent(entry.getKey(), key -> new LinkedHashMap<>());
        for (String layerId : selected) {
          Set<String> others = cooccurs.computeIfAbsent(layerId, key -> new LinkedHashSet<>());
          for (String other : selected) {
            if (!Objects.equals(layerId, other)) {
              others.add(other);
            }
          }
        }
      }
    }

    for (Map.Entry<String, LinkedHashSet<String>> entry : layersByGroup.entrySet()) {
      List<String> groupLayers = new ArrayList<>(entry.getValue());
      Map<String, Set<String>> cooccurs = cooccurrenceByGroup.getOrDefault(entry.getKey(), Map.of());
      boolean additivePair = groupLayers.size() == 2
          && cooccurs.getOrDefault(groupLayers.get(0), Set.of()).contains(groupLayers.get(1))
          && cooccurs.getOrDefault(groupLayers.get(1), Set.of()).contains(groupLayers.get(0));

      for (String layerId : groupLayers) {
        Set<String> siblings = cooccurs.getOrDefault(layerId, Set.of());
        if (siblings.isEmpty()) continue;
        GroupLabel inferred = inferGroupLabel(layerId, "");
        String label = sanitizeId(inferred.label());
        boolean looksFoundational = "base".equals(label)
            || "default".equals(label)
            || "neutral".equals(label);
        if (siblings.size() > 1 || looksFoundational || additivePair) {
          out.add(layerId);
        }
      }
    }

    return out;
  }

  /**
   * Returns the set ID for a character: the folder that contains most of its layers, or {@code characters/} and
   * its ID if none has a folder.
   */
  private static String chooseSetId(String characterId, Map<String, String> layers) {
    LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
    for (String path : layers.values()) {
      String normalizedPath = normalizeRelativePath(path);
      if (normalizedPath.isBlank()) continue;
      String setId = deriveSetIdFromRelative(normalizedPath);
      if (setId.isBlank() || "(root)".equals(setId)) continue;
      counts.put(setId, counts.getOrDefault(setId, 0) + 1);
    }

    String best = "";
    int bestCount = -1;
    for (Map.Entry<String, Integer> entry : counts.entrySet()) {
      if (entry.getValue() > bestCount) {
        best = entry.getKey();
        bestCount = entry.getValue();
      }
    }
    if (!best.isBlank()) return best;
    return "characters/" + sanitizeId(characterId);
  }

  /**
   * Returns the set of a character and creates it if needed. If another character already uses the ID, because
   * both have their images in the same folder, the character's name and if necessary a number are added.
   */
  private static MutableDeclaredSet uniqueSet(Map<String, MutableDeclaredSet> setsById, String setId, String characterId) {
    MutableDeclaredSet existing = setsById.get(setId);
    if (existing == null) {
      MutableDeclaredSet created = new MutableDeclaredSet(setId, characterId);
      setsById.put(setId, created);
      return created;
    }
    if (Objects.equals(existing.characterId, characterId)) {
      return existing;
    }

    String seed = setId + " (" + characterId + ")";
    String unique = seed;
    int counter = 2;
    while (setsById.containsKey(unique)) {
      unique = seed + " " + counter;
      counter++;
    }
    MutableDeclaredSet created = new MutableDeclaredSet(unique, characterId);
    setsById.put(unique, created);
    return created;
  }

  /** Returns a path with forward slashes and without {@code ./} at its start. {@code null} gives an empty text. */
  private static String normalizeRelativePath(String rawPath) {
    if (rawPath == null) return "";
    String normalized = rawPath.trim().replace('\\', '/');
    while (normalized.startsWith("./")) {
      normalized = normalized.substring(2);
    }
    return normalized;
  }

  /**
   * Removes one pair of matching quotes around a text, and spaces outside of them. {@code null} gives an empty
   * text.
   */
  private static String stripQuotes(String value) {
    if (value == null) return "";
    String trimmed = value.trim();
    if (trimmed.length() >= 2) {
      char first = trimmed.charAt(0);
      char last = trimmed.charAt(trimmed.length() - 1);
      if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
        return trimmed.substring(1, trimmed.length() - 1);
      }
    }
    return trimmed;
  }

  private static String inferGroupFromSetSubfolder(String relativePath) {
    if (relativePath == null || relativePath.isBlank()) return "";
    String normalized = relativePath.replace('\\', '/');
    String parent = parentPath(normalized);
    if (parent.isBlank()) return "";
    String setId = deriveSetIdFromRelative(normalized);
    if (setId == null || setId.isBlank() || "(root)".equals(setId)) return "";
    String prefix = setId + "/";
    if (!parent.startsWith(prefix)) return "";
    String remainder = parent.substring(prefix.length());
    if (remainder.isBlank()) return "";
    String[] rawSegments = remainder.split("/");
    List<String> segments = new ArrayList<>();
    for (String segment : rawSegments) {
      String normalizedSegment = sanitizeId(segment);
      if (!normalizedSegment.isBlank()) segments.add(normalizedSegment);
    }
    if (segments.isEmpty()) return "";
    if (segments.size() == 1) {
      String only = segments.get(0);
      if (only.startsWith("arm")) return only.replaceFirst("_[0-9]+$", "");
      return only;
    }

    String first = segments.get(0);
    String second = segments.get(1);
    if (first.startsWith("arm")) return first;

    if ("body".equals(first)) {
      if (second.startsWith("tail")) return second;
      if (second.contains("arm")) return "body_arms";
      return first;
    }

    if ("head".equals(first)) {
      if (("normal".equals(second) || "tilted".equals(second)) && segments.size() >= 3) {
        return segments.get(2);
      }
      return second;
    }

    return first;
  }

  /**
   * What a project's scripts declare.
   *
   * @param setsById the layered characters by set ID
   * @param spritesByCharacter paths of complete sprites, by character and expression. A sprite made of several
   *     images isn't included.
   */
  record Catalog(Map<String, DeclaredSet> setsById, Map<String, Map<String, String>> spritesByCharacter) {
    /** Returns the catalog of a project without declarations. */
    static Catalog empty() {
      return new Catalog(Map.of(), Map.of());
    }
  }

  /**
   * The layers of one character.
   *
   * @param setId ID of the set, usually the folder of its images
   * @param characterId ID used in scripts
   * @param groupOrder the groups in the order of their first layer
   * @param groups the layers of each group
   * @param presets the presets by name
   */
  record DeclaredSet(String setId,
                     String characterId,
                     List<String> groupOrder,
                     Map<String, List<DeclaredOption>> groups,
                     Map<String, DeclaredPreset> presets) {
    /**
     * Returns the preset to start with: one named {@code neutral}, {@code default}, {@code idle} or
     * {@code normal}, in this order, otherwise the first one. Returns an empty text without presets.
     */
    String defaultPresetName() {
      if (presets == null || presets.isEmpty()) return "";
      for (String key : List.of("neutral", "default", "idle", "normal")) {
        for (String presetName : presets.keySet()) {
          if (key.equalsIgnoreCase(presetName)) return presetName;
        }
      }
      return presets.keySet().iterator().next();
    }
  }

  /**
   * A layer declared with {@code @charlayer}.
   *
   * @param layerId ID from the script
   * @param groupId guessed group, whose layers are alternatives
   * @param label guessed name of the variant
   * @param relativePath path of the image as declared
   * @param order position among all layers of the character
   */
  record DeclaredOption(String layerId, String groupId, String label, String relativePath, int order) {}

  /**
   * A preset declared with {@code @charpreset}.
   *
   * @param name name of the preset
   * @param selectionsByGroup path of the chosen image by group. Images without a declared layer and layers of
   *     other characters are missing.
   */
  record DeclaredPreset(String name, Map<String, String> selectionsByGroup) {}

  /**
   * Group and variant that a layer's name stands for.
   *
   * @param groupId name of the group; empty if nothing could be guessed
   * @param label name of the variant
   */
  record GroupLabel(String groupId, String label) {}

  /**
   * One image of an expression.
   *
   * @param layerId group of the layer that shows it, see {@link #loadExpressionPresets}
   * @param path path of the image as declared
   */
  public record ExpressionLayer(String layerId, String path) {}

  /**
   * A layer that a preset uses.
   *
   * @param characterId character that declares it
   * @param layerId its ID, or an empty text if the preset names an image directly
   * @param relativePath path of the image
   */
  private record ResolvedLayer(String characterId, String layerId, String relativePath) {}

  /** The layers of one character while the catalog is built. */
  private static final class MutableDeclaredSet {
    final String setId;
    final String characterId;
    final LinkedHashMap<String, List<DeclaredOption>> groups = new LinkedHashMap<>();
    final List<String> groupOrder = new ArrayList<>();
    final LinkedHashMap<String, DeclaredPreset> presets = new LinkedHashMap<>();

    private MutableDeclaredSet(String setId, String characterId) {
      this.setId = setId;
      this.characterId = characterId;
    }

    /** Adds a layer to its group and creates the group if needed. */
    private void addOption(DeclaredOption option) {
      if (option == null) return;
      groups.computeIfAbsent(option.groupId(), key -> {
        groupOrder.add(option.groupId());
        return new ArrayList<>();
      }).add(option);
    }

    /** Adds a preset, replacing one with the same name. Presets without a name are ignored. */
    private void addPreset(DeclaredPreset preset) {
      if (preset == null || preset.name() == null || preset.name().isBlank()) return;
      presets.put(preset.name(), preset);
    }

    /** Returns the finished set. Its lists are copies, so later changes here don't affect it. */
    private DeclaredSet freeze() {
      LinkedHashMap<String, List<DeclaredOption>> frozenGroups = new LinkedHashMap<>();
      for (Map.Entry<String, List<DeclaredOption>> entry : groups.entrySet()) {
        frozenGroups.put(entry.getKey(), List.copyOf(entry.getValue()));
      }
      LinkedHashMap<String, DeclaredPreset> frozenPresets = new LinkedHashMap<>(presets);
      return new DeclaredSet(setId, characterId, List.copyOf(groupOrder), frozenGroups, frozenPresets);
    }
  }
}
