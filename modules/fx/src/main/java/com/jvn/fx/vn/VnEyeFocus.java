package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnCharacterLayers.SpriteLayer;

import java.io.File;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.vn.EyeFocusResolver;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnEyeFocusProfile;
import com.jvn.core.vn.VnEyeFocusProfileStore;
import com.jvn.core.vn.VnState;

/** Chooses the eye layer that makes a character look at a point or at another character. */
final class VnEyeFocus {
  record Draw(
      boolean active,
      String selectedLayerId,
      String selectedPath,
      String replacementSlotLayerId,
      double nudgeX,
      double nudgeY,
      Set<String> mappedLayerIds
  ) {
    static Draw inactive() {
      return new Draw(false, "", "", "", 0.0, 0.0, Set.of());
    }

    boolean isMappedLayer(String layerId) {
      return layerId != null && mappedLayerIds.contains(layerId);
    }
  }

  private File projectRoot;
  private Map<String, VnEyeFocusProfile> eyeFocusProfiles;

  void setProjectRoot(File root) {
    projectRoot = root;
    eyeFocusProfiles = null;
  }

  Draw resolve(
      VnState state,
      VnCharacter character,
      String expression,
      String characterId,
      List<SpriteLayer> layers,
      double defaultX,
      double defaultY,
      double spriteWidth,
      double spriteHeight,
      Function<String, double[]> characterFocusPoint
  ) {
    if (state == null || character == null || characterId == null || layers == null || layers.isEmpty()) {
      return Draw.inactive();
    }
    VnState.EyeFocusRequest request = state.getEyeFocusRequest(characterId);
    if (request == null) return Draw.inactive();

    VnEyeFocusProfile profile = resolveEyeFocusProfile(character, expression, request.expression());
    if (profile == null || profile.layerIds().isEmpty()) return Draw.inactive();

    double targetX;
    double targetY;
    if (request.hasPointTarget()) {
      targetX = request.targetX();
      targetY = request.targetY();
    } else if (request.hasCharacterTarget()) {
      double[] point = characterFocusPoint.apply(request.targetCharacterId());
      if (point == null) return Draw.inactive();
      targetX = point[0];
      targetY = point[1];
    } else {
      return Draw.inactive();
    }

    double sourceX = defaultX + spriteWidth * profile.sourceX();
    double sourceY = defaultY + spriteHeight * profile.sourceY();
    double dx = (targetX - sourceX) / Math.max(1.0, spriteWidth);
    double dy = (targetY - sourceY) / Math.max(1.0, spriteHeight);
    EyeFocusResolver.Result resolved = EyeFocusResolver.resolve(
        0.0,
        0.0,
        dx,
        dy,
        request.deadZone(),
        profile.maxNudgePx(),
        request.strength());

    String selectedLayerId = profile.layerIdFor(resolved.keypadIndex());
    if (selectedLayerId == null || selectedLayerId.isBlank()) {
      selectedLayerId = profile.layerIdFor(5);
    }
    if (selectedLayerId == null || selectedLayerId.isBlank()) return Draw.inactive();

    String selectedPath = character.getLayerPath(selectedLayerId);
    if (selectedPath == null || selectedPath.isBlank()) {
      for (SpriteLayer layer : layers) {
        if (layer != null && selectedLayerId.equals(layer.layerId())) {
          selectedPath = layer.path();
          break;
        }
      }
    }
    if (selectedPath == null || selectedPath.isBlank()) return Draw.inactive();

    Set<String> mapped = new LinkedHashSet<>();
    for (String layerId : profile.layerIds().values()) {
      if (layerId != null && !layerId.isBlank()) mapped.add(layerId);
    }
    String replacementSlot = replacementSlotLayerId(profile, layers, mapped, selectedLayerId);
    if (replacementSlot.isBlank()) return Draw.inactive();
    return new Draw(
        true,
        selectedLayerId,
        selectedPath,
        replacementSlot,
        resolved.nudgeX(),
        resolved.nudgeY(),
        Set.copyOf(mapped));
  }

  private VnEyeFocusProfile resolveEyeFocusProfile(VnCharacter character, String expression, String requestedExpression) {
    if (character == null) return null;
    Map<String, VnEyeFocusProfile> profiles = eyeFocusProfiles();
    String currentExpression = expression == null || expression.isBlank() ? "neutral" : expression;
    VnEyeFocusProfile profile = profiles.get(VnEyeFocusProfile.key(character.getId(), currentExpression));
    if (profile != null) return profile;
    if (requestedExpression != null && !requestedExpression.isBlank()) {
      profile = profiles.get(VnEyeFocusProfile.key(character.getId(), requestedExpression));
      if (profile != null) return profile;
    }
    profile = profiles.get(VnEyeFocusProfile.key(character.getId(), "neutral"));
    if (profile != null) return profile;
    return VnEyeFocusProfile.autoDetect(character, currentExpression).orElse(null);
  }

  private Map<String, VnEyeFocusProfile> eyeFocusProfiles() {
    if (eyeFocusProfiles != null) return eyeFocusProfiles;
    if (projectRoot != null) {
      eyeFocusProfiles = VnEyeFocusProfileStore.byKey(VnEyeFocusProfileStore.load(projectRoot));
    } else {
      eyeFocusProfiles = VnEyeFocusProfileStore.loadFromAssets(new AssetCatalog());
    }
    return eyeFocusProfiles;
  }

  private String replacementSlotLayerId(
      VnEyeFocusProfile profile,
      List<SpriteLayer> layers,
      Set<String> mapped,
      String selectedLayerId
  ) {
    for (SpriteLayer layer : layers) {
      if (layer != null && selectedLayerId.equals(layer.layerId())) {
        return selectedLayerId;
      }
    }
    String neutral = profile.layerIdFor(5);
    if (neutral != null && !neutral.isBlank()) {
      for (SpriteLayer layer : layers) {
        if (layer != null && neutral.equals(layer.layerId())) {
          return neutral;
        }
      }
    }
    for (SpriteLayer layer : layers) {
      if (layer != null && mapped.contains(layer.layerId())) {
        return layer.layerId();
      }
    }
    return "";
  }
}
