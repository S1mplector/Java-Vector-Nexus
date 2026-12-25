package com.jvn.fx.vn;

import java.util.ArrayList;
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
   */
  static List<LayerDrawPlanEntry> buildLayerCrossfadePlan(
      LayeredCharacterResolver.ExpressionLayerDiff diff,
      List<String> toLayerOrder,
      Map<String, String> fromLayerPathsById,
      Map<String, String> toLayerPathsById,
      double baseAlpha,
      double progress) {
    List<LayerDrawPlanEntry> plan = new ArrayList<>();
    for (String layerId : diff.unchangedLayerIds()) {
      String path = toLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha));
    }
    for (LayeredCharacterResolver.LayerChange change : diff.changedPairs()) {
      String fromPath = fromLayerPathsById.get(change.fromLayerId());
      if (fromPath != null) plan.add(new LayerDrawPlanEntry(change.fromLayerId(), fromPath, baseAlpha * (1.0 - progress)));
      String toPath = toLayerPathsById.get(change.toLayerId());
      if (toPath != null) plan.add(new LayerDrawPlanEntry(change.toLayerId(), toPath, baseAlpha * progress));
    }
    for (String layerId : diff.addedLayerIds()) {
      String path = toLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha * progress));
    }
    for (String layerId : diff.removedLayerIds()) {
      String path = fromLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha * (1.0 - progress)));
    }
    return plan;
  }
}
