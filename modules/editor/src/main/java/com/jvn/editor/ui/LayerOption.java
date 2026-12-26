package com.jvn.editor.ui;

import java.io.File;
import java.util.Locale;

/** One image that can be chosen for a layer, or the choice of none. */
final class LayerOption {
  private static final String NONE_LABEL = "(none)";

  final String label;
  final String group;
  final String relativePath;
  final File file;
  final int sortKey;
  final String layerId;

  LayerOption(String label, String group, String relativePath, File file, int sortKey, String layerId) {
    this.label = label;
    this.group = group;
    this.relativePath = relativePath;
    this.file = file;
    this.sortKey = sortKey;
    this.layerId = layerId == null ? "" : layerId;
  }

  static LayerOption none() {
    return new LayerOption(NONE_LABEL, "none", "", null, Integer.MIN_VALUE, "");
  }

  boolean isNone() {
    return file == null;
  }

  static String layerOptionButtonText(LayerOption option) {
    return option == null ? "" : option.label;
  }

  static String layerOptionPopupText(LayerOption option) {
    if (option == null) return "";
    if (option.isNone()) return option.label;
    return layerOptionPopupText(option.label, option.relativePath);
  }

  static String layerOptionPopupText(String label, String relativePath) {
    String normalizedLabel = label == null ? "" : label.trim();
    String normalizedPath = relativePath == null ? "" : relativePath.trim();
    if (normalizedLabel.isBlank() || normalizedLabel.equals(normalizedPath)) {
      return normalizedPath;
    }
    return normalizedLabel + "  ·  " + normalizedPath;
  }

  static String layerOptionTooltipText(LayerOption option) {
    if (option == null) return null;
    return option.relativePath == null || option.relativePath.isBlank() ? option.label : option.relativePath;
  }

  static boolean matchesLayerOptionSearch(LayerOption option, String query) {
    if (option == null) return false;
    return matchesLayerOptionSearch(option.label, option.group, option.relativePath, query);
  }

  static boolean matchesLayerOptionSearch(String label, String group, String relativePath, String query) {
    String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    if (normalizedQuery.isBlank()) return true;
    return SearchableComboPopup.matchesSearchableText(label, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(relativePath, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(group, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(layerOptionPopupText(label, relativePath), normalizedQuery);
  }
}
