package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.vn.LayeredCharacterResolver;

/** Plans how each layer of a character is drawn while its expression changes. */
final class VnLayerCrossfade {
  private VnLayerCrossfade() {}

  record LayerDrawPlanEntry(String layerId, String path, double alpha) {}

  /**
   * Builds a per-layer draw plan for an expression transition: unchanged layers draw once at
   * full alpha (no flicker), changed pairs crossfade, added layers fade in, removed layers fade out.
   * Layers keep the order of the new expression. A replaced layer is drawn just below its replacement,
   * and a removed layer just below the layer that covered it before.
   */
  static List<LayerDrawPlanEntry> buildLayerCrossfadePlan(
      LayeredCharacterResolver.ExpressionLayerDiff diff,
      List<String> fromLayerOrder,
      List<String> toLayerOrder,
      Map<String, String> fromLayerPathsById,
      Map<String, String> toLayerPathsById,
      double baseAlpha,
      double progress) {
    Map<String, String> replacements = new HashMap<>();
    for (LayeredCharacterResolver.LayerChange change : diff.changedPairs()) {
      replacements.put(change.fromLayerId(), change.toLayerId());
    }

    // Old layers that fade out, by the new layer they are drawn below. The last ones go on top.
    Map<String, List<String>> fadingOutBelow = new HashMap<>();
    List<String> fadingOut = new ArrayList<>();
    for (String layerId : fromLayerOrder) {
      String replacement = replacements.get(layerId);
      if (replacement == null && !toLayerOrder.contains(layerId)) {
        fadingOut.add(layerId);
        continue;
      }
      if (replacement != null) fadingOut.add(layerId);
      fadingOutBelow.computeIfAbsent(replacement == null ? layerId : replacement, id -> new ArrayList<>())
          .addAll(fadingOut);
      fadingOut.clear();
    }

    List<LayerDrawPlanEntry> plan = new ArrayList<>();
    double fadeOutAlpha = baseAlpha * (1.0 - progress);
    for (String layerId : toLayerOrder) {
      addLayers(plan, fadingOutBelow.getOrDefault(layerId, List.of()), fromLayerPathsById, fadeOutAlpha);
      double alpha = diff.unchangedLayerIds().contains(layerId) ? baseAlpha : baseAlpha * progress;
      addLayers(plan, List.of(layerId), toLayerPathsById, alpha);
    }
    addLayers(plan, fadingOut, fromLayerPathsById, fadeOutAlpha);
    return plan;
  }

  private static void addLayers(
      List<LayerDrawPlanEntry> plan, List<String> layerIds, Map<String, String> pathsById, double alpha) {
    for (String layerId : layerIds) {
      String path = pathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, alpha));
    }
  }
}
