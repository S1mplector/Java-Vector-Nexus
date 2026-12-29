package com.jvn.editor.ui;

import java.util.Locale;

/** File names and preset ids for exports from the Scene Lighting Studio and the layered image tool. */
final class ImageExportNames {
  private ImageExportNames() {}

  /**
   * Returns the ID of a stage preset, taken from an export's name or a charpreset tag without {@code preset_} and
   * {@code _tint}.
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
   * Suggests a file name for the lit image of a tag: its folder and file name, or its preset name, ending in {@code
   * _tint}.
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

  /** Returns a safe file name with the extension. A blank name becomes {@code export}. */
  static String buildExportFileName(String baseName, String extension) {
    String ext = sanitizeExportStem(extension, "dat");
    String stem = sanitizeExportStem(stripExtension(baseName), "export");
    return stem + "." + ext;
  }

  /**
   * Returns the text in lower case with underscores for everything but letters and digits, and without a file
   * extension. Returns the fallback, or an empty text if that is null, when nothing is left.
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
