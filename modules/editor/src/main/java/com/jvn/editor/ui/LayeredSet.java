package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A character's or object's images, grouped into layers that can be combined: usually one image per group, such
 * as one mouth and one pair of eyes. {@link LayeredImageCatalog} creates the sets.
 *
 * <p>The lists and maps are changed directly while the project is scanned. Afterwards they are only read.
 */
final class LayeredSet {
  /** Identifies the set, usually the folder of its images. */
  final String id;
  /** Character ID that scripts use, or {@code null} for a set that was only found by its folder. */
  String characterId;
  /** Whether scripts declare the set. If not, its groups and labels are guesses. */
  boolean scriptBacked;
  /** The images of each group, by group name. */
  final Map<String, List<LayerOption>> groups = new LinkedHashMap<>();
  /**
   * Group names in the order in which they were added. For a set declared by scripts, this is the order of its
   * {@code @charlayer} lines and the order in which the tool first stacks the layers.
   */
  final List<String> defaultGroupOrder = new ArrayList<>();
  /** Presets that scripts declare: for each name, the chosen image of each group. */
  final Map<String, Map<String, String>> projectPresets = new LinkedHashMap<>();

  /** Creates an empty set. A null ID is replaced by a placeholder. */
  LayeredSet(String id) {
    this.id = Objects.requireNonNullElse(id, "(set)");
  }

  /**
   * Adds an option to its group. A new group is also added at the end of the default order. {@code null} is
   * ignored.
   */
  void add(LayerOption option) {
    if (option == null) return;
    groups.computeIfAbsent(option.group, k -> {
      if (!defaultGroupOrder.contains(option.group)) {
        defaultGroupOrder.add(option.group);
      }
      return new ArrayList<>();
    }).add(option);
  }

  /** Returns true if the image is already in the set, in any group. */
  boolean containsRelativePath(String relativePath) {
    if (relativePath == null || relativePath.isBlank()) return false;
    for (List<LayerOption> options : groups.values()) {
      if (options == null) continue;
      for (LayerOption option : options) {
        if (option != null && Objects.equals(option.relativePath, relativePath)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Returns the preset to start with: one named {@code neutral}, {@code default}, {@code idle} or
   * {@code normal}, in this order, otherwise the first one. Returns an empty text if the scripts declare no
   * presets.
   */
  String defaultProjectPresetName() {
    if (projectPresets.isEmpty()) return "";
    for (String key : List.of("neutral", "default", "idle", "normal")) {
      for (String presetName : projectPresets.keySet()) {
        if (key.equalsIgnoreCase(presetName)) return presetName;
      }
    }
    return projectPresets.keySet().iterator().next();
  }
}
