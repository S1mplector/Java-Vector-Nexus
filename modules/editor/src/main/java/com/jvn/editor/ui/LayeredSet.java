package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A character's or object's images, grouped into layers that can be combined. */
final class LayeredSet {
  final String id;
  String characterId;
  boolean scriptBacked;
  final Map<String, List<LayerOption>> groups = new LinkedHashMap<>();
  final List<String> defaultGroupOrder = new ArrayList<>();
  final Map<String, Map<String, String>> projectPresets = new LinkedHashMap<>();

  /** Creates an empty set. A null ID is replaced by a placeholder. */
  LayeredSet(String id) {
    this.id = Objects.requireNonNullElse(id, "(set)");
  }

  /** Adds an option to its group, and the group to the default order if it is new. Null is ignored. */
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

  /** Returns the preset to start with: a neutral one if there is any, otherwise the first, or an empty text. */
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
