package com.jvn.editor.ui;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javafx.concurrent.Task;

/** The image and charpreset tags of the Scene Lighting Studio: finding presets in scripts, searching and labels. */
final class LightingAssetTags {
  private LightingAssetTags() {}

  static final String PRESET_TAG_PREFIX = "preset:";
  static final String ASSET_SCOPE_CHARACTER_PRESETS_ONLY = "Charpresets only";
  static final String ASSET_SCOPE_CHARACTER_ASSETS_ONLY = "Character assets only";
  static final String ASSET_SCOPE_CHARACTER_ASSETS_AND_PRESETS = "Character assets + charpresets";
  static final String ASSET_SCOPE_ALL_ASSETS_AND_PRESETS = "All image assets + charpresets";
  static final Pattern CHARLAYER_PATTERN = Pattern.compile("^\\s*@charlayer\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
  static final Pattern CHARPRESET_PATTERN = Pattern.compile("^\\s*@charpreset\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

  /** Returns true for the project's build output and Git folder. */
  static boolean isIgnoredPath(String relative) {
    String n = ImageToolSupport.trimPath(relative);
    return n.startsWith(".git/")
        || n.startsWith(".gradle/")
        || n.startsWith("build/")
        || n.startsWith("out/");
  }

  /** Returns true if the file is a VNS script, by its extension. */
  static boolean isVnsFile(Path path) {
    String n = path == null || path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
    return n.endsWith(".vns");
  }

  /** Guesses from its path whether an image is a background. */
  static boolean isLikelyBackgroundTag(String tag) {
    String n = ImageToolSupport.trimPath(tag);
    return n.contains("/background")
        || n.contains("/backgrounds/")
        || n.contains("/bg/")
        || n.contains("/scene/")
        || n.contains("/scenes/")
        || n.contains("bg_")
        || n.contains("background_")
        || n.contains("field")
        || n.contains("mainmenu");
  }

  /** Returns true if every word of the search matches the tag. A blank search matches every tag that isn't blank. */
  static boolean matchesTagSearch(String tag, String queryRaw) {
    String normalizedTag = ImageToolSupport.trimPath(tag).toLowerCase(Locale.ROOT);
    if (normalizedTag.isBlank()) return false;
    String query = ImageToolSupport.trimPath(queryRaw).toLowerCase(Locale.ROOT);
    if (query.isBlank()) return true;

    boolean presetTag = normalizedTag.startsWith(PRESET_TAG_PREFIX);
    boolean backgroundTag = !presetTag && isLikelyBackgroundTag(normalizedTag);

    String[] terms = query.split("\\s+");
    for (String term : terms) {
      String t = ImageToolSupport.trimPath(term).toLowerCase(Locale.ROOT);
      if (t.isBlank()) continue;
      if (!matchesSearchTerm(normalizedTag, t, presetTag, backgroundTag)) {
        return false;
      }
    }
    return true;
  }

  /**
   * Returns true if one search word matches. {@code preset:}, {@code char:}, {@code image:} and {@code bg:} limit the
   * kind of tag. The tag and the word must be in lower case.
   */
  static boolean matchesSearchTerm(String normalizedTag, String term, boolean presetTag, boolean backgroundTag) {
    int sep = term.indexOf(':');
    if (sep <= 0) {
      return normalizedTag.contains(term);
    }
    String key = term.substring(0, sep);
    String value = term.substring(sep + 1);
    boolean valueMatches = value.isBlank() || normalizedTag.contains(value);

    switch (key) {
      case "preset":
      case "charpreset":
        return presetTag && valueMatches;
      case "char":
      case "character":
        return (presetTag || !backgroundTag) && valueMatches;
      case "asset":
      case "image":
      case "file":
        return !presetTag && valueMatches;
      case "bg":
      case "background":
        return backgroundTag && valueMatches;
      default:
        return normalizedTag.contains(term);
    }
  }

  /** Returns the first tag that isn't a background, otherwise the first tag, or an empty text. */
  static String pickDefaultCharacterTag(List<String> tags) {
    if (tags == null || tags.isEmpty()) return "";
    for (String tag : tags) {
      if (!isLikelyBackgroundTag(tag)) return ImageToolSupport.trimPath(tag);
    }
    return ImageToolSupport.trimPath(tags.get(0));
  }

  /** Returns the first tag that looks like a background, or an empty text. */
  static String pickDefaultBackgroundTag(List<String> tags) {
    if (tags == null || tags.isEmpty()) return "";
    for (String tag : tags) {
      if (isLikelyBackgroundTag(tag)) return ImageToolSupport.trimPath(tag);
    }
    return "";
  }

  /** Returns the text shown for a tag. {@code compact} keeps only the last four parts of a long path. */
  static String describeAssetTag(String rawTag, boolean compact) {
    String tag = ImageToolSupport.trimPath(rawTag);
    if (tag.isBlank()) return "";
    if (tag.startsWith(PRESET_TAG_PREFIX)) {
      String remainder = ImageToolSupport.trimPath(tag.substring(PRESET_TAG_PREFIX.length()));
      return remainder.isBlank() ? "Preset" : "Preset · " + remainder;
    }
    if (!compact) return tag;
    String[] parts = tag.split("/");
    if (parts.length <= 4) return tag;
    return ".../" + String.join("/", java.util.Arrays.copyOfRange(parts, parts.length - 4, parts.length));
  }

  /** Returns true if the tag or its description matches the search text. A blank search matches everything. */
  static boolean matchesAssetSearch(String tag, String query) {
    String text = ImageToolSupport.trimPath(query);
    return text.isBlank() || matchesTagSearch(tag, text)
        || describeAssetTag(tag, false).toLowerCase(Locale.ROOT).contains(text);
  }

  /**
   * Returns the sorted tags that belong to one of the {@code ASSET_SCOPE_} choices. An unknown choice means character
   * images and charpresets.
   */
  static List<String> filterCharacterTagsForScope(List<String> imageTags, List<String> presetTags, String scopeRaw) {
    String scope = ImageToolSupport.trimPath(scopeRaw);
    List<String> tags = new ArrayList<>();
    boolean includePresets = false;
    boolean includeAllImages = false;
    boolean includeCharacterImages = false;

    if (ASSET_SCOPE_CHARACTER_PRESETS_ONLY.equals(scope)) {
      includePresets = true;
    } else if (ASSET_SCOPE_CHARACTER_ASSETS_ONLY.equals(scope)) {
      includeCharacterImages = true;
    } else if (ASSET_SCOPE_ALL_ASSETS_AND_PRESETS.equals(scope)) {
      includePresets = true;
      includeAllImages = true;
    } else {
      includePresets = true;
      includeCharacterImages = true;
    }

    if (includeAllImages && imageTags != null) {
      tags.addAll(imageTags);
    } else if (includeCharacterImages && imageTags != null) {
      for (String tag : imageTags) {
        if (!isLikelyBackgroundTag(tag)) {
          tags.add(tag);
        }
      }
    }
    if (includePresets && presetTags != null) {
      tags.addAll(presetTags);
    }

    tags.sort(String.CASE_INSENSITIVE_ORDER);
    return tags;
  }

  /**
   * Reads the charpresets of all scripts, up to ten folders deep, by tag. Presets without a usable layer are left out.
   * Returns what it has if the task is cancelled, and nothing if the folder can't be read.
   */
  static Map<String, PresetTagEntry> scanScriptCharpresets(Path root, Task<?> scanTask) {
    Map<String, PresetTagEntry> out = new LinkedHashMap<>();
    if (root == null) return out;
    Map<String, Map<String, String>> layersByCharacter = new LinkedHashMap<>();
    List<PresetDecl> declarations = new ArrayList<>();
    try (Stream<Path> stream = Files.walk(root, 10)) {
      List<String> scriptFiles = stream
          .filter(Files::isRegularFile)
          .filter(LightingAssetTags::isVnsFile)
          .map(path -> root.relativize(path).toString().replace('\\', '/'))
          .filter(relative -> !isIgnoredPath(relative))
          .sorted(Comparator.naturalOrder())
          .toList();
      for (String relative : scriptFiles) {
        if (scanTask != null && scanTask.isCancelled()) return out;
        parsePresetDeclarations(root.resolve(relative), layersByCharacter, declarations);
      }
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return out;
    }

    for (PresetDecl declaration : declarations) {
      if (scanTask != null && scanTask.isCancelled()) return out;
      List<String> layers = resolvePresetLayerTags(layersByCharacter, declaration.characterId(), declaration.spec());
      if (layers.isEmpty()) continue;
      String tag = buildPresetTag(declaration.characterId(), declaration.expressionId());
      out.put(tag, new PresetTagEntry(tag, layers));
    }
    return out;
  }

  /** Adds the layers and presets that one script declares. A script that can't be read is skipped. */
  static void parsePresetDeclarations(Path scriptFile,
                                       Map<String, Map<String, String>> layersByCharacter,
                                       List<PresetDecl> declarations) {
    if (scriptFile == null) return;
    List<String> lines;
    try {
      lines = Files.readAllLines(scriptFile, StandardCharsets.UTF_8);
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return;
    }
    for (String rawLine : lines) {
      if (rawLine == null) continue;
      String line = rawLine.trim();
      if (line.isEmpty() || line.startsWith("#")) continue;

      Matcher layerMatcher = CHARLAYER_PATTERN.matcher(rawLine);
      if (layerMatcher.find()) {
        String characterId = ImageToolSupport.trimPath(layerMatcher.group(1));
        String layerId = ImageToolSupport.trimPath(layerMatcher.group(2));
        String path = ImageToolSupport.trimPath(unquote(layerMatcher.group(3)));
        if (characterId.isBlank() || layerId.isBlank() || path.isBlank()) continue;
        layersByCharacter.computeIfAbsent(characterId, k -> new LinkedHashMap<>()).put(layerId, path);
        continue;
      }

      Matcher presetMatcher = CHARPRESET_PATTERN.matcher(rawLine);
      if (presetMatcher.find()) {
        String characterId = ImageToolSupport.trimPath(presetMatcher.group(1));
        String expressionId = ImageToolSupport.trimPath(presetMatcher.group(2));
        String spec = ImageToolSupport.trimPath(presetMatcher.group(3));
        if (characterId.isBlank() || expressionId.isBlank() || spec.isBlank()) continue;
        declarations.add(new PresetDecl(characterId, expressionId, spec));
      }
    }
  }

  /** Returns {@code preset:character/expression}, or an empty text if either is blank. */
  static String buildPresetTag(String characterId, String expressionId) {
    String character = ImageToolSupport.trimPath(characterId);
    String expression = ImageToolSupport.trimPath(expressionId);
    if (character.isBlank() || expression.isBlank()) return "";
    return PRESET_TAG_PREFIX + character + "/" + expression;
  }

  /** Returns the image paths of a preset's layers, from bottom to top. References to unknown layers are left out. */
  static List<String> resolvePresetLayerTags(Map<String, Map<String, String>> layersByCharacter,
                                             String defaultCharacterId,
                                             String spec) {
    List<String> resolved = new ArrayList<>();
    if (layersByCharacter == null) return resolved;
    String rawSpec = ImageToolSupport.trimPath(spec);
    if (rawSpec.isBlank()) return resolved;

    String[] tokens = rawSpec.split("\\|");
    for (String token : tokens) {
      String part = ImageToolSupport.trimPath(unquote(token));
      if (part.isBlank()) continue;
      if (part.startsWith("$")) {
        LayerRef layerRef = parseLayerRef(part.substring(1), defaultCharacterId);
        if (layerRef.characterId().isBlank() || layerRef.layerId().isBlank()) continue;
        Map<String, String> characterLayers = layersByCharacter.get(layerRef.characterId());
        if (characterLayers == null) continue;
        String path = ImageToolSupport.trimPath(characterLayers.get(layerRef.layerId()));
        if (path.isBlank()) continue;
        resolved.add(path);
      } else {
        resolved.add(part);
      }
    }
    return resolved;
  }

  /** Splits {@code character:layer} or {@code character.layer}. Without a character, the default one is used. */
  static LayerRef parseLayerRef(String rawRef, String defaultCharacterId) {
    String ref = ImageToolSupport.trimPath(rawRef);
    if (ref.isBlank()) return new LayerRef(ImageToolSupport.trimPath(defaultCharacterId), "");
    String characterId = ImageToolSupport.trimPath(defaultCharacterId);
    String layerId = ref;

    int colon = ref.indexOf(':');
    int dot = ref.indexOf('.');
    int sep = colon >= 0 ? colon : dot;
    if (colon >= 0 && dot >= 0) sep = Math.min(colon, dot);
    if (sep > 0 && sep < ref.length() - 1) {
      characterId = ImageToolSupport.trimPath(ref.substring(0, sep));
      layerId = ImageToolSupport.trimPath(ref.substring(sep + 1));
    }
    return new LayerRef(characterId, layerId);
  }

  /** Removes one pair of matching quotes around the text. */
  static String unquote(String raw) {
    String value = ImageToolSupport.trimPath(raw);
    if (value.length() < 2) return value;
    char first = value.charAt(0);
    char last = value.charAt(value.length() - 1);
    if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
      return value.substring(1, value.length() - 1).trim();
    }
    return value;
  }

  /** A {@code @charpreset} line. {@code spec} lists its layers, separated by {@code |}. */
  record PresetDecl(String characterId, String expressionId, String spec) {}

  /** A charpreset with the image paths of its layers, from bottom to top. */
  record PresetTagEntry(String tag, List<String> layerTags) {}

  /** A layer that a preset refers to. {@code layerId} is blank if the reference was. */
  record LayerRef(String characterId, String layerId) {}
}
