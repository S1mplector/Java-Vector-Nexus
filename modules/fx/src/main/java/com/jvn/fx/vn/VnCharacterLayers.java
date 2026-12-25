package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.vn.LayerTargetNaming;
import com.jvn.core.vn.LayeredCharacterResolver;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;

import javafx.scene.image.Image;

/** Works out which timeline entities move each layer of a character expression. */
final class VnCharacterLayers {
  record SpriteLayer(
      String path,
      String layerId,
      List<String> targetNames,
      List<GroupLayerTarget> groupTargets,
      Image image
  ) {
  }

  record GroupLayerTarget(
      VnCharacter.LayerGroup group,
      List<String> targetNames
  ) {
  }

  record LayerTransformTarget(
      Entity2D proxy,
      VnCharacter.LayerGroup group,
      boolean exact
  ) {
  }

  // Character definitions and target spellings are immutable. Do not rebuild their alias/group
  // topology every animation frame; proxies and their transforms are still resolved live.
  private record LayerMetadataKey(VnCharacter character, String expression, String characterId) {}
  private static final class LayerMetadata {
    final Map<String, List<String>> targetNames = new HashMap<>();
    final Map<List<String>, List<SpriteLayer>> expressions = new HashMap<>();
  }
  private final Map<LayerMetadataKey, LayerMetadata> layerMetadataCache =
      new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<LayerMetadataKey, LayerMetadata> eldest) {
          return size() > 16;
        }
      };

  private VnCharacterSceneAccessor timelineAccessor;

  void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    timelineAccessor = accessor;
  }

  void clear() {
    layerMetadataCache.clear();
  }

  List<SpriteLayer> spriteLayers(VnCharacter character, String expression, String characterId, List<String> layerPaths) {
    LayerMetadata metadata = layerMetadata(character, expression, characterId);
    List<SpriteLayer> cached = metadata.expressions.get(layerPaths);
    if (cached != null) return cached;
    List<SpriteLayer> layers = new ArrayList<>();
    List<String> layerIds = character != null ? character.getExpressionLayerIds(expression) : List.of();
    for (int i = 0; i < layerPaths.size(); i++) {
      String path = layerPaths.get(i);
      String layerId = i < layerIds.size() ? layerIds.get(i) : "";
      if (layerId == null || layerId.isBlank()) layerId = fallbackLayerId(path, i);
      List<String> targetNames = timelineDeclaredLayerTargetNames(character, characterId, expression, layerId);
      List<GroupLayerTarget> groupTargets = timelineGroupTargets(character, characterId, expression, layerId);
      // Layer rasters are only needed when an active timeline or eye-focus request requires
      // independent drawing. Loading them here made every static composite reload all of its
      // full-canvas sources on every frame, even though the composite itself was cached.
      layers.add(new SpriteLayer(path, layerId, targetNames, groupTargets, null));
    }
    List<SpriteLayer> result = List.copyOf(layers);
    metadata.expressions.put(List.copyOf(layerPaths), result);
    return result;
  }

  List<LayerTransformTarget> resolveLayerTransforms(
      SpriteLayer layer,
      Map<String, Entity2D> inferredReplacementProxies
  ) {
    if (timelineAccessor == null || layer == null) return List.of();
    List<LayerTransformTarget> transforms = new ArrayList<>();
    if (layer.groupTargets() != null) {
      for (GroupLayerTarget groupTarget : layer.groupTargets()) {
        if (groupTarget == null) continue;
        Entity2D proxy = firstProxy(groupTarget.targetNames());
        if (proxy != null) transforms.add(new LayerTransformTarget(proxy, groupTarget.group(), true));
      }
    }

    Entity2D exact = firstProxy(layer.targetNames());
    if (exact != null) {
      transforms.add(new LayerTransformTarget(exact, null, true));
      return List.copyOf(transforms);
    }

    Entity2D inferred = inferredReplacementProxies == null ? null : inferredReplacementProxies.get(layer.layerId());
    if (inferred != null) {
      transforms.add(new LayerTransformTarget(inferred, null, false));
      return List.copyOf(transforms);
    }

    return List.copyOf(transforms);
  }

  boolean hasAnyLayerTransformProxy(
      SpriteLayer layer,
      Map<String, Entity2D> inferredReplacementProxies
  ) {
    if (timelineAccessor == null || layer == null) return false;
    if (firstProxy(layer.targetNames()) != null) return true;
    if (layer.groupTargets() != null) {
      for (GroupLayerTarget groupTarget : layer.groupTargets()) {
        if (groupTarget != null && firstProxy(groupTarget.targetNames()) != null) return true;
      }
    }
    return inferredReplacementProxies != null && inferredReplacementProxies.containsKey(layer.layerId());
  }

  Map<String, Entity2D> inferredReplacementProxies(
      VnCharacter character,
      String characterId,
      String expression,
      List<SpriteLayer> expressionLayers
  ) {
    if (timelineAccessor == null || character == null || expressionLayers == null || expressionLayers.isEmpty()) {
      return Map.of();
    }
    Set<String> activeLayerIds = new LinkedHashSet<>();
    for (SpriteLayer layer : expressionLayers) {
      if (layer != null && layer.layerId() != null && !layer.layerId().isBlank()) {
        activeLayerIds.add(layer.layerId());
      }
    }
    Map<String, Entity2D> animatedLayers = new LinkedHashMap<>();
    for (String declaredLayerId : character.getLayerIds()) {
      if (declaredLayerId == null || declaredLayerId.isBlank() || activeLayerIds.contains(declaredLayerId)) continue;
      Entity2D proxy = firstProxy(timelineDeclaredLayerTargetNames(
          character, characterId, expression, declaredLayerId));
      if (proxy != null) animatedLayers.put(declaredLayerId, proxy);
    }
    if (animatedLayers.isEmpty()) return Map.of();

    Map<String, Entity2D> inferred = new LinkedHashMap<>();
    for (SpriteLayer layer : expressionLayers) {
      if (layer == null || layer.layerId() == null || layer.layerId().isBlank()
          || firstProxy(layer.targetNames()) != null) {
        continue;
      }
      String inferredLayerId = LayeredCharacterResolver.inferReplacementLayerId(
          layer.layerId(), animatedLayers.keySet());
      if (inferredLayerId != null) {
        Entity2D proxy = animatedLayers.get(inferredLayerId);
        if (proxy != null) inferred.put(layer.layerId(), proxy);
      }
    }
    return inferred.isEmpty() ? Map.of() : Map.copyOf(inferred);
  }

  List<String> timelineDeclaredLayerTargetNames(
      VnCharacter character,
      String characterId,
      String expression,
      String layerId
  ) {
    return layerMetadata(character, expression, characterId).targetNames.computeIfAbsent(layerId,
        ignored -> LayerTargetNaming.declaredLayerTargetNames(character, characterId, expression, layerId));
  }

  private LayerMetadata layerMetadata(VnCharacter character, String expression, String characterId) {
    return layerMetadataCache.computeIfAbsent(new LayerMetadataKey(character, expression, characterId),
        ignored -> new LayerMetadata());
  }

  private Entity2D firstProxy(List<String> targetNames) {
    if (timelineAccessor == null || targetNames == null || targetNames.isEmpty()) return null;
    for (String targetName : targetNames) {
      if (targetName == null || targetName.isBlank()) continue;
      Entity2D proxy = timelineAccessor.getProxy(targetName);
      if (proxy != null) return proxy;
    }
    return null;
  }

  private List<GroupLayerTarget> timelineGroupTargets(
      VnCharacter character,
      String characterId,
      String expression,
      String layerId
  ) {
    if (character == null || layerId == null || layerId.isBlank()) return List.of();
    List<VnCharacter.LayerGroup> chain = character.getLayerGroupChainForLayer(layerId);
    if (chain.isEmpty()) return List.of();
    List<GroupLayerTarget> targets = new ArrayList<>();
    for (VnCharacter.LayerGroup group : chain) {
      if (group == null || group.id().isBlank()) continue;
      List<String> names = timelineGroupTargetNames(characterId, expression, group.id());
      if (!names.isEmpty()) targets.add(new GroupLayerTarget(group, names));
    }
    return List.copyOf(targets);
  }

  static List<String> timelineGroupTargetNames(String characterId, String expression, String groupId) {
    return LayerTargetNaming.groupTargetNames(characterId, expression, groupId);
  }

  private String fallbackLayerId(String path, int index) {
    if (path == null || path.isBlank()) return "layer" + (index + 1);
    String normalized = path.replace('\\', '/');
    int slash = normalized.lastIndexOf('/');
    String name = slash >= 0 ? normalized.substring(slash + 1) : normalized;
    int dot = name.lastIndexOf('.');
    if (dot > 0) name = name.substring(0, dot);
    String safe = selectorSafeName(name);
    return safe.isBlank() ? "layer" + (index + 1) : safe;
  }

  private String selectorSafeName(String raw) {
    return LayerTargetNaming.selectorSafeName(raw);
  }
}
