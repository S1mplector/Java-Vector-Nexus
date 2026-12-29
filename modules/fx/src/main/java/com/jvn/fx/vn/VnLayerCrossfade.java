package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.vn.LayeredCharacterResolver;

/**
 * Plans how each layer of a character is drawn while its expression changes.
 *
 * <p>Fading two pictures in opposite directions makes the character transparent halfway, so that the background
 * shows through. The opacities here avoid that: the new picture appears over the old one, and the old one stays
 * for as long as it is needed to keep the character as opaque as before. The class only calculates;
 * {@link VnCharacterRenderer} does the drawing.
 */
final class VnLayerCrossfade {
  /** Part of the fade after which the new picture is complete. What is left of the old one disappears in the rest. */
  private static final double NEW_PICTURE_COMPLETE = 0.75;

  private VnLayerCrossfade() {}

  /**
   * Returns the opacity of a new picture that is drawn over the old one. It is complete after three quarters of
   * the fade.
   *
   * @param baseAlpha opacity of the whole character
   * @param progress progress of the fade from 0 to 1
   * @return opacity from 0 through {@code baseAlpha}
   */
  static double fadeIn(double baseAlpha, double progress) {
    return baseAlpha * newPictureShare(progress);
  }

  /**
   * Returns the opacity of the old picture below a new one with the opacity {@link #fadeIn}. Where both cover
   * the same pixel, they are together as opaque as the character is without a fade. Two pictures that simply
   * fade in opposite directions would let what is behind the character show through.
   *
   * @param baseAlpha opacity of the whole character
   * @param progress progress of the fade from 0 to 1
   * @return opacity from 0 through {@code baseAlpha}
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

  /** Returns how far the new picture has appeared, from 0 to 1. It reaches 1 before the fade ends. */
  private static double newPictureShare(double progress) {
    return Math.min(1.0, Math.max(0.0, progress / NEW_PICTURE_COMPLETE));
  }

  /**
   * One picture to draw during a fade.
   *
   * @param layerId id of the layer
   * @param path path of its picture
   * @param alpha opacity to draw it with, which already includes that of the character
   */
  record LayerDrawPlanEntry(String layerId, String path, double alpha) {}

  /**
   * Builds a per-layer draw plan for an expression transition: unchanged layers draw once at full alpha (no
   * flicker), changed pairs crossfade, added layers fade in, removed layers fade out.
   *
   * <p>Layers keep the order of the new expression. A replaced layer is drawn just below its replacement, and a
   * removed layer just below the layer that covered it before.
   *
   * @param diff which layers stay, change, appear and disappear
   * @param fromLayerOrder layer ids of the old expression, from the lowest to the highest
   * @param toLayerOrder layer ids of the new expression, from the lowest to the highest
   * @param fromLayerPathsById pictures of the old layers
   * @param toLayerPathsById pictures of the new layers
   * @param baseAlpha opacity of the whole character
   * @param progress progress of the fade from 0 to 1
   * @return the pictures in the order in which they are drawn. Layers without a picture are left out.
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

  /** Adds layers with the same opacity to the plan, skipping those without a picture. */
  private static void addLayers(
      List<LayerDrawPlanEntry> plan, List<String> layerIds, Map<String, String> pathsById, double alpha) {
    for (String layerId : layerIds) {
      String path = pathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, alpha));
    }
  }
}
