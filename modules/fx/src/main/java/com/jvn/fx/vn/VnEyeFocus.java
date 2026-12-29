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

/**
 * Chooses the eye layer that makes a character look at a point or at another character.
 *
 * <p>A character can have up to nine eye layers, arranged like the keys of a keypad: 5 looks straight ahead, 6
 * to the right, 8 up, and so on. A {@link VnEyeFocusProfile} says which layer belongs to which direction and
 * where the eyes are. Profiles come from the project; if there is none for a character, it is guessed from the
 * names of the layers. In addition to choosing a layer, the eyes are moved by a few pixels in the direction of
 * the target.
 */
final class VnEyeFocus {
  /**
   * Which eyes to draw, and where.
   *
   * @param active whether the character is looking at something; if {@code false}, the other values are empty
   * @param selectedLayerId eye layer to show
   * @param selectedPath path of its picture
   * @param replacementSlotLayerId layer of the current expression in whose place the eyes are drawn, so that
   *     they are at the right depth
   * @param nudgeX distance in pixels to move the eyes to the right
   * @param nudgeY distance in pixels to move the eyes down
   * @param mappedLayerIds all eye layers of the character. The others must not be drawn, or the character has
   *     several pairs of eyes.
   */
  record Draw(
      boolean active,
      String selectedLayerId,
      String selectedPath,
      String replacementSlotLayerId,
      double nudgeX,
      double nudgeY,
      Set<String> mappedLayerIds
  ) {
    /** Returns the result for a character that isn't looking at anything. */
    static Draw inactive() {
      return new Draw(false, "", "", "", 0.0, 0.0, Set.of());
    }

    /** Returns whether a layer is one of the character's eye layers. */
    boolean isMappedLayer(String layerId) {
      return layerId != null && mappedLayerIds.contains(layerId);
    }
  }

  private File projectRoot;
  private Map<String, VnEyeFocusProfile> eyeFocusProfiles;

  /**
   * Sets the project whose profiles are used. They are loaded again when they are next needed.
   *
   * @param root project folder, or {@code null} for the assets of the running game
   */
  void setProjectRoot(File root) {
    projectRoot = root;
    eyeFocusProfiles = null;
  }

  /**
   * Works out which eyes a character shows.
   *
   * @param state current state, which holds the request to look at something
   * @param character definition of the character
   * @param expression expression that is shown
   * @param characterId id by which the state knows the character
   * @param layers layers of the expression
   * @param box place of the character in the scene
   * @param characterFocusPoint returns the point to look at for the id of another character, or {@code null} if
   *     that character isn't on screen
   * @return the eyes to draw. Inactive if nothing was requested, there is no profile, the target isn't on
   *     screen, or the expression has no eye layer that could be replaced.
   */
  Draw resolve(
      VnState state,
      VnCharacter character,
      String expression,
      String characterId,
      List<SpriteLayer> layers,
      VnSpriteBox box,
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

    double sourceX = box.x() + box.width() * profile.sourceX();
    double sourceY = box.y() + box.height() * profile.sourceY();
    double dx = (targetX - sourceX) / Math.max(1.0, box.width());
    double dy = (targetY - sourceY) / Math.max(1.0, box.height());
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

  /**
   * Finds the profile for an expression. The first one of these is used: that of the current expression, that
   * of the expression named in the request, that for {@code neutral}, or one guessed from the names of the
   * character's layers.
   *
   * @return the profile, or {@code null} if the character has no recognizable eye layers
   */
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

  /** Returns the profiles of the project or the running game. They are loaded on the first call. */
  private Map<String, VnEyeFocusProfile> eyeFocusProfiles() {
    if (eyeFocusProfiles != null) return eyeFocusProfiles;
    if (projectRoot != null) {
      eyeFocusProfiles = VnEyeFocusProfileStore.byKey(VnEyeFocusProfileStore.load(projectRoot));
    } else {
      eyeFocusProfiles = VnEyeFocusProfileStore.loadFromAssets(new AssetCatalog());
    }
    return eyeFocusProfiles;
  }

  /**
   * Finds the layer of the current expression that the chosen eyes replace: preferably the same layer, then the
   * eyes looking straight ahead, then any other eye layer.
   *
   * @return id of the layer, or an empty text if the expression has no eye layer, for example because the eyes
   *     are closed
   */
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
