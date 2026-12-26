package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Which image set and which layers are selected before the user chooses any. */
final class LayeredSetDefaults {

  private LayeredSetDefaults() {}

  static int defaultOptionScore(String label) {
    String key = sanitizeId(label);
    if ("neutral".equals(key)) return 0;
    if ("default".equals(key)) return 1;
    if ("base".equals(key)) return 2;
    if (key.contains("neutral")) return 3;
    if (key.contains("default")) return 4;
    if (key.contains("base")) return 5;
    return 10;
  }

  static boolean isLikelyOptionalOverlayGroup(String groupName) {
    String g = sanitizeId(groupName);
    if (g.isBlank()) return false;
    return g.contains("arm")
        || g.contains("hand")
        || g.contains("gesture")
        || g.contains("phone")
        || g.contains("additions")
        || g.contains("addition")
        || g.contains("accessory")
        || g.contains("prop")
        || g.contains("item")
        || g.contains("glasses")
        || g.contains("cig")
        || g.contains("sweat")
        || g.contains("tail_front");
  }

  static boolean isLikelyBackgroundGroupName(String groupName) {
    String g = sanitizeId(groupName);
    if (g.isBlank()) return false;
    return g.equals("bg")
        || g.contains("background")
        || g.equals("field")
        || g.equals("scene")
        || g.equals("location")
        || g.equals("room")
        || g.equals("environment")
        || g.equals("menu")
        || g.equals("mainmenu")
        || g.equals("title")
        || g.equals("backdrop");
  }

  static boolean shouldSuppressBackgroundGroups(List<String> selectedGroupNames) {
    if (selectedGroupNames == null || selectedGroupNames.isEmpty()) return false;
    boolean hasBackground = false;
    boolean hasForeground = false;
    for (String groupName : selectedGroupNames) {
      if (isLikelyBackgroundGroupName(groupName)) {
        hasBackground = true;
      } else {
        hasForeground = true;
      }
    }
    return hasBackground && hasForeground;
  }

  static String chooseSetSelection(String previous, String preferred, List<String> visibleSetIds) {
    return chooseSetSelection(previous, preferred, visibleSetIds, Map.of());
  }

  static String chooseSetSelection(String previous, String preferred, List<String> visibleSetIds, Map<String, Integer> groupCounts) {
    if (visibleSetIds == null || visibleSetIds.isEmpty()) return null;

    if (previous != null && !previous.isBlank() && visibleSetIds.contains(previous)) {
      return previous;
    }

    String firstCharacterSet = findFirstCharacterSet(visibleSetIds);
    String layeredDefault = findLayeredDefaultSet(visibleSetIds, groupCounts);
    if (preferred != null && !preferred.isBlank() && visibleSetIds.contains(preferred)) {
      if (isCharacterSetId(preferred) || firstCharacterSet == null) {
        if (isCharacterSetId(preferred)) return preferred;
        if (layeredSetSize(preferred, groupCounts) > 1) return preferred;
        return layeredDefault == null ? preferred : layeredDefault;
      }
      return firstCharacterSet;
    }

    if (firstCharacterSet != null) {
      return firstCharacterSet;
    }
    if (layeredDefault != null) {
      return layeredDefault;
    }
    return visibleSetIds.get(0);
  }

  static boolean isCharacterSetId(String setId) {
    if (setId == null || setId.isBlank()) return false;
    String normalized = setId.replace('\\', '/').toLowerCase(Locale.ROOT);
    return normalized.startsWith("characters/")
        || normalized.contains("/characters/");
  }

  private static String findFirstCharacterSet(List<String> visibleSetIds) {
    if (visibleSetIds == null) return null;
    for (String id : visibleSetIds) {
      if (isCharacterSetId(id)) return id;
    }
    return null;
  }

  private static String findLayeredDefaultSet(List<String> visibleSetIds, Map<String, Integer> groupCounts) {
    if (visibleSetIds == null || visibleSetIds.isEmpty()) return null;
    int bestGroups = 1;
    String best = null;
    for (String id : visibleSetIds) {
      int groups = layeredSetSize(id, groupCounts);
      if (groups > bestGroups) {
        bestGroups = groups;
        best = id;
      }
    }
    return best;
  }

  private static int layeredSetSize(String setId, Map<String, Integer> groupCounts) {
    if (setId == null || groupCounts == null) return 0;
    Integer size = groupCounts.get(setId);
    return size == null ? 0 : Math.max(0, size);
  }
}
