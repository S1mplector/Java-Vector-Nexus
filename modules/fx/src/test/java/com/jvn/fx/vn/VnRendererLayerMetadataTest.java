package com.jvn.fx.vn;

import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VnRendererLayerMetadataTest {
  @Test void cachedTopologyStillResolvesNewMovingAndReplacedProxies() {
    VnCharacterLayers topology = new VnCharacterLayers();
    VnCharacter character = character("body.png");
    var accessor = new VnCharacterSceneAccessor();
    topology.setTimelineAccessor(accessor);
    List<VnCharacterLayers.SpriteLayer> layers = layers(topology, character, "hero");
    var body = layers.getFirst();
    assertTrue(topology.resolveLayerTransforms(body, Map.of()).isEmpty());

    var proxy = accessor.findEntity("hero_body");
    proxy.setPosition(12, 34);
    var transforms = topology.resolveLayerTransforms(body, Map.of());
    assertSame(proxy, transforms.getFirst().proxy());
    assertSame(layers, layers(topology, character, "hero"), "Warm frames reuse immutable topology");
    proxy.setPosition(56, 78);
    assertEquals(56, transforms.getFirst().proxy().getX());

    accessor.clear();
    assertTrue(topology.resolveLayerTransforms(body, Map.of()).isEmpty());
    var replacement = accessor.findEntity("hero_body");
    var replacementTransforms = topology.resolveLayerTransforms(body, Map.of());
    assertSame(replacement, replacementTransforms.getFirst().proxy());
  }

  @Test void reloadedDefinitionsSlotsAndCacheClearsDoNotReuseStaleMetadata() {
    VnCharacterLayers topology = new VnCharacterLayers();
    VnCharacter original = character("old.png");
    List<?> first = layers(topology, original, "hero");
    assertNotSame(first, layers(topology, character("new.png"), "hero"));
    assertNotSame(first, layers(topology, original, "other_slot"));
    topology.clear();
    assertNotSame(first, layers(topology, original, "hero"));
  }

  private static VnCharacter character(String body) {
    return VnCharacter.builder("hero").addLayer("body", body).addLayer("eyes", "eyes.png")
        .addExpression("neutral", body + "|eyes.png", List.of("body", "eyes")).build();
  }

  private static List<VnCharacterLayers.SpriteLayer> layers(VnCharacterLayers topology, VnCharacter character, String slot) {
    return topology.spriteLayers(character, "neutral", slot,
        VnSpriteImages.parseLayerPaths(character.getExpressionPath("neutral")));
  }
}
