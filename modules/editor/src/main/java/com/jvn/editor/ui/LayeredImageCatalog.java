package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.GROUP_TOKEN_ALIASES;
import static com.jvn.editor.ui.LayeredAssetNames.deriveSetIdFromRelative;
import static com.jvn.editor.ui.LayeredAssetNames.normalizeGroupToken;
import static com.jvn.editor.ui.LayeredAssetNames.parentPath;
import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;
import static com.jvn.editor.ui.LayeredAssetNames.sanitizeLabel;
import static com.jvn.editor.ui.LayeredAssetNames.splitTokens;
import static com.jvn.editor.ui.LayeredAssetNames.takeLastPathToken;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.jvn.core.assets.AssetType;

/**
 * Finds a project's layered image sets: those declared in scripts, and those guessed from folders and file
 * names.
 *
 * <p>Declarations are read by {@link LayeredCharacterProjectCatalog}. All other images are sorted into sets by
 * {@link LayeredAssetNames#deriveSetIdFromRelative}, and into groups by the folder they are in or by the words
 * of their file name. The guesses follow common habits of artists, such as {@code eyes/open.png} or
 * {@code mia_mouth_smile.png}. A wrong one can be corrected by declaring the layers in a script.
 *
 * <p>Scanning reads the folders of the whole project, so {@link #scanCatalog} belongs on a background thread.
 * The class keeps nothing between calls.
 */
final class LayeredImageCatalog {

  private LayeredImageCatalog() {}

  private static final Pattern LEADING_NUMBER = Pattern.compile("^(\\d+)");

  /**
   * Reads the project's scripts and image files, up to ten folders deep.
   *
   * <p>Images that belong to a declared set are added to it, unless they are in the set's own folder or already
   * declared. A declared set replaces a guessed one with the same ID.
   *
   * @param rootDir project folder
   * @param charactersOnlyMode whether to look only at images in a {@code characters} folder. Declared sets are
   *     always included.
   * @param cancelled asked before each file; the result is empty once it returns {@code true}
   * @param progress receives the number of files done and in total, after every 200 files and at the end
   * @throws IOException if the project folder can't be read
   */
  static LayeredCatalogScanResult scanCatalog(File rootDir, boolean charactersOnlyMode,
                                               BooleanSupplier cancelled, BiConsumer<Integer, Integer> progress)
      throws IOException {
    Map<String, LayeredSet> scannedSets = new LinkedHashMap<>();
    LayeredCharacterProjectCatalog.Catalog projectCatalog = LayeredCharacterProjectCatalog.load(rootDir);
    Map<String, LayeredSet> declaredSets = buildDeclaredLayeredSets(rootDir, projectCatalog);
    Set<String> spritePaths = new HashSet<>();
    addSpriteSets(rootDir, projectCatalog, declaredSets, spritePaths);
    Path root = rootDir.toPath();
    List<Path> files;
    try (Stream<Path> stream = Files.walk(root, 10)) {
      files = stream
          .filter(Files::isRegularFile)
          .filter(LayeredImageCatalog::isImageFile)
          .filter(path -> {
            String relative = root.relativize(path).toString().replace('\\', '/');
            if (isIgnoredPath(relative) || spritePaths.contains(relative)) return false;
            return shouldIncludePathForScan(relative, charactersOnlyMode);
          })
          .sorted()
          .toList();
    }
    int imageCount = countLayerOptions(declaredSets);
    int total = files.size();
    int index = 0;
    for (Path p : files) {
      if (cancelled.getAsBoolean()) return LayeredCatalogScanResult.cancelledResult(charactersOnlyMode);
      String relative = root.relativize(p).toString().replace('\\', '/');
      String setId = deriveSetIdFromRelative(relative);
      LayerOption option = parseOption(relative, p.toFile());
      if (option != null) {
        LayeredSet declaredSet = declaredSets.get(setId);
        if (declaredSet == null || !isTopLevelSetImage(relative, setId)) {
          LayeredSet target = declaredSet == null
              ? scannedSets.computeIfAbsent(setId, LayeredSet::new)
              : declaredSet;
          if (!target.containsRelativePath(option.relativePath)) {
            target.add(normalizeScannedOptionForSet(target, option));
            imageCount++;
          }
        }
      }
      index++;
      if (index == total || (index % 200) == 0) {
        progress.accept(index, total);
      }
    }
    for (LayeredSet declaredSet : declaredSets.values()) {
      scannedSets.put(declaredSet.id, declaredSet);
    }
    return new LayeredCatalogScanResult(scannedSets, imageCount, false, charactersOnlyMode);
  }

  /**
   * Adds a set for each character's complete sprites, and records their paths so that they aren't found again
   * as layers. Full sprites are alternatives, not extra layers on top of a character's rig, so they are one
   * group with a preset for each. Missing files are left out.
   *
   * @param catalog declarations of the scripts
   * @param sets receives the new sets by ID
   * @param spritePaths receives the project paths of the sprites
   */
  private static void addSpriteSets(File rootDir, LayeredCharacterProjectCatalog.Catalog catalog,
                                    Map<String, LayeredSet> sets, Set<String> spritePaths) {
    if (catalog.spritesByCharacter().isEmpty()) return;
    var assets = new AssetUsageIndex(rootDir.toPath().toAbsolutePath().normalize());
    catalog.spritesByCharacter().forEach((character, expressions) -> {
      LayeredSet set = new LayeredSet("characters/" + character + " (sprites)");
      set.scriptBacked = true;
      set.characterId = character;
      expressions.forEach((expression, path) -> {
        String relative = assets.resolve(path, AssetType.IMAGE);
        if (relative.isEmpty() || isIgnoredPath(relative) || isIgnoredLayerPreviewPath(relative)) return;
        File file = resolveProjectAssetFile(rootDir, relative);
        if (!file.isFile() || !isImageFile(file.toPath())) return;
        spritePaths.add(relative);
        set.add(new LayerOption(expression, "expression", relative, file, set.projectPresets.size(), expression));
        set.projectPresets.put(expression, Map.of("expression", relative));
      });
      if (!set.groups.isEmpty()) sets.put(set.id, set);
    });
  }

  /**
   * Returns whether a file can be used as a layer, by its extension. Unlike in the other image tools, GIF
   * images are left out.
   */
  private static boolean isImageFile(Path path) {
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".png")
        || name.endsWith(".jpg")
        || name.endsWith(".jpeg")
        || name.endsWith(".webp");
  }

  /**
   * Returns whether a path belongs to build output or to the folders of tools. Folders named {@code build} or
   * {@code out} are ignored anywhere in the project. Case doesn't matter.
   *
   * @param relative path within the project, with forward slashes
   */
  static boolean isIgnoredPath(String relative) {
    String path = relative.toLowerCase(Locale.ROOT);
    return path.startsWith(".git/")
        || path.startsWith("build/")
        || path.startsWith(".gradle/")
        || path.contains("/build/")
        || path.startsWith("out/")
        || path.contains("/out/")
        || path.startsWith(".jvn/");
  }

  /** Returns true if the file belongs in the scan: every file, or only those in a {@code characters} folder. */
  static boolean shouldIncludePathForScan(String relative, boolean charactersOnlyMode) {
    if (!charactersOnlyMode) return true;
    return isCharacterAssetPath(relative);
  }

  /** Returns true if a {@code characters} folder is part of the path. */
  static boolean isCharacterAssetPath(String relative) {
    if (relative == null || relative.isBlank()) return false;
    String normalized = relative.replace('\\', '/').toLowerCase(Locale.ROOT);
    while (normalized.startsWith("/")) {
      normalized = normalized.substring(1);
    }
    return normalized.startsWith("characters/")
        || normalized.contains("/characters/");
  }

  /**
   * Guesses an image's group, label and order from its path.
   *
   * <p>The group comes from the folders below the set's own folder, then from the file name, then from the
   * folder that contains the image. A number at the start of the file name decides the order within the group;
   * images without one come last.
   *
   * @param relative path within the project
   * @param file the image
   * @return the option, or {@code null} for images that should not be offered
   */
  private static LayerOption parseOption(String relative, File file) {
    if (relative == null || file == null) return null;
    String normalizedRelative = relative.replace('\\', '/');
    if (isIgnoredLayerPreviewPath(normalizedRelative)) return null;
    String fileName = file.getName();
    int dot = fileName.lastIndexOf('.');
    String base = dot > 0 ? fileName.substring(0, dot) : fileName;
    if (base.isBlank()) return null;

    String group = inferGroupFromSetSubfolder(normalizedRelative);
    String label;
    if (!group.isBlank()) {
      label = inferLabelFromPathAndFilename(normalizedRelative, base, group);
    } else {
      InferredGroupLabel inferred = inferGroupAndLabelFromFilename(base);
      group = inferred.group();
      label = inferred.label();
    }
    if (group.isBlank()) {
      group = sanitizeId(takeLastPathToken(parentPath(normalizedRelative)));
    }
    if (group.isBlank()) group = "layer";
    if (label.isBlank()) label = "default";

    int sortKey = Integer.MAX_VALUE / 2;
    Matcher m = LEADING_NUMBER.matcher(base);
    if (m.find()) {
      try {
        sortKey = Integer.parseInt(m.group(1));
      } catch (NumberFormatException ignore) {
      }
    }
    return new LayerOption(label, group, normalizedRelative, file, sortKey, "");
  }

  /**
   * Returns the group that the folders below the set's own folder stand for.
   *
   * <p>Usually this is the first of these folders. There are three exceptions: all folders below one that
   * starts with {@code arm} belong to the same group, so that two variants of an arm can't be shown at once;
   * below {@code body}, tails and arms are groups of their own; and below {@code head}, the group is the next
   * folder, after a possible folder {@code normal} or {@code tilted} for the pose.
   *
   * @return name of the group, or an empty text if the image is directly in the set's folder
   */
  static String inferGroupFromSetSubfolder(String relativePath) {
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
      return normalizeLayerGroupId(only);
    }

    String first = segments.get(0);
    String second = segments.get(1);

    // Keep nested arm variants in one group to avoid accidental stacked overlays.
    if (first.startsWith("arm")) {
      return first.replaceFirst("_[0-9]+$", "");
    }

    // Body folders often nest tail/body-arms under body.
    if ("body".equals(first)) {
      if (second.startsWith("tail")) return second;
      if (second.contains("arm")) return "body_arms";
      return normalizeLayerGroupId(first);
    }

    // Head folders can include style buckets (normal/tilted) before actual groups.
    if ("head".equals(first)) {
      if (("normal".equals(second) || "tilted".equals(second)) && segments.size() >= 3) {
        return normalizeLayerGroupId(segments.get(2));
      }
      return normalizeLayerGroupId(second);
    }

    return normalizeLayerGroupId(first);
  }

  /**
   * Builds the sets that scripts declare, with their presets. Files aren't checked, so an option may refer to a
   * missing image.
   *
   * @return the sets by ID, in the order of the declarations
   */
  private static Map<String, LayeredSet> buildDeclaredLayeredSets(File rootDir, LayeredCharacterProjectCatalog.Catalog catalog) {
    Map<String, LayeredSet> out = new LinkedHashMap<>();
    if (rootDir == null || catalog == null || catalog.setsById().isEmpty()) return out;
    for (LayeredCharacterProjectCatalog.DeclaredSet declaredSet : catalog.setsById().values()) {
      if (declaredSet == null || declaredSet.groups().isEmpty()) continue;
      LayeredSet set = new LayeredSet(declaredSet.setId());
      set.scriptBacked = true;
      set.characterId = declaredSet.characterId();
      set.defaultGroupOrder.addAll(declaredSet.groupOrder());
      for (List<LayeredCharacterProjectCatalog.DeclaredOption> options : declaredSet.groups().values()) {
        for (LayeredCharacterProjectCatalog.DeclaredOption option : options) {
          if (option == null || option.relativePath() == null || option.relativePath().isBlank()) continue;
          if (isIgnoredLayerPreviewPath(option.relativePath())) continue;
          File file = resolveProjectAssetFile(rootDir, option.relativePath());
          set.add(new LayerOption(
              option.label(),
              option.groupId(),
              option.relativePath(),
              file,
              option.order(),
              option.layerId()));
        }
      }
      for (LayeredCharacterProjectCatalog.DeclaredPreset preset : declaredSet.presets().values()) {
        if (preset == null || preset.name() == null || preset.name().isBlank()) continue;
        set.projectPresets.put(preset.name(), new LinkedHashMap<>(preset.selectionsByGroup()));
      }
      out.put(set.id, set);
    }
    return out;
  }

  /**
   * Moves an image that was found by its file name to the matching group of a declared set. Without this, it
   * would open a second group for the same part of the character.
   *
   * @return the same option if the set isn't declared or already uses this group, otherwise a changed copy
   */
  private static LayerOption normalizeScannedOptionForSet(LayeredSet set, LayerOption option) {
    if (set == null || option == null || !set.scriptBacked) return option;
    String group = resolveGroupForSet(set.groups.keySet(), option.group);
    if (group == null || group.isBlank() || group.equals(option.group)) return option;
    return new LayerOption(option.label, group, option.relativePath, option.file, option.sortKey, option.layerId);
  }

  /**
   * Returns the existing group that a guessed group name means. These are tried in order: the same group in
   * another spelling; an existing group whose name the guessed one continues, such as {@code eyes} for
   * {@code eyes_left}; the guessed name without a number at the end; and the only existing group that continues
   * the guessed name, except for one that ends in {@code _base}.
   *
   * @param existingGroups groups of the declared set
   * @param scannedGroup guessed group
   * @return the existing group as it is written there, or the guessed name if none or several match
   */
  static String resolveGroupForSet(Set<String> existingGroups, String scannedGroup) {
    if (existingGroups == null || existingGroups.isEmpty()) return scannedGroup;
    String scanned = normalizeLayerGroupId(scannedGroup);
    if (scanned.isBlank()) return scannedGroup;

    for (String group : existingGroups) {
      if (normalizeLayerGroupId(group).equals(scanned)) return group;
    }

    for (String group : existingGroups) {
      String existing = normalizeLayerGroupId(group);
      if (!existing.isBlank() && scanned.startsWith(existing + "_")) return group;
    }

    String withoutTrailingNumber = scanned.replaceFirst("_[0-9]+$", "");
    if (!withoutTrailingNumber.equals(scanned)) {
      for (String group : existingGroups) {
        if (normalizeLayerGroupId(group).equals(withoutTrailingNumber)) return group;
      }
    }

    String suffixCandidate = null;
    for (String group : existingGroups) {
      String existing = normalizeLayerGroupId(group);
      if (existing.startsWith(scanned + "_") && !existing.endsWith("_base")) {
        if (suffixCandidate != null) return scannedGroup;
        suffixCandidate = group;
      }
    }
    if (suffixCandidate != null) return suffixCandidate;

    return scannedGroup;
  }

  /** Returns true if the image is directly in the set's folder, not in a folder below it. */
  static boolean isTopLevelSetImage(String relativePath, String setId) {
    if (relativePath == null || relativePath.isBlank() || setId == null || setId.isBlank()) return false;
    String normalized = relativePath.replace('\\', '/');
    String normalizedSet = setId.replace('\\', '/');
    return parentPath(normalized).equals(normalizedSet);
  }

  /**
   * Returns the file for a path from a script. A path that isn't valid on this system is still resolved within
   * the project, which throws an exception.
   *
   * @param projectRoot project folder
   * @param relativePath path that is absolute or relative to the project
   * @return the file, which may not exist, or {@code null} for a blank path
   */
  private static File resolveProjectAssetFile(File projectRoot, String relativePath) {
    if (relativePath == null || relativePath.isBlank()) return null;
    try {
      Path candidate = Path.of(relativePath);
      if (candidate.isAbsolute()) return candidate.normalize().toFile();
    } catch (Exception ignore) {
    }
    return projectRoot.toPath().resolve(relativePath).normalize().toFile();
  }

  /** Returns the number of images in all sets. */
  private static int countLayerOptions(Map<String, LayeredSet> sets) {
    if (sets == null || sets.isEmpty()) return 0;
    int count = 0;
    for (LayeredSet set : sets.values()) {
      if (set == null) continue;
      for (List<LayerOption> options : set.groups.values()) {
        if (options != null) count += options.size();
      }
    }
    return count;
  }

  /**
   * Returns whether an image is one of the empty placeholders that art exports contain, by the word
   * {@code null} in its name or folder.
   */
  static boolean isIgnoredLayerPreviewPath(String relativePath) {
    if (relativePath == null || relativePath.isBlank()) return false;
    String normalized = relativePath.replace('\\', '/').toLowerCase(Locale.ROOT);
    return normalized.contains("/null/")
        || normalized.endsWith("_null.png")
        || normalized.endsWith("_null_ref.png")
        || normalized.contains("_null_ref.")
        || normalized.contains("/null_");
  }

  /**
   * Returns the label of a variant: the part of the file name after the last word that means the group, such as
   * {@code open} for {@code mia_eyes_open}. If that word is the last one, it is the label itself. If no word
   * means the group, the last word is used.
   *
   * @param baseName file name without its extension
   * @param group group of the image
   */
  static String inferLabelFromFilenameForGroup(String baseName, String group) {
    String[] tokens = splitTokens(baseName);
    if (tokens.length == 0) return "";
    String normalizedGroup = normalizeLayerGroupId(group);
    int match = -1;
    for (int i = 0; i < tokens.length; i++) {
      String tokenGroup = normalizeGroupToken(tokens[i]);
      if (!tokenGroup.isBlank() && tokenGroup.equals(normalizedGroup)) {
        match = i;
      }
    }
    if (match >= 0) {
      List<String> labelTokens = new ArrayList<>();
      for (int i = match + 1; i < tokens.length; i++) {
        labelTokens.add(tokens[i]);
      }
      if (!labelTokens.isEmpty()) {
        return sanitizeLabel(String.join("_", labelTokens));
      }
      return sanitizeLabel(tokens[match]);
    }
    return sanitizeLabel(tokens[tokens.length - 1]);
  }

  /**
   * Like {@link #inferLabelFromFilenameForGroup}, but puts the pose or style in front that some folders stand
   * for, such as {@code tilted} for an image below {@code head/tilted}. Otherwise, images with the same name in
   * two such folders would get the same label. The folders are fixed names from one art pack's structure.
   */
  static String inferLabelFromPathAndFilename(String relativePath, String baseName, String group) {
    String label = inferLabelFromFilenameForGroup(baseName, group);
    String path = relativePath == null ? "" : relativePath.replace('\\', '/').toLowerCase(Locale.ROOT);
    String normalizedGroup = normalizeLayerGroupId(group);

    String prefix = "";
    if (path.contains("/head/normal/")) {
      prefix = "normal";
    } else if (path.contains("/head/tilted/")) {
      prefix = "tilted";
    } else if (path.contains("/arm front 01/holding phone/")) {
      prefix = "holding_phone";
    } else if (path.contains("/arm front 01/phone on ear/")) {
      prefix = "phone_on_ear";
    } else if (path.contains("/arm front 01/") && "arm_front".equals(normalizedGroup)) {
      prefix = "01";
    } else if (path.contains("/arm front 02/") && "arm_front".equals(normalizedGroup)) {
      prefix = "02";
    }

    if (prefix.isBlank() || label.isBlank() || sanitizeId(label).startsWith(prefix + "_")) {
      return label;
    }
    return sanitizeLabel(prefix + "_" + label);
  }

  /**
   * Returns one common name for a group's different spellings, such as {@code face} for {@code heads} and
   * {@code add} for {@code accessories}. Names without a known spelling are only cleaned up.
   */
  static String normalizeLayerGroupId(String group) {
    String key = sanitizeId(group);
    if (key.isBlank()) return "";
    return switch (key) {
      case "faces", "face_heads", "faces_heads", "head_faces", "heads" -> "face";
      case "snoots" -> "snoot";
      case "addition", "additions", "accessory", "accessories", "acc" -> "add";
      default -> GROUP_TOKEN_ALIASES.getOrDefault(key, key);
    };
  }

  /**
   * Splits a file name into group and label. The last word that is known as a group decides. Without one, the
   * first word is taken as the group and the rest as the label.
   *
   * @return the parts. The group is empty if the name has only one unknown word, which is then the label.
   */
  private static InferredGroupLabel inferGroupAndLabelFromFilename(String baseName) {
    String[] tokens = splitTokens(baseName);
    if (tokens.length == 0) {
      return new InferredGroupLabel("", "");
    }

    int groupTokenIndex = -1;
    String normalizedGroup = "";
    for (int i = 0; i < tokens.length; i++) {
      String mapped = normalizeGroupToken(tokens[i]);
      if (!mapped.isBlank()) {
        groupTokenIndex = i;
        normalizedGroup = mapped;
      }
    }
    if (groupTokenIndex >= 0) {
      return new InferredGroupLabel(normalizedGroup, inferLabelFromFilenameForGroup(baseName, normalizedGroup));
    }

    if (tokens.length >= 2) {
      String group = sanitizeId(tokens[0]);
      String label = sanitizeLabel(String.join("_", Arrays.copyOfRange(tokens, 1, tokens.length)));
      return new InferredGroupLabel(group, label);
    }

    return new InferredGroupLabel("", sanitizeLabel(tokens[0]));
  }

  /**
   * Result of a scan.
   *
   * @param sets the image sets found, by ID
   * @param imageCount number of images in all sets
   * @param cancelled whether the scan was stopped; the sets are then empty
   * @param charactersOnly whether only {@code characters} folders were searched
   */
  record LayeredCatalogScanResult(
      Map<String, LayeredSet> sets,
      int imageCount,
      boolean cancelled,
      boolean charactersOnly
  ) {
    /** Returns the empty result of a scan that was stopped. */
    static LayeredCatalogScanResult cancelledResult(boolean charactersOnly) {
      return new LayeredCatalogScanResult(Map.of(), 0, true, charactersOnly);
    }
  }

  /** A layer's group and label, guessed from its file name. */
  private record InferredGroupLabel(String group, String label) {}
}
