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

/**
 * Works out which timeline entities move each layer of a character expression.
 *
 * <p>A timeline can address a layer under several names, for example with or without the name of the
 * expression, and it can move a layer directly or through a group. This class knows the names of each layer and
 * finds the entity that applies. Names and groups follow from the character's definition and are cached. The
 * entities are looked up on every call, because timelines create and change them while they run.
 */
final class VnCharacterLayers {
  /**
   * A layer of an expression with the names by which timelines can address it.
   *
   * @param path path of its picture
   * @param layerId id of the layer; made from the file name if the character doesn't define one
   * @param targetNames names of the layer itself, in the order in which they are tried
   * @param groupTargets groups that contain the layer, outermost first
   */
  record SpriteLayer(
      String path,
      String layerId,
      List<String> targetNames,
      List<GroupLayerTarget> groupTargets
  ) {
  }

  /**
   * A group of layers with the names by which timelines can address it.
   *
   * @param group definition of the group, which may have a pivot
   * @param targetNames names of the group, in the order in which they are tried
   */
  record GroupLayerTarget(
      VnCharacter.LayerGroup group,
      List<String> targetNames
  ) {
  }

  /**
   * A timeline entity that applies to a layer.
   *
   * @param proxy entity with the current values
   * @param group group that the entity moves, or {@code null} if it moves the layer itself
   * @param exact whether a timeline addresses this layer or group by name. {@code false} means that the entity
   *     belongs to a layer that this one replaces, see {@link #inferredReplacementProxies}.
   */
  record LayerTransformTarget(
      Entity2D proxy,
      VnCharacter.LayerGroup group,
      boolean exact
  ) {
  }

  // Character definitions and target spellings are immutable. Do not rebuild their alias/group
  // topology every animation frame; proxies and their transforms are still resolved live.
  private record LayerMetadataKey(VnCharacter character, String expression, String characterId) {}
  /** Names and layers that were worked out for one expression of a character. */
  private static final class LayerMetadata {
    final Map<String, List<String>> targetNames = new HashMap<>();
    final Map<List<String>, List<SpriteLayer>> expressions = new HashMap<>();
  }
  /** The most recently used expressions, with their names and layers. */
  private final Map<LayerMetadataKey, LayerMetadata> layerMetadataCache =
      new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<LayerMetadataKey, LayerMetadata> eldest) {
          return size() > 16;
        }
      };

  private VnCharacterSceneAccessor timelineAccessor;

  /** Sets where the entities that timelines move are looked up, or {@code null} for none. */
  void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    timelineAccessor = accessor;
  }

  /** Drops the cached names, for example after the characters of a project have changed. */
  void clear() {
    layerMetadataCache.clear();
  }

  /**
   * Lists the layers of an expression with their timeline names. Only information is collected here; the
   * pictures are not loaded, because they are only needed if the layers are drawn one by one.
   *
   * @param character definition of the character, or {@code null} if only the paths are known
   * @param expression name of the expression
   * @param characterId id by which timelines address the character
   * @param layerPaths paths of the pictures, from the lowest to the highest layer
   * @return the layers in the same order; the list can't be changed
   */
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
      layers.add(new SpriteLayer(path, layerId, targetNames, groupTargets));
    }
    List<SpriteLayer> result = List.copyOf(layers);
    metadata.expressions.put(List.copyOf(layerPaths), result);
    return result;
  }

  /**
   * Finds all timeline entities that apply to a layer: those of its groups and one for the layer itself. If no
   * timeline addresses the layer by name, the entity of the layer that it replaces is used.
   *
   * @param layer layer to look up; may be {@code null}
   * @param inferredReplacementProxies result of {@link #inferredReplacementProxies}; may be {@code null}
   * @return the entities in the order in which they are applied, with the outermost group first; empty for none
   */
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

  /**
   * Returns whether a timeline affects a layer in any way. This gives the same answer as checking
   * {@link #resolveLayerTransforms} for an empty list, without building it.
   */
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

  /**
   * Finds entities for layers that appeared in place of an animated one.
   *
   * <p>A timeline may move the layer of an open hand, for example, when the expression changes to a closed one.
   * The new layer has another name, so the timeline doesn't address it, but it should continue the movement.
   * The replaced layer is guessed from the names of the layers; if several fit equally well, none is used.
   *
   * @param character definition of the character
   * @param characterId id by which timelines address it
   * @param expression name of the expression that is shown
   * @param expressionLayers layers of this expression
   * @return the entities to use by id of the new layer; empty if nothing has to be guessed
   */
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

  /**
   * Returns the names by which a timeline can address a layer in any expression of the character. Results are
   * cached.
   *
   * @param layerId id of the layer, not {@code null}
   * @return the names in the order in which they are tried
   */
  List<String> timelineDeclaredLayerTargetNames(
      VnCharacter character,
      String characterId,
      String expression,
      String layerId
  ) {
    return layerMetadata(character, expression, characterId).targetNames.computeIfAbsent(layerId,
        ignored -> LayerTargetNaming.declaredLayerTargetNames(character, characterId, expression, layerId));
  }

  /** Returns the cached information about an expression, or starts a new entry for it. */
  private LayerMetadata layerMetadata(VnCharacter character, String expression, String characterId) {
    return layerMetadataCache.computeIfAbsent(new LayerMetadataKey(character, expression, characterId),
        ignored -> new LayerMetadata());
  }

  /** Returns the entity of the first name that a timeline uses, or {@code null} if it uses none of them. */
  private Entity2D firstProxy(List<String> targetNames) {
    if (timelineAccessor == null || targetNames == null || targetNames.isEmpty()) return null;
    for (String targetName : targetNames) {
      if (targetName == null || targetName.isBlank()) continue;
      Entity2D proxy = timelineAccessor.getProxy(targetName);
      if (proxy != null) return proxy;
    }
    return null;
  }

  /** Lists the groups that contain a layer, outermost first, with their timeline names. */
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

  /**
   * Returns the names by which a timeline can address a group of layers.
   *
   * @return the names in the order in which they are tried; empty if a part is missing
   */
  static List<String> timelineGroupTargetNames(String characterId, String expression, String groupId) {
    return LayerTargetNaming.groupTargetNames(characterId, expression, groupId);
  }

  /**
   * Makes an id for a layer that the character doesn't define, from the name of its file without folder and
   * extension.
   *
   * @param index position of the layer, used as {@code layer1} and so on if there is no usable file name
   */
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

  /** Replaces characters that can't be used in the name of a timeline target. */
  private String selectorSafeName(String raw) {
    return LayerTargetNaming.selectorSafeName(raw);
  }
}
