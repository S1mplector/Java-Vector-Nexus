package com.jvn.editor.ui;

import java.util.Locale;

/**
 * File names and preset IDs for exports from the Scene Lighting Studio and the layered image tool. Names only
 * consist of lower case letters, digits and underscores, so they work on every system and as identifiers in
 * scripts.
 */
final class ImageExportNames {
  private ImageExportNames() {}

  /**
   * Returns the ID of a stage preset. {@code preset_} at the start and {@code _tint} at the end are removed,
   * because exports of the studio get them automatically. If nothing is left, the ID is {@code stage_preset}.
   *
   * @param baseName file name of an export, or the tag of a charpreset
   */
  static String buildStagePresetId(String baseName) {
    String normalized = ImageToolSupport.trimPath(baseName);
    String stem = normalized.startsWith(LightingAssetTags.PRESET_TAG_PREFIX)
        ? sanitizeExportStem(normalized.substring(LightingAssetTags.PRESET_TAG_PREFIX.length()), "stage_preset")
        : sanitizeExportStem(stripExtension(baseName), "stage_preset");
    if (stem.endsWith("_tint")) {
      stem = stem.substring(0, stem.length() - "_tint".length());
    }
    if (stem.startsWith("preset_") && stem.length() > "preset_".length()) {
      stem = stem.substring("preset_".length());
    }
    return stem.isBlank() ? "stage_preset" : stem;
  }

  /**
   * Suggests a file name without extension for the lit image of a tag. It always ends in {@code _tint}.
   *
   * <p>For a charpreset, it is the character and expression. For an image, it is the file name with the name of
   * its folder in front, unless the file name already contains it. A blank tag gives {@code image_tint}.
   */
  static String buildDefaultTintExportStem(String tag) {
    String normalized = tag == null ? "" : tag.trim().replace('\\', '/');
    if (normalized.isBlank()) return "image_tint";
    if (normalized.startsWith(LightingAssetTags.PRESET_TAG_PREFIX)) {
      String presetName = normalized.substring(LightingAssetTags.PRESET_TAG_PREFIX.length());
      String stem = sanitizeExportStem(presetName, "preset_tint");
      return stem.endsWith("_tint") ? stem : stem + "_tint";
    }
    String[] segments = normalized.split("/");
    String fileStem = sanitizeExportStem(stripExtension(segments.length == 0 ? normalized : segments[segments.length - 1]), "image");
    String parentStem = segments.length >= 2 ? sanitizeExportStem(segments[segments.length - 2], "") : "";
    String stem;
    if (parentStem.isBlank() || fileStem.contains(parentStem)) {
      stem = fileStem;
    } else {
      stem = parentStem + "_" + fileStem;
    }
    return stem.endsWith("_tint") ? stem : stem + "_tint";
  }

  /**
   * Returns a safe file name with the extension. Folders and an old extension of {@code baseName} are dropped.
   *
   * @param baseName wanted name; a blank one becomes {@code export}
   * @param extension extension without a dot; a blank one becomes {@code dat}
   */
  static String buildExportFileName(String baseName, String extension) {
    String ext = sanitizeExportStem(extension, "dat");
    String stem = sanitizeExportStem(stripExtension(baseName), "export");
    return stem + "." + ext;
  }

  /**
   * Returns the text in lower case with one underscore for each run of characters that aren't English letters
   * or digits, and none at the ends. A file extension is removed first.
   *
   * @param raw text to clean up; may be {@code null}
   * @param fallback result if nothing is left; {@code null} means an empty text
   */
  static String sanitizeExportStem(String raw, String fallback) {
    String value = raw == null ? "" : raw.trim().replace('\\', '/');
    if (value.isBlank()) return fallback == null ? "" : fallback;
    String sanitized = value
        .replaceAll("\\.[A-Za-z0-9]+$", "")
        .replaceAll("[^A-Za-z0-9]+", "_")
        .replaceAll("_+", "_")
        .replaceAll("^_+", "")
        .replaceAll("_+$", "")
        .toLowerCase(Locale.ROOT);
    if (sanitized.isBlank()) return fallback == null ? "" : fallback;
    return sanitized;
  }

  /** Returns the file name of a path without its extension. A leading dot doesn't count as one. */
  static String stripExtension(String raw) {
    if (raw == null) return "";
    String value = raw.trim();
    int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
    if (slash >= 0 && slash < value.length() - 1) {
      value = value.substring(slash + 1);
    }
    int dot = value.lastIndexOf('.');
    if (dot > 0) {
      value = value.substring(0, dot);
    }
    return value;
  }
}
