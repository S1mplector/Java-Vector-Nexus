package com.jvn.editor.ui;

import com.jvn.editor.ui.AssetAutoLabelService.AssetKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rules for guessing from a file's path what it is and what to call it. All classes for asset labels use them.
 * Except for {@link #isSupportedAsset} and {@link #requireProjectRoot}, the methods only look at text and not
 * at the disk.
 */
final class AssetPathHeuristics {
  private static final Set<String> IMAGE_EXTENSIONS = Set.of(
      "png", "jpg", "jpeg", "gif", "bmp", "webp", "svg", "tif", "tiff");
  private static final Set<String> AUDIO_EXTENSIONS = Set.of(
      "ogg", "wav", "mp3", "flac", "aac", "m4a", "aif", "aiff", "opus");
  private static final Set<String> VIDEO_EXTENSIONS = Set.of(
      "mp4", "webm", "mov", "avi", "mkv");
  private static final Set<String> FONT_EXTENSIONS = Set.of("ttf", "otf", "ttc", "woff", "woff2");
  private static final Set<String> DATA_EXTENSIONS = Set.of(
      "json", "yaml", "yml", "toml", "xml", "properties", "csv", "tsv");

  private AssetPathHeuristics() {}

  /** Returns whether a file exists and has an extension that is known as an asset. */
  static boolean isSupportedAsset(Path path) {
    return path != null && Files.isRegularFile(path) && !"File".equals(mediaType(path.getFileName().toString()));
  }

  /** Folders of a project in which assets are searched. */
  static final List<String> ASSET_ROOTS = List.of("assets", "game/images", "game/audio", "game/fonts", "game/video", "game/ui");

  /**
   * Returns the broad type of a file by its extension: {@code Image}, {@code Audio}, {@code Video},
   * {@code Font}, {@code Data}, or {@code File} for anything else.
   */
  static String mediaType(String filename) {
    String ext = extension(filename);
    if (IMAGE_EXTENSIONS.contains(ext) || Set.of("ico", "icns").contains(ext)) return "Image";
    if (AUDIO_EXTENSIONS.contains(ext)) return "Audio";
    if (VIDEO_EXTENSIONS.contains(ext)) return "Video";
    if (FONT_EXTENSIONS.contains(ext)) return "Font";
    if (DATA_EXTENSIONS.contains(ext)) return "Data";
    return "File";
  }

  /** Returns a name as an ID and also separates words written like {@code happyFace}. */
  static String nameTokens(String value) {
    return sanitizeId(value.replaceAll("([a-z0-9])([A-Z])", "$1_$2"));
  }

  /** Words that mark a picture as a part of a character instead of a whole one. */
  private static final Set<String> LAYER_PARTS = Set.of("layer", "layers", "eyes", "eye", "mouth",
      "brow", "brows", "eyebrows", "snoot", "snoots", "hair", "body", "bodies", "outfit", "outfits", "additions",
      "arm", "arms", "leg", "legs", "hand", "hands", "tail", "head", "torso", "accessories");

  /** Returns whether a folder or the file name contains a word for a part of a character, such as {@code eyes}. */
  static boolean isLayer(String path) {
    for (String part : pathParts(path)) {
      for (String token : nameTokens(stem(part)).split("_")) if (LAYER_PARTS.contains(token)) return true;
    }
    return false;
  }

  /** Returns whether the type is a picture or layer of a character. */
  static boolean characterArt(AssetKind kind) {
    return kind == AssetKind.CHARACTER_LAYER || kind == AssetKind.CHARACTER_SPRITE;
  }

  /**
   * Guesses the type of an asset. The extension comes first, then the names of folders, then the file name. A
   * picture that nothing is known about is {@link AssetAutoLabelService.AssetKind#UNKNOWN}.
   *
   * @param path path of the asset, preferably relative to the project so that folders outside it don't count;
   *     may be {@code null}
   */
  static AssetKind kindFromPath(Path path) {
    if (path == null) return AssetKind.UNKNOWN;
    String normalized = path.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
    String ext = extension(path.getFileName() == null ? "" : path.getFileName().toString());
    String name = nameTokens(stem(path.getFileName().toString()));
    if (AUDIO_EXTENSIONS.contains(ext)) {
      if (containsSegment(normalized, "voices") || containsSegment(normalized, "voice")
          || name.startsWith("voice_") || name.startsWith("vo_")) return AssetKind.VOICE;
      if (containsSegment(normalized, "music") || containsSegment(normalized, "bgm")
          || name.startsWith("bgm_") || name.startsWith("music_")) return AssetKind.MUSIC;
      if (containsSegment(normalized, "sfx") || containsSegment(normalized, "sounds")
          || name.startsWith("sfx_")) return AssetKind.SOUND_EFFECT;
      return AssetKind.AUDIO;
    }
    if (Set.of("ico", "icns").contains(ext) || normalized.endsWith("/assets/icon.png")
        || normalized.equals("assets/icon.png")) return AssetKind.PROJECT_ICON;
    if (VIDEO_EXTENSIONS.contains(ext)) return AssetKind.VIDEO;
    if (FONT_EXTENSIONS.contains(ext)) return AssetKind.FONT;
    if (DATA_EXTENSIONS.contains(ext)) return AssetKind.DATA;
    if (!IMAGE_EXTENSIONS.contains(ext)) return AssetKind.UNKNOWN;
    if (containsSegment(normalized, "background") || containsSegment(normalized, "backgrounds")
        || containsSegment(normalized, "bg")) return AssetKind.BACKGROUND;
    if (containsSegment(normalized, "panels") || containsSegment(normalized, "panel")
        || normalized.contains("comic")) return AssetKind.PANEL;
    if (containsSegment(normalized, "ui") || containsSegment(normalized, "phone")
        || containsSegment(normalized, "menu") || containsSegment(normalized, "hud")) {
      return AssetKind.UI;
    }
    if (normalized.contains("/ui_") || normalized.contains("/text box/")
        || normalized.contains("/choices/") || normalized.contains("/pause_menu/")
        || normalized.contains("/phone assets/") || normalized.contains("/title screen")
        || normalized.contains("/quit/") || normalized.contains("/cursor")
        || normalized.endsWith("/end_of_text_icon.png")) {
      return AssetKind.UI;
    }
    if (containsSegment(normalized, "effects") || containsSegment(normalized, "effect")
        || containsSegment(normalized, "fx") || normalized.contains("particle")) {
      return AssetKind.EFFECT;
    }
    if (containsSegment(normalized, "props") || containsSegment(normalized, "prop")
        || containsSegment(normalized, "miscs") || containsSegment(normalized, "misc")
        || containsSegment(normalized, "items")) return AssetKind.PROP;
    String fileStem = name;
    if (fileStem.matches("(?:bg|background)(?:_.*)?")
        || fileStem.matches(".*_(?:bg|background)")) return AssetKind.BACKGROUND;
    if (fileStem.matches("(?:panel|comic)(?:_.*)?")) return AssetKind.PANEL;
    if (fileStem.matches(".*(?:button|icon|menu|textbox|text_box|hud).*")
        || fileStem.startsWith("ui_")) return AssetKind.UI;
    if (fileStem.matches("(?:fx|effect|particle)(?:_.*)?")) return AssetKind.EFFECT;
    if (containsSegment(normalized, "lunch_table")) return AssetKind.CHARACTER_LAYER;
    if (containsSegment(normalized, "sprites") || containsSegment(normalized, "portraits")
        || containsSegment(normalized, "characters") || containsSegment(normalized, "character")) {
      return isLayer(path.toString()) ? AssetKind.CHARACTER_LAYER : AssetKind.CHARACTER_SPRITE;
    }
    return AssetKind.UNKNOWN;
  }

  /**
   * Returns the ID of the character to whose folder a file belongs, or an empty text. It is the first folder
   * below one such as {@code characters} whose name isn't general, like {@code poses} or {@code eyes}.
   */
  static String characterFolder(String path) {
    List<String> parts = pathParts(path);
    for (int i = 0; i < parts.size() - 1; i++) {
      if (!CHARACTER_ROOTS.contains(parts.get(i).toLowerCase(Locale.ROOT))) continue;
      for (int j = i + 1; j < parts.size() - 1; j++) {
        String id = sanitizeId(parts.get(j));
        if (id.isEmpty() || CHARACTER_ROOTS.contains(id) || LAYER_PARTS.contains(id)
            || Set.of("imported", "poses", "expressions", "images").contains(id)) continue;
        return id;
      }
    }
    return "";
  }

  /** Folders that contain one folder for each character. */
  private static final Set<String> CHARACTER_ROOTS = Set.of("characters", "character", "portraits",
      "sprites", "voices", "voice");

  /**
   * Guesses to which character or thing an asset belongs.
   *
   * @param relativePath path relative to the project
   * @param kind type of the asset
   * @return an ID, or an empty text for types without an owner
   */
  static String inferOwner(String relativePath, AssetKind kind) {
    List<String> parts = pathParts(relativePath);
    String folderOwner = characterFolder(relativePath);
    if (kind.acceptsOwner() && !folderOwner.isBlank() && (characterArt(kind) || kind == AssetKind.VOICE)) return folderOwner;
    int lunch = indexOf(parts, "lunch_table");
    if (lunch >= 0 && lunch + 1 < parts.size() - 1) {
      return sanitizeId(parts.get(lunch + 1) + "_lunch");
    }
    if (kind == AssetKind.PANEL) {
      String name = Path.of(relativePath).getFileName().toString();
      Matcher matcher = Pattern.compile("(?i)(panel[_-]?[a-z0-9]+(?:[_-][a-z0-9]+)?)")
          .matcher(stem(name));
      return sanitizeId(matcher.find() ? matcher.group(1) : "panel_asset");
    }
    if (kind == AssetKind.PROP || kind == AssetKind.EFFECT || kind == AssetKind.UI) {
      return inferEntityId(relativePath, kind);
    }
    if (kind == AssetKind.CHARACTER_SPRITE || kind == AssetKind.CHARACTER_LAYER) {
      return nameTokens(stem(Path.of(relativePath).getFileName().toString()));
    }
    return "";
  }

  /**
   * Makes the ID of a thing from a file name. A part after {@code " - "}, general words such as {@code props}
   * at the beginning, and a number at the end of longer names are dropped, so that the pictures of one thing
   * get the same ID.
   */
  static String inferEntityId(String relativePath, AssetKind kind) {
    String originalStem = stem(Path.of(relativePath).getFileName().toString());
    int separator = originalStem.lastIndexOf("_-_");
    if (separator < 0) separator = originalStem.lastIndexOf(" - ");
    String label = sanitizeId(separator > 0 ? originalStem.substring(0, separator) : originalStem);
    label = label.replaceFirst("^(assets?|images?|sprites?|props?|effects?|ui)_+", "");
    String[] tokens = label.split("_");
    if (tokens.length > 2 && tokens[tokens.length - 1].matches("\\d+")) {
      label = String.join("_", java.util.Arrays.copyOf(tokens, tokens.length - 1));
    }
    return label.isBlank() ? kind.name().toLowerCase(Locale.ROOT) + "_asset" : label;
  }

  /**
   * Makes a label from a file name. The name of the owner and general words at the beginning are left out,
   * because the owner is part of the declaration. Layers in a folder such as {@code eyes} get a label that
   * starts with the part, preceded by the direction of the head if a folder names one, for example
   * {@code side_eyes_closed}.
   *
   * @param relativePath path relative to the project
   * @param kind type of the asset
   * @param owner ID of its owner, or an empty text
   * @return a valid ID, never empty
   */
  static String inferLabel(String relativePath, AssetKind kind, String owner) {
    Path path = Path.of(relativePath);
    String originalStem = stem(path.getFileName().toString());
    String normalized = nameTokens(originalStem);
    String ownerNormalized = sanitizeId(owner);
    normalized = stripApproximatePrefix(normalized, ownerNormalized);
    List<String> parts = pathParts(relativePath);
    int characterRoot = indexOf(parts, "characters", "character");
    if (characterRoot >= 0 && characterRoot + 1 < parts.size() - 1) {
      normalized = stripApproximatePrefix(
          normalized, sanitizeId(parts.get(characterRoot + 1)));
    }
    normalized = normalized.replaceFirst("^(assets?|images?|sprites?|props?)_+", "");
    normalized = normalized.replace("_-_", "_").replaceAll("_+", "_");

    String parent = parts.size() > 1 ? sanitizeId(parts.get(parts.size() - 2)) : "";
    String orientation = "";
    for (int i = Math.max(0, parts.size() - 5); i < parts.size() - 1; i++) {
      String value = sanitizeId(parts.get(i));
      if (value.contains("head_normal") || "normal".equals(value)) orientation = "normal";
      if (value.contains("head_side") || "side".equals(value)) orientation = "side";
      if (value.contains("head_tilted") || "tilted".equals(value)) orientation = "tilted";
    }
    String suffix = suffixAfterSeparator(originalStem);
    if (kind == AssetKind.CHARACTER_LAYER && !parent.isBlank()
        && Set.of("eyes", "mouth", "snoot", "snoots", "body", "additions", "addon")
            .contains(parent)) {
      String category = parent.endsWith("s") && !"eyes".equals(parent)
          ? parent.substring(0, parent.length() - 1) : parent;
      String semanticSuffix = sanitizeId(suffix);
      if (semanticSuffix.isBlank()) {
        int categoryIndex = normalized.indexOf(parent + "_");
        if (categoryIndex < 0) categoryIndex = normalized.indexOf(category + "_");
        if (categoryIndex >= 0) {
          int start = categoryIndex + (normalized.startsWith(parent, categoryIndex)
              ? parent.length() : category.length()) + 1;
          semanticSuffix = normalized.substring(Math.min(start, normalized.length()));
        }
      }
      semanticSuffix = semanticSuffix.replaceFirst("^" + Pattern.quote(parent) + "_+", "")
          .replaceFirst("^" + Pattern.quote(category) + "_+", "");
      StringBuilder semantic = new StringBuilder();
      if (!orientation.isBlank()) semantic.append(orientation).append('_');
      semantic.append(category);
      if (!semanticSuffix.isBlank() && !semanticSuffix.equals(category)) {
        semantic.append('_').append(semanticSuffix);
      }
      normalized = semantic.toString();
    }
    if (kind == AssetKind.BACKGROUND) {
      normalized = normalized.replaceFirst("^(?:bg|background)_+", "");
    }
    if ((kind == AssetKind.UI || kind == AssetKind.EFFECT) && normalized.matches("\\d+")) {
      normalized = "frame_" + normalized;
    }
    if (normalized.isBlank() && kind.isVnsDeclarable()) normalized = "default";
    return sanitizeId(normalized.isBlank()
        ? kind.name().toLowerCase(Locale.ROOT) + "_asset" : normalized);
  }

  /**
   * Returns a label that its owner doesn't use yet, adding {@code _2}, {@code _3} and so on if necessary. The
   * set isn't changed.
   *
   * @param owner ID of the owner, or an empty text
   * @param candidate wanted label
   * @param used labels in use, as returned by {@link #scopeKey}
   */
  static String uniqueLabel(String owner, String candidate, Set<String> used) {
    String base = sanitizeId(candidate);
    if (base.isBlank()) base = "asset";
    String value = base;
    int suffix = 2;
    while (used.contains(scopeKey(owner, value))) value = base + "_" + suffix++;
    return value;
  }

  /**
   * Returns the folder within {@code assets} into which an imported file of this type goes.
   *
   * @param kind type of the asset
   * @param owner character it belongs to; may be blank or {@code null}
   */
  static String recommendedDirectory(AssetKind kind, String owner) {
    return switch (kind) {
      case BACKGROUND -> "backgrounds";
      case CHARACTER_LAYER, CHARACTER_SPRITE -> owner == null || owner.isBlank()
          ? "characters/imported" : "characters/" + sanitizeId(owner);
      case PROP -> "props";
      case PANEL -> "panels";
      case UI -> "ui";
      case EFFECT -> "effects";
      case AUDIO -> "audio";
      case VOICE -> owner == null || owner.isBlank() ? "audio/voice" : "audio/voice/" + sanitizeId(owner);
      case MUSIC -> "audio/music";
      case SOUND_EFFECT -> "audio/sfx";
      case PROJECT_ICON -> "ui";
      case VIDEO -> "video";
      case FONT -> "fonts";
      case DATA -> "data";
      case UNKNOWN -> "import";
    };
  }

  /**
   * Returns the absolute folder of a project.
   *
   * @throws IOException if it is {@code null} or doesn't exist
   */
  static Path requireProjectRoot(Path root) throws IOException {
    Path normalized = root == null ? null : root.toAbsolutePath().normalize();
    if (normalized == null || !Files.isDirectory(normalized)) {
      throw new IOException("No project is open");
    }
    return normalized;
  }

  /**
   * Returns the path of a file relative to the project, with forward slashes.
   *
   * @param root absolute folder of the project
   * @param file a file in it
   */
  static String relative(Path root, Path file) {
    return normalizeRelative(root.relativize(file.toAbsolutePath().normalize()).toString());
  }

  /**
   * Returns a path with forward slashes and without {@code ./} or a slash at the beginning. {@code null} gives
   * an empty text.
   */
  static String normalizeRelative(String value) {
    if (value == null) return "";
    String normalized = value.strip().replace('\\', '/');
    while (normalized.startsWith("./")) normalized = normalized.substring(2);
    while (normalized.startsWith("/")) normalized = normalized.substring(1);
    return normalized;
  }

  /** Returns the folder of a relative path, or an empty text if it has none. */
  static String parentPath(String path) {
    String normalized = normalizeRelative(path);
    int slash = normalized.lastIndexOf('/');
    return slash < 0 ? "" : normalized.substring(0, slash);
  }

  /** Returns the folders and the file name of a relative path. */
  static List<String> pathParts(String path) {
    String[] raw = normalizeRelative(path).split("/");
    List<String> parts = new ArrayList<>();
    for (String value : raw) if (!value.isBlank()) parts.add(value);
    return parts;
  }

  /**
   * Turns a text into a valid ID: lowercase letters, digits and single underscores. If it would start with a
   * digit, {@code asset_} is put before it. Letters other than a through z are replaced, so a name without any
   * of them gives an empty text.
   */
  static String sanitizeId(String value) {
    String normalized = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    normalized = normalized.replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    if (normalized.isBlank()) return "";
    return Character.isDigit(normalized.charAt(0)) ? "asset_" + normalized : normalized;
  }

  /**
   * Returns the key under which a label is unique: the owner, a slash and the label. Different owners can use
   * the same label.
   */
  static String scopeKey(String owner, String label) {
    return sanitizeId(owner) + "/" + sanitizeId(label);
  }

  /**
   * Removes a prefix from a name. Each word may differ by up to two missing or additional letters at its
   * beginning. If the prefix doesn't match, the name is returned as it is.
   */
  private static String stripApproximatePrefix(String value, String prefix) {
    if (value == null || value.isBlank() || prefix == null || prefix.isBlank()) return value;
    if (value.equals(prefix)) return "";
    if (value.startsWith(prefix + "_")) return value.substring(prefix.length() + 1);
    String[] valueParts = value.split("_");
    String[] prefixParts = prefix.split("_");
    if (valueParts.length <= prefixParts.length) return value;
    for (int i = 0; i < prefixParts.length; i++) {
      String actual = valueParts[i];
      String expected = prefixParts[i];
      boolean close = actual.equals(expected)
          || (actual.endsWith(expected) && actual.length() - expected.length() <= 2)
          || (expected.endsWith(actual) && expected.length() - actual.length() <= 2);
      if (!close) return value;
    }
    return String.join("_", java.util.Arrays.copyOfRange(
        valueParts, prefixParts.length, valueParts.length));
  }

  /**
   * Returns the position of the first folder or file with one of the names, or -1. The names to look for must
   * be lowercase.
   */
  private static int indexOf(List<String> parts, String... candidates) {
    Set<String> wanted = Set.of(candidates);
    for (int i = 0; i < parts.size(); i++) {
      if (wanted.contains(parts.get(i).toLowerCase(Locale.ROOT))) return i;
    }
    return -1;
  }

  /**
   * Returns whether a path contains a folder or file with exactly this name.
   *
   * @param path lowercase path with forward slashes
   */
  private static boolean containsSegment(String path, String segment) {
    return ("/" + path + "/").contains("/" + segment.toLowerCase(Locale.ROOT) + "/");
  }

  /** Returns a file name without its extension. {@code null} gives an empty text. */
  static String stem(String fileName) {
    int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
    return dot > 0 ? fileName.substring(0, dot) : fileName == null ? "" : fileName;
  }

  /** Returns the extension of a file name in lowercase without the dot, or an empty text. */
  private static String extension(String fileName) {
    int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
    return dot >= 0 && dot + 1 < fileName.length()
        ? fileName.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
  }

  /** Returns the part of a name after the last {@code _-_} or {@code " - "}, or an empty text. */
  private static String suffixAfterSeparator(String stem) {
    if (stem == null) return "";
    int separator = stem.lastIndexOf("_-_");
    if (separator < 0) separator = stem.lastIndexOf(" - ");
    return separator < 0 ? "" : stem.substring(separator + 3);
  }
}
