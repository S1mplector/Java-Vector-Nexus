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

/**
 * The asset tags of the Scene Lighting Studio: finding charpresets in scripts, searching tags and describing
 * them.
 *
 * <p>A tag names what can be lit. It is the project path of an image, or {@code preset:character/expression}
 * for a combination of layers that a script declares with {@code @charpreset}. Which images are backgrounds is
 * only guessed from their paths.
 */
final class LightingAssetTags {
  private LightingAssetTags() {}

  /** Start of a tag that means a charpreset and not an image file. */
  static final String PRESET_TAG_PREFIX = "preset:";
  static final String ASSET_SCOPE_CHARACTER_PRESETS_ONLY = "Charpresets only";
  static final String ASSET_SCOPE_CHARACTER_ASSETS_ONLY = "Character assets only";
  static final String ASSET_SCOPE_CHARACTER_ASSETS_AND_PRESETS = "Character assets + charpresets";
  static final String ASSET_SCOPE_ALL_ASSETS_AND_PRESETS = "All image assets + charpresets";
  /** A {@code @charlayer} line: character, layer ID and image path. */
  static final Pattern CHARLAYER_PATTERN = Pattern.compile("^\\s*@charlayer\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
  /** A {@code @charpreset} line: character, expression and layers. */
  static final Pattern CHARPRESET_PATTERN = Pattern.compile("^\\s*@charpreset\\s+(\\S+)\\s+(\\S+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

  /**
   * Returns whether a path belongs to Git, Gradle or build output. Only folders directly in the project folder
   * are recognized, and the comparison is case-sensitive.
   *
   * @param relative path within the project
   */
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

  /**
   * Guesses from its path whether an image is a background, from folder names such as {@code backgrounds} and
   * parts of the name such as {@code field}. The comparison is case-sensitive, so names with capital letters
   * aren't recognized.
   */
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

  /**
   * Returns whether every word of the search matches the tag, in any order. A blank search matches every tag
   * that isn't blank.
   *
   * @param queryRaw words separated by spaces, which may limit the kind of tag as described at
   *     {@link #matchesSearchTerm}
   */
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
   * Returns whether one search word matches. Usually the tag must contain it. A word such as
   * {@code preset:happy} also limits the kind of tag:
   * <ul><li>{@code preset:} or {@code charpreset:} only finds charpresets</li><li>{@code char:} or
   * {@code character:} finds everything but backgrounds</li><li>{@code image:}, {@code asset:} or {@code file:}
   * only finds image files</li><li>{@code bg:} or {@code background:} only finds backgrounds</li></ul>
   *
   * <p>Without a text after the colon, all tags of that kind match. An unknown word before the colon is
   * searched for as it is.
   *
   * @param normalizedTag tag in lower case
   * @param term search word in lower case
   * @param presetTag whether the tag is a charpreset
   * @param backgroundTag whether the tag looks like a background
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

  /**
   * Returns the tag to start with as the character: the first one that doesn't look like a background,
   * otherwise the first one, or an empty text without tags.
   */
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

  /**
   * Returns the text shown for a tag: {@code Preset · character/expression} for a charpreset, otherwise the
   * path.
   *
   * @param compact whether to keep only the last four parts of a long path
   */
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

  /**
   * Returns whether the tag or its description matches the search text. A blank search matches everything. The
   * description is searched for the whole text as typed, which finds nothing if it has capital letters.
   */
  static boolean matchesAssetSearch(String tag, String query) {
    String text = ImageToolSupport.trimPath(query);
    return text.isBlank() || matchesTagSearch(tag, text)
        || describeAssetTag(tag, false).toLowerCase(Locale.ROOT).contains(text);
  }

  /**
   * Returns the tags that belong to one of the {@code ASSET_SCOPE_} choices, sorted without regard to case.
   *
   * @param imageTags tags of image files; may be {@code null}
   * @param presetTags tags of charpresets; may be {@code null}
   * @param scopeRaw the choice. An unknown one means character images and charpresets.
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
   * Reads the charpresets of all scripts in a project. This reads many files, so it belongs on a background
   * thread.
   *
   * <p>All declarations are collected first, so a preset can use layers from any other script. If a character
   * declares the same layer or expression more than once, the last one in the order of the file paths wins.
   * Presets without a usable layer are left out.
   *
   * @param root project folder, which is searched up to ten folders deep; {@code null} gives an empty result
   * @param scanTask task that is asked between files whether it was cancelled, or {@code null}
   * @return the presets by tag. It is incomplete if the task was cancelled and empty if the folder can't be
   *     read.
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

  /**
   * Adds the layers and presets that one script declares. Lines that start with {@code #} are comments. A
   * script that can't be read is skipped without a message.
   *
   * @param layersByCharacter receives the image path of each layer, by character and layer ID
   * @param declarations receives the presets in the order of their lines
   */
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

  /**
   * Finds the images of a preset.
   *
   * @param layersByCharacter image paths by character and layer ID, from {@link #parsePresetDeclarations}
   * @param defaultCharacterId character of references that don't name one
   * @param spec layers separated by {@code |}, each a reference that starts with {@code $} or an image path
   * @return the image paths from bottom to top. References to unknown layers are left out.
   */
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

  /**
   * Splits a reference to a layer, {@code character:layer} or {@code character.layer}, at the first of these
   * characters. Without a character, or if one side is empty, the whole text is the layer of the default
   * character.
   *
   * @param rawRef reference without the leading {@code $}
   */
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

  /**
   * A {@code @charpreset} line.
   *
   * @param characterId character it belongs to
   * @param expressionId name of the expression
   * @param spec its layers, separated by {@code |}, as written in the script
   */
  record PresetDecl(String characterId, String expressionId, String spec) {}

  /**
   * A charpreset whose layers have been found.
   *
   * @param tag tag as made by {@link #buildPresetTag}
   * @param layerTags image paths of its layers, from bottom to top
   */
  record PresetTagEntry(String tag, List<String> layerTags) {}

  /** A layer that a preset refers to. {@code layerId} is blank if the reference was. */
  record LayerRef(String characterId, String layerId) {}
}
