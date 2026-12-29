package com.jvn.editor.ui;

import java.io.File;
import java.util.Locale;

/**
 * One image that can be chosen for a layer, or the choice of none. Options never change after they are created.
 * They are compared by identity, so a new catalog scan creates options that differ from the old ones even for
 * the same images.
 */
final class LayerOption {
  private static final String NONE_LABEL = "(none)";

  final String label;
  final String group;
  final String relativePath;
  final File file;
  /** Position within the group; lower numbers come first. {@link #none()} has the lowest one. */
  final int sortKey;
  /** ID that a script declares for the image, or an empty text if the image was found by its file name. */
  final String layerId;

  /**
   * Creates an option.
   *
   * @param label name of the variant, such as {@code open}
   * @param group layer group it belongs to, such as {@code eyes}
   * @param relativePath path within the project, with forward slashes
   * @param file the image, or {@code null} only for the empty option
   * @param sortKey position within the group; lower numbers come first
   * @param layerId ID declared in a script; {@code null} or blank for an image found by its file name
   */
  LayerOption(String label, String group, String relativePath, File file, int sortKey, String layerId) {
    this.label = label;
    this.group = group;
    this.relativePath = relativePath;
    this.file = file;
    this.sortKey = sortKey;
    this.layerId = layerId == null ? "" : layerId;
  }

  /**
   * Creates the option that leaves a layer empty. Each call returns a new object, so use {@link #isNone} to
   * recognize it.
   */
  static LayerOption none() {
    return new LayerOption(NONE_LABEL, "none", "", null, Integer.MIN_VALUE, "");
  }

  /** Returns true if choosing this option leaves the layer empty. */
  boolean isNone() {
    return file == null;
  }

  /** Returns the text shown while the list is closed. */
  static String layerOptionButtonText(LayerOption option) {
    return option == null ? "" : option.label;
  }

  /** Returns the text shown in the open list. */
  static String layerOptionPopupText(LayerOption option) {
    if (option == null) return "";
    if (option.isNone()) return option.label;
    return layerOptionPopupText(option.label, option.relativePath);
  }

  /** Joins label and path, or returns only the path if the label adds nothing. */
  static String layerOptionPopupText(String label, String relativePath) {
    String normalizedLabel = label == null ? "" : label.trim();
    String normalizedPath = relativePath == null ? "" : relativePath.trim();
    if (normalizedLabel.isBlank() || normalizedLabel.equals(normalizedPath)) {
      return normalizedPath;
    }
    return normalizedLabel + "  ·  " + normalizedPath;
  }

  /** Returns the image's path, or the label if it has none. */
  static String layerOptionTooltipText(LayerOption option) {
    if (option == null) return null;
    return option.relativePath == null || option.relativePath.isBlank() ? option.label : option.relativePath;
  }

  /**
   * Returns whether the option's label, group or path matches the search text. See
   * {@link SearchableComboPopup#matchesSearchableText} for how texts are compared. {@code null} never matches.
   */
  static boolean matchesLayerOptionSearch(LayerOption option, String query) {
    if (option == null) return false;
    return matchesLayerOptionSearch(option.label, option.group, option.relativePath, query);
  }

  /** Returns true if any of the texts matches. A blank search matches everything. */
  static boolean matchesLayerOptionSearch(String label, String group, String relativePath, String query) {
    String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    if (normalizedQuery.isBlank()) return true;
    return SearchableComboPopup.matchesSearchableText(label, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(relativePath, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(group, normalizedQuery)
        || SearchableComboPopup.matchesSearchableText(layerOptionPopupText(label, relativePath), normalizedQuery);
  }
}
