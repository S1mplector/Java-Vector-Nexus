package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnCharacterLayers.LayerTransformTarget;
import static com.jvn.fx.vn.VnCharacterLayers.SpriteLayer;
import static com.jvn.fx.vn.VnImages.isLoaded;
import static com.jvn.fx.vn.VnSpriteLayout.characterScale;
import static com.jvn.fx.vn.VnTimelineProxies.hasTimelinePosition;
import static com.jvn.fx.vn.VnTimelineProxies.timelineDrawX;
import static com.jvn.fx.vn.VnTimelineProxies.timelineDrawY;
import static com.jvn.fx.vn.VnTimelineProxies.timelineTransformOffsetX;
import static com.jvn.fx.vn.VnTimelineProxies.timelineTransformOffsetY;
import static com.jvn.fx.vn.VnTimelineProxies.transformOriginX;
import static com.jvn.fx.vn.VnTimelineProxies.transformOriginY;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.assets.CharacterImageEffect;
import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.RenderDiagnostics;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.LayeredCharacterResolver;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.fx.image.FxImageEffectCache;
import com.jvn.fx.scene2d.MissingAssetPlaceholder;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/** Draws the characters on screen, including expression changes, layer animation and eye focus. */
final class VnCharacterRenderer {
  record LayerDrawPlanEntry(String layerId, String path, double alpha) {}

  record Entry(
      CharacterPosition position,
      VnState.CharacterSlot slot,
      VnState.CharacterVisual visual,
      int order
  ) {
  }

  private final GraphicsContext gc;
  private final DrawCallStats drawCallStats;
  private final VnStageLighting lighting;
  final VnSpriteImages sprites;
  private final VnCharacterLayers layerTargets = new VnCharacterLayers();
  private final VnEyeFocus eyeFocus = new VnEyeFocus();
  private final FxImageEffectCache imageEffects = new FxImageEffectCache();
  private CharacterImageEffect characterEffect = CharacterImageEffect.NONE;
  // Reused each frame to reduce GC pressure.
  private final List<Entry> reusableCharacterEntries = new ArrayList<>();
  private VnCharacterSceneAccessor timelineAccessor;

  // Set for each frame by beginFrame.
  private long animationTime;
  private double characterHeightFactor;
  private double characterBaselineY;

  VnCharacterRenderer(GraphicsContext gc, DrawCallStats drawCallStats, VnImages images, VnStageLighting lighting) {
    this.gc = gc;
    this.drawCallStats = drawCallStats;
    this.lighting = lighting;
    this.sprites = new VnSpriteImages(images);
  }

  void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    timelineAccessor = accessor;
    layerTargets.setTimelineAccessor(accessor);
  }

  void setProjectRoot(File root) {
    eyeFocus.setProjectRoot(root);
  }

  void beginFrame(long animationTime, double characterHeightFactor, double characterBaselineY) {
    this.animationTime = animationTime;
    this.characterHeightFactor = characterHeightFactor;
    this.characterBaselineY = characterBaselineY;
    sprites.beginFrame();
  }

  void endFrame() {
    sprites.endFrame();
  }

  void clear() {
    imageEffects.clear();
    sprites.clear();
    layerTargets.clear();
  }

  void close() {
    imageEffects.close();
  }

  /** The characters on screen, from back to front. The list is reused by the next call. */
  List<Entry> ordered(VnState state) {
    Map<CharacterPosition, VnState.CharacterSlot> characters = state.getVisibleCharacters();

    reusableCharacterEntries.clear();
    for (Map.Entry<CharacterPosition, VnState.CharacterSlot> entry : characters.entrySet()) {
      reusableCharacterEntries.add(new Entry(
          entry.getKey(),
          entry.getValue(),
          state.getCharacterVisual(entry.getKey()),
          positionOrdinal(entry.getKey())));
    }
    int detachedOrder = 1_000;
    for (VnState.DetachedCharacterSlot detached : state.getDetachedCharacters().values()) {
      if (detached == null || detached.getSlot() == null) continue;
      CharacterPosition basePosition = detached.getBasePosition();
      reusableCharacterEntries.add(new Entry(
          basePosition,
          detached.getSlot(),
          detached.getVisual(),
          positionOrdinal(basePosition) + detachedOrder++));
    }
    reusableCharacterEntries.sort(
        Comparator
            .comparingInt((Entry e) ->
                e.slot() != null ? e.slot().getLayerOrder() : 0)
            .thenComparingInt(Entry::order)
    );
    return reusableCharacterEntries;
  }

  private static int positionOrdinal(CharacterPosition position) {
    if (position == null) return 0;
    return position.getOrdinal();
  }

  void render(
      Entry entry,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double width,
      double height) {
    if (entry == null) return;
    try {
      characterEffect = state == null || entry.slot() == null ? CharacterImageEffect.NONE
          : CharacterImageEffect.from(state.getVariables(), entry.slot().getCharacterId());
    } catch (IllegalArgumentException invalid) {
      characterEffect = CharacterImageEffect.NONE;
    }
    try { renderCharacterEntryWithEffect(entry, state, scenario, stage, width, height); }
    finally { characterEffect = CharacterImageEffect.NONE; }
  }

  private void renderCharacterEntryWithEffect(Entry entry, VnState state,
      VnScenario scenario, VnStagePreset stage, double width, double height) {
    CharacterPosition position = entry.position();
    VnState.CharacterSlot slot = entry.slot();
    if (slot == null) return;
    VnState.CharacterVisual visual = entry.visual();
    double alpha = visual != null ? visual.getAlpha() : 1.0;
    double offsetX = visual != null ? visual.getOffsetX() : 0.0;
    double offsetY = visual != null ? visual.getOffsetY() : 0.0;

    VnCharacter character = scenario.getCharacter(slot.getCharacterId());
    if (character != null) {
      String expression = slot.getExpression();
      String imagePath = character.getExpressionPath(expression);
      VnState.ExpressionTransition transition = state != null ? state.getExpressionTransition(slot) : null;
      if (transition != null && transition.appliesTo(expression)) {
        LayeredCharacterResolver.ExpressionLayerDiff layerDiff = transition.getLayerDiff();
        if (layerDiff != null) {
          renderLayeredExpressionCrossfade(layerDiff, transition, character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage, alpha);
          return;
        }
        String fromPath = character.getExpressionPath(transition.getFromExpression());
        String toPath = character.getExpressionPath(transition.getToExpression());
        if (fromPath != null && toPath != null) {
          preloadSpriteSource(fromPath);
          preloadSpriteSource(toPath);
          double progress = transition.getProgress();
          renderCharacterSpriteWithAlpha(
              fromPath, transition.getFromExpression(), character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage,
              alpha * (1.0 - progress));
          renderCharacterSpriteWithAlpha(
              toPath, transition.getToExpression(), character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage,
              alpha * progress);
          return;
        }
      }
      if (imagePath != null) {
        renderCharacterSpriteWithAlpha(imagePath, expression, character, position,
            width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage, alpha);
      }
    }
  }

  private void preloadSpriteSource(String imagePath) {
    if (imagePath == null || imagePath.isBlank()) return;
    List<String> layerPaths = sprites.layerPathsFor(imagePath);
    sprites.loadComposite(imagePath, layerPaths);
  }

  private void renderCharacterSpriteWithAlpha(
      String imagePath,
      String expression,
      VnCharacter character,
      CharacterPosition position,
      double width,
      double height,
      double offsetX,
      double offsetY,
      String characterId,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double alpha) {
    if (imagePath == null || alpha <= 0.001) return;
    gc.save();
    if (alpha < 0.999) gc.setGlobalAlpha(alpha);
    applyGroupTransforms(characterId, state);
    renderCharacterSprite(imagePath, expression, character, position, width, height, offsetX, offsetY,
        characterId, state, scenario, stage);
    gc.restore();
  }

  private void renderCharacterSprite(String imagePath, String expression, VnCharacter character, CharacterPosition position, double width, double height, double offsetX, double offsetY, String characterId, VnState state, VnScenario scenario, VnStagePreset stage) {
    List<String> layerPaths = sprites.layerPathsFor(imagePath);
    Image reference = sprites.loadComposite(imagePath, layerPaths);
    if (reference == null) {
      reportMissingCharacterLayers(character, characterId, expression, imagePath);
    }
    VnSpriteLayout spriteLayout = VnSpriteLayout.resolve(
        reference == null ? 0.0 : reference.getWidth(),
        reference == null ? 0.0 : reference.getHeight(),
        width,
        height,
        characterHeightFactor,
        characterBaselineY,
        characterScale(character));
    double spriteHeight = spriteLayout.height();
    double spriteWidth = spriteLayout.width();
    double defaultX = position.computeScreenX(width, spriteWidth) + offsetX;
    double defaultY = position.computeScreenY(height, spriteHeight, spriteLayout.baselineY()) + offsetY;

    if (timelineAccessor != null && characterId != null) {
      Entity2D proxy = timelineAccessor.getProxy(characterId);
      if (proxy != null && hasTimelinePosition(proxy)) {
        double px = timelineDrawX(proxy, defaultX);
        double py = timelineDrawY(proxy, defaultY);
        boolean hasEyeFocus = state != null && state.getEyeFocusRequest(characterId) != null && layerPaths.size() > 1;
        if (hasEyeFocus && reference != null && renderTimelineDrivenLayers(
            character, expression, characterId, layerPaths, px, py, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
          return;
        }
        if (reference != null) {
          drawCharacterImage(reference, imagePath, px, py, spriteWidth, spriteHeight, width, height, stage);
        } else {
          gc.setFill(Color.rgb(200, 200, 200, 0.4));
          gc.fillRoundRect(px, py, spriteWidth, spriteHeight, 20, 20);
        }
        return;
      }
      if (reference != null && renderTimelineDrivenLayers(
          character, expression, characterId, layerPaths, defaultX, defaultY, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
        return;
      }
    } else if (reference != null && renderTimelineDrivenLayers(
        character, expression, characterId, layerPaths, defaultX, defaultY, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
      return;
    }
    double resolvedX = timelineDisplacementFallbackX(defaultX, state, characterId, offsetX);
    double resolvedY = timelineDisplacementFallbackY(defaultY, state, characterId, offsetY);
    if (reference == null) {
      // Draw placeholder silhouette box
      gc.setFill(Color.rgb(200, 200, 200, 0.4));
      gc.fillRoundRect(resolvedX, resolvedY, spriteWidth, spriteHeight, 20, 20);
      gc.setStroke(Color.WHITE);
      gc.setLineWidth(2);
      gc.strokeRoundRect(resolvedX, resolvedY, spriteWidth, spriteHeight, 20, 20);
      return;
    }

    drawCharacterImageWithTimelineTransform(reference, imagePath, resolvedX, resolvedY, spriteWidth, spriteHeight, width, height, stage, state, characterId);
  }

  private void drawCharacterImageWithTimelineTransform(
      Image image,
      String imagePath,
      double x,
      double y,
      double width,
      double height,
      double canvasWidth,
      double canvasHeight,
      VnStagePreset stage,
      VnState state,
      String characterId) {
    VnState.TimelineTransform transform = state == null ? null : state.getTimelineTransform(characterId);
    if (transform == null || !hasRenderableTimelineTransform(transform)) {
      drawCharacterImage(image, imagePath, x, y, width, height, canvasWidth, canvasHeight, stage);
      return;
    }

    double originX = transform.hasPivotX() ? transform.getPivotX() : 0.5;
    double originY = transform.hasPivotY() ? transform.getPivotY() : 1.0;
    double scaleX = transform.hasScaleX() ? transform.getScaleX() : 1.0;
    double scaleY = transform.hasScaleY() ? transform.getScaleY() : 1.0;
    double rotation = transform.hasRotation() ? transform.getRotationDeg() : 0.0;
    double pivotX = x + originX * width;
    double pivotY = y + originY * height;

    gc.save();
    gc.translate(pivotX, pivotY);
    if (Math.abs(rotation) > 1e-6) gc.rotate(rotation);
    if (Math.abs(scaleX - 1.0) > 1e-6 || Math.abs(scaleY - 1.0) > 1e-6) gc.scale(scaleX, scaleY);
    gc.translate(-pivotX, -pivotY);
    drawCharacterImage(image, imagePath, x, y, width, height, canvasWidth, canvasHeight, stage);
    gc.restore();
  }

  private boolean hasRenderableTimelineTransform(VnState.TimelineTransform transform) {
    if (transform == null) return false;
    return (transform.hasScaleX() && Math.abs(transform.getScaleX() - 1.0) > 1e-6)
        || (transform.hasScaleY() && Math.abs(transform.getScaleY() - 1.0) > 1e-6)
        || (transform.hasRotation() && Math.abs(transform.getRotationDeg()) > 1e-6);
  }

  private double timelineDisplacementFallbackX(double defaultX, VnState state, String characterId, double visualOffsetX) {
    VnState.TimelineDisplacement displacement = state == null ? null : state.getTimelineDisplacement(characterId);
    if (displacement == null || !displacement.hasX() || Math.abs(visualOffsetX) > 1e-6) return defaultX;
    return defaultX + displacement.getX();
  }

  private double timelineDisplacementFallbackY(double defaultY, VnState state, String characterId, double visualOffsetY) {
    VnState.TimelineDisplacement displacement = state == null ? null : state.getTimelineDisplacement(characterId);
    if (displacement == null || !displacement.hasY() || Math.abs(visualOffsetY) > 1e-6) return defaultY;
    return defaultY + displacement.getY();
  }

  private void renderLayeredExpressionCrossfade(
      LayeredCharacterResolver.ExpressionLayerDiff layerDiff,
      VnState.ExpressionTransition transition,
      VnCharacter character,
      CharacterPosition position,
      double width,
      double height,
      double offsetX,
      double offsetY,
      String characterId,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double alpha) {
    String fromExpression = transition.getFromExpression();
    String toExpression = transition.getToExpression();
    Map<String, String> fromLayerPathsById = layerPathsById(character, fromExpression);
    Map<String, String> toLayerPathsById = layerPathsById(character, toExpression);
    List<String> toLayerOrder = character.getExpressionLayerIds(toExpression);

    String toImagePath = character.getExpressionPath(toExpression);
    List<String> toImageLayerPaths = sprites.layerPathsFor(toImagePath);
    Image reference = sprites.loadComposite(toImagePath, toImageLayerPaths);
    double spriteHeight = height * characterHeightFactor * characterScale(character);
    double spriteWidth = reference != null ? reference.getWidth() * (spriteHeight / reference.getHeight()) : spriteHeight * 0.5;
    double x = position.computeScreenX(width, spriteWidth) + offsetX;
    double y = position.computeScreenY(height, spriteHeight, characterBaselineY) + offsetY;

    List<LayerDrawPlanEntry> plan = buildLayerCrossfadePlan(
        layerDiff, toLayerOrder, fromLayerPathsById, toLayerPathsById, alpha, transition.getProgress());

    gc.save();
    applyGroupTransforms(characterId, state);
    for (LayerDrawPlanEntry planEntry : plan) {
      if (planEntry.alpha() <= 0.001) continue;
      Image layerImage = sprites.loadLayer(planEntry.path());
      if (layerImage == null) {
        String context = characterId + ":" + fromExpression + "->" + toExpression + ":" + planEntry.layerId();
        MissingAssetPlaceholder.report(gc, planEntry.path(), context, x, y, spriteWidth, spriteHeight);
        continue;
      }
      gc.save();
      if (planEntry.alpha() < 0.999) gc.setGlobalAlpha(planEntry.alpha());
      drawCharacterImage(layerImage, planEntry.path(), x, y, spriteWidth, spriteHeight, width, height, stage);
      gc.restore();
    }
    gc.restore();
  }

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

  private Map<String, String> layerPathsById(VnCharacter character, String expression) {
    List<String> layerIds = character.getExpressionLayerIds(expression);
    List<String> layerPaths = sprites.layerPathsFor(character.getExpressionPath(expression));
    Map<String, String> byId = new LinkedHashMap<>();
    for (int i = 0; i < layerIds.size(); i++) {
      String layerId = layerIds.get(i);
      String path = i < layerPaths.size() ? layerPaths.get(i) : character.getLayerPath(layerId);
      if (path != null) byId.put(layerId, path);
    }
    return byId;
  }

  boolean renderTimelineDrivenLayers(
      VnCharacter character,
      String expression,
      String characterId,
      List<String> layerPaths,
      double defaultX,
      double defaultY,
      double spriteWidth,
      double spriteHeight,
      double canvasWidth,
      double canvasHeight,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage
  ) {
    if (layerPaths == null || layerPaths.size() <= 1) return false;
    List<SpriteLayer> layers = layerTargets.spriteLayers(character, expression, characterId, layerPaths);
    Map<String, Entity2D> inferredReplacementProxies = layerTargets.inferredReplacementProxies(
        character, characterId, expression, layers);
    VnEyeFocus.Draw focus = eyeFocus.resolve(
        state, character, expression, characterId, layers,
        defaultX, defaultY, spriteWidth, spriteHeight,
        target -> characterFocusPoint(state, scenario, target, canvasWidth, canvasHeight));
    boolean hasLayerProxy = false;
    if (timelineAccessor != null) {
      for (SpriteLayer layer : layers) {
        if (layer != null && layerTargets.hasAnyLayerTransformProxy(layer, inferredReplacementProxies)) {
          hasLayerProxy = true;
          break;
        }
      }
    }
    if (!hasLayerProxy && !focus.active()) return false;

    for (SpriteLayer layer : layers) {
      if (layer == null) continue;
      Image layerImage = isLoaded(layer.image())
          ? layer.image()
          : sprites.loadLayer(layer.path());
      if (!isLoaded(layerImage)) {
        MissingAssetPlaceholder.report(gc, layer.path(), "layer:" + layer.layerId(), defaultX, defaultY, spriteWidth, spriteHeight);
        continue;
      }
      SpriteLayer drawLayer = new SpriteLayer(
          layer.path(), layer.layerId(), layer.targetNames(), layer.groupTargets(), layerImage);
      double nudgeX = 0.0;
      double nudgeY = 0.0;
      if (focus.active() && focus.isMappedLayer(layer.layerId())) {
        boolean selectedLayerPresent = expressionContainsLayer(layers, focus.selectedLayerId());
        boolean drawSelected = layer.layerId().equals(focus.selectedLayerId())
            || (!selectedLayerPresent && layer.layerId().equals(focus.replacementSlotLayerId()));
        if (!drawSelected) continue;
        Image selectedImage = sprites.loadLayer(focus.selectedPath());
        if (!isLoaded(selectedImage)) {
          MissingAssetPlaceholder.report(gc, focus.selectedPath(), "layer:" + focus.selectedLayerId(), defaultX, defaultY, spriteWidth, spriteHeight);
          continue;
        }
        drawLayer = new SpriteLayer(
            focus.selectedPath(),
            focus.selectedLayerId(),
            layerTargets.timelineDeclaredLayerTargetNames(character, characterId, expression, focus.selectedLayerId()),
            layer.groupTargets(),
            selectedImage);
        nudgeX = focus.nudgeX();
        nudgeY = focus.nudgeY();
      }
      List<LayerTransformTarget> transforms = layerTargets.resolveLayerTransforms(
          drawLayer, inferredReplacementProxies);
      if (transforms.stream().anyMatch(target -> target.exact() && target.proxy() != null && !target.proxy().isVisible())) {
        continue;
      }
      drawTimelineLayer(drawLayer, transforms, defaultX + nudgeX, defaultY + nudgeY,
          spriteWidth, spriteHeight, canvasWidth, canvasHeight, stage);
    }
    return true;
  }

  private static boolean expressionContainsLayer(List<SpriteLayer> layers, String layerId) {
    if (layers == null || layerId == null || layerId.isBlank()) return false;
    for (SpriteLayer layer : layers) {
      if (layer != null && layerId.equals(layer.layerId())) return true;
    }
    return false;
  }

  private void drawTimelineLayer(
      SpriteLayer layer,
      List<LayerTransformTarget> transforms,
      double x,
      double y,
      double width,
      double height,
      double canvasWidth,
      double canvasHeight,
      VnStagePreset stage
  ) {
    gc.save();
    double alpha = 1.0;
    if (transforms != null) {
      for (LayerTransformTarget target : transforms) {
        if (target != null && target.proxy() instanceof Sprite2D sprite) {
          alpha *= sprite.getAlpha();
        }
      }
    }
    if (alpha < 0.999) gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)));
    if (transforms != null) {
      for (LayerTransformTarget target : transforms) {
        applyLayerTransformTarget(target, x, y, width, height);
      }
    }
    drawCharacterImage(layer.image(), layer.path(), x, y, width, height, canvasWidth, canvasHeight, stage);
    gc.restore();
  }

  private void applyLayerTransformTarget(LayerTransformTarget target,
                                         double baseX,
                                         double baseY,
                                         double width,
                                         double height) {
    if (target == null || target.proxy() == null) return;
    Entity2D proxy = target.proxy();
    double dx = timelineTransformOffsetX(proxy, baseX);
    double dy = timelineTransformOffsetY(proxy, baseY);
    if (Math.abs(dx) > 1e-6 || Math.abs(dy) > 1e-6) {
      gc.translate(dx, dy);
    }

    double originX = transformOriginX(target);
    double originY = transformOriginY(target);
    double pivotX = baseX + originX * width;
    double pivotY = baseY + originY * height;
    gc.translate(pivotX, pivotY);
    if (proxy.getRotationDeg() != 0.0) gc.rotate(proxy.getRotationDeg());
    if (proxy.getScaleX() != 1.0 || proxy.getScaleY() != 1.0) gc.scale(proxy.getScaleX(), proxy.getScaleY());
    gc.translate(-pivotX, -pivotY);
  }

  private void applyGroupTransforms(String targetId, VnState state) {
    if (state == null || timelineAccessor == null) return;
    String parentId = state.getDynamicGroups().get(targetId);
    if (parentId == null) return;
    
    applyGroupTransforms(parentId, state);
    
    Entity2D proxy = timelineAccessor.getProxy(parentId);
    if (proxy != null) {
      double px = proxy.getX();
      double py = proxy.getY();
      gc.translate(px, py);
      if (proxy.getRotationDeg() != 0.0) gc.rotate(proxy.getRotationDeg());
      if (proxy.getScaleX() != 1.0 || proxy.getScaleY() != 1.0) gc.scale(proxy.getScaleX(), proxy.getScaleY());
    }
  }

  private double[] characterFocusPoint(VnState state, VnScenario scenario, String characterId, double canvasWidth, double canvasHeight) {
    if (state == null || scenario == null || characterId == null || characterId.isBlank()) return null;
    CharacterPosition position = state.getCharacterPosition(characterId);
    VnState.CharacterSlot slot = position == null ? null : state.getVisibleCharacters().get(position);
    VnState.CharacterVisual visual = position == null ? null : state.getCharacterVisual(position);
    VnState.DetachedCharacterSlot detached = null;
    if (slot == null) {
      detached = state.getDetachedCharacter(characterId);
      if (detached == null) return null;
      position = detached.getBasePosition();
      slot = detached.getSlot();
      visual = detached.getVisual();
    }
    if (slot == null) return null;
    VnCharacter character = scenario.getCharacter(slot.getCharacterId());
    if (character == null) return null;
    String imagePath = character.getExpressionPath(slot.getExpression());
    List<String> layerPaths = sprites.layerPathsFor(imagePath);
    Image reference = sprites.loadComposite(imagePath, layerPaths);
    VnSpriteLayout spriteLayout = VnSpriteLayout.resolve(
        reference == null ? 0.0 : reference.getWidth(),
        reference == null ? 0.0 : reference.getHeight(),
        canvasWidth,
        canvasHeight,
        characterHeightFactor,
        characterBaselineY,
        characterScale(character));
    double spriteHeight = spriteLayout.height();
    double spriteWidth = spriteLayout.width();
    double offsetX = visual != null ? visual.getOffsetX() : 0.0;
    double offsetY = visual != null ? visual.getOffsetY() : 0.0;
    VnState.TimelineDisplacement displacement = state.getTimelineDisplacement(characterId);
    if (displacement != null) {
      if (displacement.hasX() && Math.abs(offsetX) < 1e-6) offsetX += displacement.getX();
      if (displacement.hasY() && Math.abs(offsetY) < 1e-6) offsetY += displacement.getY();
    }
    double x = position.computeScreenX(canvasWidth, spriteWidth) + offsetX;
    double y = position.computeScreenY(canvasHeight, spriteHeight, spriteLayout.baselineY()) + offsetY;
    return new double[] {x + spriteWidth * 0.5, y + spriteHeight * 0.26};
  }

  /**
   * Warns once per missing character layer path so a blank/silhouette sprite is traceable
   * back to the offending character/expression/layer instead of failing silently.
   */
  static void reportMissingCharacterLayers(VnCharacter character, String characterId, String expression, String imagePath) {
    if (character == null) return;
    List<String> layerIds = character.getExpressionLayerIds(expression);
    if (layerIds.isEmpty()) {
      RenderDiagnostics.missingAsset(imagePath, characterId + ":" + expression);
      return;
    }
    List<String> layerPaths = VnSpriteImages.parseLayerPaths(character.getExpressionPath(expression));
    for (int i = 0; i < layerIds.size(); i++) {
      String layerId = layerIds.get(i);
      String path = i < layerPaths.size() ? layerPaths.get(i) : character.getLayerPath(layerId);
      RenderDiagnostics.missingAsset(path == null ? imagePath : path, characterId + ":" + expression + ":" + layerId);
    }
  }

  private void drawCharacterImage(Image source,
                                  String spriteTag,
                                  double x,
                                  double y,
                                  double drawWidth,
                                  double drawHeight,
                                  double canvasWidth,
                                  double canvasHeight,
                                  VnStagePreset stage) {
    if (source == null) return;
    Image rendered = imageEffects.frame(source, characterEffect.id(), characterEffect.parameters(), animationTime);
    drawCallStats.incrementCharacterLayer();
    Image lit = lighting.character(rendered, spriteTag, x, y, drawWidth, drawHeight, canvasWidth, canvasHeight, stage);
    gc.drawImage(lit, x, y, drawWidth, drawHeight);
  }
}
