package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.vn.LayeredCharacterResolver;

/** Plans how each layer of a character is drawn while its expression changes. */
final class VnLayerCrossfade {
  /** Part of the fade after which the new picture is complete. What is left of the old one disappears in the rest. */
  private static final double NEW_PICTURE_COMPLETE = 0.75;

  private VnLayerCrossfade() {}

  /**
   * Opacity of a new picture that is drawn over the old one.
   *
   * @param baseAlpha opacity of the whole character
   * @param progress progress of the fade from 0 to 1
   */
  static double fadeIn(double baseAlpha, double progress) {
    return baseAlpha * newPictureShare(progress);
  }

  /**
   * Opacity of the old picture below a new one with the opacity {@link #fadeIn}. Where both cover the same pixel,
   * they are together as opaque as the character is without a fade. Two pictures that simply fade in opposite
   * directions would let what is behind the character show through.
   *
   * @param baseAlpha opacity of the whole character
   * @param progress progress of the fade from 0 to 1
   */
  static double fadeOut(double baseAlpha, double progress) {
    double share = newPictureShare(progress);
    if (baseAlpha >= 0.999) {
      // An opaque old picture stays until the new one hides it. Only parts that stick out are still seen after that.
      if (share < 1.0) return baseAlpha;
      return baseAlpha * Math.min(1.0, Math.max(0.0, (1.0 - progress) / (1.0 - NEW_PICTURE_COMPLETE)));
    }
    return baseAlpha * (1.0 - share) / (1.0 - baseAlpha * share);
  }

  private static double newPictureShare(double progress) {
    return Math.min(1.0, Math.max(0.0, progress / NEW_PICTURE_COMPLETE));
  }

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
    double fadeInAlpha = fadeIn(baseAlpha, progress);
    double fadeOutAlpha = fadeOut(baseAlpha, progress);
    for (String layerId : toLayerOrder) {
      addLayers(plan, fadingOutBelow.getOrDefault(layerId, List.of()), fromLayerPathsById, fadeOutAlpha);
      double alpha = diff.unchangedLayerIds().contains(layerId) ? baseAlpha : fadeInAlpha;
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
