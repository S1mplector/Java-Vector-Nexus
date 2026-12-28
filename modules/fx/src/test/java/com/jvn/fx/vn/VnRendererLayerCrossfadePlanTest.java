package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jvn.core.vn.LayeredCharacterResolver;

class VnRendererLayerCrossfadePlanTest {

  @Test
  void unchangedLayersDrawOnceAtFullAlphaWhileChangedLayersCrossfade() {
    LayeredCharacterResolver.ExpressionLayerDiff diff = new LayeredCharacterResolver.ExpressionLayerDiff(
        List.of("body_default", "eye_normal"),
        List.of(new LayeredCharacterResolver.LayerChange("mouth_neutral", "mouth_open")),
        List.of(),
        List.of());
    List<String> toLayerOrder = List.of("body_default", "eye_normal", "mouth_open");
    Map<String, String> fromPaths = Map.of(
        "body_default", "body.png", "eye_normal", "eye_normal.png", "mouth_neutral", "mouth_neutral.png");
    Map<String, String> toPaths = Map.of(
        "body_default", "body.png", "eye_normal", "eye_normal.png", "mouth_open", "mouth_open.png");

    List<VnLayerCrossfade.LayerDrawPlanEntry> plan = VnLayerCrossfade.buildLayerCrossfadePlan(
        diff, List.of("body_default", "eye_normal", "mouth_neutral"), toLayerOrder, fromPaths, toPaths, 1.0, 0.375);

    assertEquals(
        List.of(
            new VnLayerCrossfade.LayerDrawPlanEntry("body_default", "body.png", 1.0),
            new VnLayerCrossfade.LayerDrawPlanEntry("eye_normal", "eye_normal.png", 1.0),
            new VnLayerCrossfade.LayerDrawPlanEntry("mouth_neutral", "mouth_neutral.png", 1.0),
            new VnLayerCrossfade.LayerDrawPlanEntry("mouth_open", "mouth_open.png", 0.5)),
        plan);
  }

  @Test
  void addedLayersFadeInAndRemovedLayersFadeOut() {
    LayeredCharacterResolver.ExpressionLayerDiff diff = new LayeredCharacterResolver.ExpressionLayerDiff(
        List.of("body_default"),
        List.of(),
        List.of("sparkle_fx"),
        List.of("hat_default"));
    List<String> toLayerOrder = List.of("body_default", "sparkle_fx");
    Map<String, String> fromPaths = Map.of("body_default", "body.png", "hat_default", "hat.png");
    Map<String, String> toPaths = Map.of("body_default", "body.png", "sparkle_fx", "sparkle.png");

    List<VnLayerCrossfade.LayerDrawPlanEntry> plan = VnLayerCrossfade.buildLayerCrossfadePlan(
        diff, List.of("body_default", "hat_default"), toLayerOrder, fromPaths, toPaths, 1.0, 0.875);

    assertEquals(
        List.of(
            new VnLayerCrossfade.LayerDrawPlanEntry("body_default", "body.png", 1.0),
            new VnLayerCrossfade.LayerDrawPlanEntry("sparkle_fx", "sparkle.png", 1.0),
            new VnLayerCrossfade.LayerDrawPlanEntry("hat_default", "hat.png", 0.5)),
        plan);
  }

  @Test
  void fadingLayersStayBelowTheLayersThatCoverThem() {
    List<String> from = List.of("cape", "body", "mouth_neutral", "scarf", "hat");
    List<String> to = List.of("body", "blush", "mouth_open", "hat");
    LayeredCharacterResolver.ExpressionLayerDiff diff = new LayeredCharacterResolver.ExpressionLayerDiff(
        List.of("body", "hat"),
        List.of(new LayeredCharacterResolver.LayerChange("mouth_neutral", "mouth_open")),
        List.of("blush"),
        List.of("cape", "scarf"));
    Map<String, String> fromPaths = Map.of(
        "cape", "c.png", "body", "b.png", "mouth_neutral", "m1.png", "scarf", "s.png", "hat", "h.png");
    Map<String, String> toPaths = Map.of("body", "b.png", "blush", "bl.png", "mouth_open", "m2.png", "hat", "h.png");

    List<String> order = VnLayerCrossfade.buildLayerCrossfadePlan(diff, from, to, fromPaths, toPaths, 1.0, 0.5)
        .stream().map(VnLayerCrossfade.LayerDrawPlanEntry::layerId).toList();

    assertEquals(List.of("cape", "body", "blush", "mouth_neutral", "mouth_open", "scarf", "hat"), order);
  }
}
