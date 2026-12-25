package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnCharacterLayers.LayerTransformTarget;
import static com.jvn.fx.vn.VnCharacterLayers.SpriteLayer;
import static com.jvn.fx.vn.VnImages.isLoaded;
import static com.jvn.fx.vn.VnSpriteLayout.characterScale;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.assets.CharacterImageEffect;
import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.RenderDiagnostics;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnState;
import com.jvn.fx.image.FxImageEffectCache;
import com.jvn.fx.scene2d.MissingAssetPlaceholder;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/** Draws the characters on screen, including expression changes, layer animation and eye focus. */
final class VnCharacterRenderer {
  /** One frame of the scene. The framing values size and place characters whose pictures do not fill the screen. */
  record Frame(VnState state, VnScenario scenario, double width, double height,
               double characterHeightFactor, double characterBaselineY, long animationTime) {}

  /** A character on screen, before its expression is resolved. */
  record Entry(CharacterPosition position, VnState.CharacterSlot slot, VnState.CharacterVisual visual, int order) {
    int layerOrder() {
      return slot.getLayerOrder();
    }
  }

  /** A character with its place on screen. The offsets come from entrance and move animations. */
  private record Actor(VnCharacter character, String id, CharacterPosition position,
                       double offsetX, double offsetY, double alpha) {
    static Actor of(VnCharacter character, String id, CharacterPosition position, VnState.CharacterVisual visual) {
      return visual == null
          ? new Actor(character, id, position, 0.0, 0.0, 1.0)
          : new Actor(character, id, position, visual.getOffsetX(), visual.getOffsetY(), visual.getAlpha());
    }
  }

  /** The layers of an expression, when a timeline or eye focus needs them drawn one by one. */
  private record SeparateLayers(List<SpriteLayer> layers, Map<String, Entity2D> inferredProxies, VnEyeFocus.Draw focus) {}

  private static final Color PLACEHOLDER_COLOR = Color.rgb(200, 200, 200, 0.4);

  private final GraphicsContext gc;
  private final DrawCallStats drawCallStats;
  private final VnStageLighting lighting;
  final VnSpriteImages sprites;
  private final VnCharacterLayers layerTargets = new VnCharacterLayers();
  private final VnEyeFocus eyeFocus = new VnEyeFocus();
  private final FxImageEffectCache imageEffects = new FxImageEffectCache();
  // Reused each frame to reduce GC pressure.
  private final List<Entry> reusableCharacterEntries = new ArrayList<>();
  private VnCharacterSceneAccessor timelineAccessor;
  private Frame frame;
  /** The image effect of the character being drawn. */
  private CharacterImageEffect characterEffect = CharacterImageEffect.NONE;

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

  /** Starts a frame. The stage lighting must already have started the same frame. */
  void beginFrame(Frame frame) {
    this.frame = frame;
    sprites.beginFrame();
  }

  void endFrame() {
    sprites.endFrame();
    frame = null;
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
    reusableCharacterEntries.clear();
    state.getVisibleCharacters().forEach((position, slot) ->
        addEntry(position, slot, state.getCharacterVisual(position), 0));
    int detachedOrder = 1_000;
    for (VnState.DetachedCharacterSlot detached : state.getDetachedCharacters().values()) {
      addEntry(detached.getBasePosition(), detached.getSlot(), detached.getVisual(), detachedOrder++);
    }
    reusableCharacterEntries.sort(Comparator.comparingInt(Entry::layerOrder).thenComparingInt(Entry::order));
    return reusableCharacterEntries;
  }

  private void addEntry(CharacterPosition position, VnState.CharacterSlot slot, VnState.CharacterVisual visual, int order) {
    if (slot == null) return;
    int ordinal = position == null ? 0 : position.getOrdinal();
    reusableCharacterEntries.add(new Entry(position, slot, visual, ordinal + order));
  }

  void render(Entry entry) {
    VnState.CharacterSlot slot = entry.slot();
    VnCharacter character = frame.scenario().getCharacter(slot.getCharacterId());
    if (character == null) return;
    characterEffect = effectFor(slot.getCharacterId());
    Actor actor = Actor.of(character, slot.getCharacterId(), entry.position(), entry.visual());

    VnState.ExpressionTransition transition = frame.state().getExpressionTransition(slot);
    if (transition != null && transition.appliesTo(slot.getExpression())) {
      if (transition.getLayerDiff() != null) {
        renderLayerCrossfade(actor, transition);
        return;
      }
      String from = transition.getFromExpression();
      String to = transition.getToExpression();
      if (character.getExpressionPath(from) != null && character.getExpressionPath(to) != null) {
        // Load both now, so the new sprite does not cause a pause when it starts to appear.
        sprites.loadComposite(character.getExpressionPath(from));
        sprites.loadComposite(character.getExpressionPath(to));
        renderExpression(actor, from, actor.alpha() * (1.0 - transition.getProgress()));
        renderExpression(actor, to, actor.alpha() * transition.getProgress());
        return;
      }
    }
    renderExpression(actor, slot.getExpression(), actor.alpha());
  }

  private CharacterImageEffect effectFor(String characterId) {
    try {
      return CharacterImageEffect.from(frame.state().getVariables(), characterId);
    } catch (IllegalArgumentException invalid) {
      // reason: a mistyped effect setting must not hide the character
      return CharacterImageEffect.NONE;
    }
  }

  private void renderExpression(Actor actor, String expression, double alpha) {
    String imagePath = actor.character().getExpressionPath(expression);
    if (imagePath == null || alpha <= 0.001) return;
    gc.save();
    if (alpha < 0.999) gc.setGlobalAlpha(alpha);
    applyGroupTransforms(actor.id());
    renderSprite(actor, expression, imagePath);
    gc.restore();
  }

  private void renderSprite(Actor actor, String expression, String imagePath) {
    Image sprite = sprites.loadComposite(imagePath);
    if (sprite == null) reportMissingCharacterLayers(actor.character(), actor.id(), expression, imagePath);
    VnSpriteBox box = place(actor, sprite);

    VnSpriteBox moved = movedByTimeline(actor.id(), box);
    if (moved != null) {
      if (sprite == null) {
        fillPlaceholder(moved);
      } else if (frame.state().getEyeFocusRequest(actor.id()) == null
          || !renderLayers(actor.character(), actor.id(), expression, moved)) {
        drawCharacterImage(sprite, imagePath, moved);
      }
      return;
    }

    if (sprite == null) {
      VnSpriteBox displaced = displaced(actor, box);
      fillPlaceholder(displaced);
      gc.setStroke(Color.WHITE);
      gc.setLineWidth(2);
      gc.strokeRoundRect(displaced.x(), displaced.y(), displaced.width(), displaced.height(), 20, 20);
    } else if (!renderLayers(actor.character(), actor.id(), expression, box)) {
      VnSpriteBox displaced = displaced(actor, box);
      gc.save();
      applyTimelineTransform(actor.id(), displaced);
      drawCharacterImage(sprite, imagePath, displaced);
      gc.restore();
    }
  }

  /** Where a running timeline puts the character, or null when none moves it. */
  private VnSpriteBox movedByTimeline(String characterId, VnSpriteBox box) {
    Entity2D proxy = timelineAccessor == null ? null : timelineAccessor.getProxy(characterId);
    if (!VnTimelineProxies.hasTimelinePosition(proxy)) return null;
    return box.at(VnTimelineProxies.timelineDrawX(proxy, box.x()), VnTimelineProxies.timelineDrawY(proxy, box.y()));
  }

  private void fillPlaceholder(VnSpriteBox box) {
    gc.setFill(PLACEHOLDER_COLOR);
    gc.fillRoundRect(box.x(), box.y(), box.width(), box.height(), 20, 20);
  }

  private VnSpriteBox place(Actor actor, Image sprite) {
    VnSpriteLayout layout = VnSpriteLayout.resolve(
        sprite == null ? 0.0 : sprite.getWidth(),
        sprite == null ? 0.0 : sprite.getHeight(),
        frame.width(),
        frame.height(),
        frame.characterHeightFactor(),
        frame.characterBaselineY(),
        characterScale(actor.character()));
    return new VnSpriteBox(
        actor.position().computeScreenX(frame.width(), layout.width()) + actor.offsetX(),
        actor.position().computeScreenY(frame.height(), layout.height(), layout.baselineY()) + actor.offsetY(),
        layout.width(),
        layout.height());
  }

  /** Moves the box by the character's recorded timeline displacement, unless an animation already moves it. */
  private VnSpriteBox displaced(Actor actor, VnSpriteBox box) {
    VnState.TimelineDisplacement displacement = frame.state().getTimelineDisplacement(actor.id());
    if (displacement == null) return box;
    boolean moveX = displacement.hasX() && Math.abs(actor.offsetX()) <= 1e-6;
    boolean moveY = displacement.hasY() && Math.abs(actor.offsetY()) <= 1e-6;
    return box.at(
        moveX ? box.x() + displacement.getX() : box.x(),
        moveY ? box.y() + displacement.getY() : box.y());
  }

  /** Applies the scale and rotation that a finished timeline left on the character. */
  private void applyTimelineTransform(String characterId, VnSpriteBox box) {
    VnState.TimelineTransform transform = frame.state().getTimelineTransform(characterId);
    double scaleX = transform != null && transform.hasScaleX() ? transform.getScaleX() : 1.0;
    double scaleY = transform != null && transform.hasScaleY() ? transform.getScaleY() : 1.0;
    double rotation = transform != null && transform.hasRotation() ? transform.getRotationDeg() : 0.0;
    if (Math.abs(rotation) <= 1e-6 && Math.abs(scaleX - 1.0) <= 1e-6 && Math.abs(scaleY - 1.0) <= 1e-6) {
      return;
    }
    double originX = transform.hasPivotX() ? transform.getPivotX() : 0.5;
    double originY = transform.hasPivotY() ? transform.getPivotY() : 1.0;
    transformAround(box, originX, originY, rotation, scaleX, scaleY);
  }

  /** Rotates and scales what is drawn next around a point given as a fraction of the box. */
  private void transformAround(
      VnSpriteBox box, double originX, double originY, double rotationDeg, double scaleX, double scaleY) {
    double pivotX = box.x() + originX * box.width();
    double pivotY = box.y() + originY * box.height();
    gc.translate(pivotX, pivotY);
    rotateAndScale(rotationDeg, scaleX, scaleY);
    gc.translate(-pivotX, -pivotY);
  }

  private void rotateAndScale(double rotationDeg, double scaleX, double scaleY) {
    if (rotationDeg != 0.0) gc.rotate(rotationDeg);
    if (scaleX != 1.0 || scaleY != 1.0) gc.scale(scaleX, scaleY);
  }

  private void renderLayerCrossfade(Actor actor, VnState.ExpressionTransition transition) {
    VnCharacter character = actor.character();
    String from = transition.getFromExpression();
    String to = transition.getToExpression();
    Image sprite = sprites.loadComposite(character.getExpressionPath(to));
    VnSpriteBox box = place(actor, sprite);

    // Follow the same rules as renderSprite, so the character does not jump when the fade starts or ends.
    VnSpriteBox moved = movedByTimeline(actor.id(), box);
    if (moved != null) box = moved;
    boolean wholeSprite = moved != null && frame.state().getEyeFocusRequest(actor.id()) == null;
    SeparateLayers fromLayers = wholeSprite ? null : separateLayers(character, actor.id(), from, box);
    SeparateLayers toLayers = wholeSprite ? null : separateLayers(character, actor.id(), to, box);

    gc.save();
    applyGroupTransforms(actor.id());
    if (moved == null && fromLayers == null && toLayers == null) {
      box = displaced(actor, box);
      applyTimelineTransform(actor.id(), box);
    }
    for (VnLayerCrossfade.LayerDrawPlanEntry layer : VnLayerCrossfade.buildLayerCrossfadePlan(
        transition.getLayerDiff(), character.getExpressionLayerIds(from), character.getExpressionLayerIds(to),
        layerPathsById(character, from), layerPathsById(character, to), actor.alpha(), transition.getProgress())) {
      if (layer.alpha() <= 0.001) continue;
      Image image = sprites.loadLayer(layer.path());
      if (image == null) {
        reportMissing(layer.path(), actor.id() + ":" + from + "->" + to + ":" + layer.layerId(), box);
        continue;
      }
      List<LayerTransformTarget> transforms = layerTransforms(layer.layerId(), toLayers, fromLayers);
      if (!isHidden(transforms)) drawLayer(image, layer.path(), transforms, box, layer.alpha());
    }
    gc.restore();
  }

  /** The timeline transforms of a layer, from the first of the expressions that has it. */
  private List<LayerTransformTarget> layerTransforms(String layerId, SeparateLayers... expressions) {
    for (SeparateLayers expression : expressions) {
      if (expression == null) continue;
      for (SpriteLayer layer : expression.layers()) {
        if (layer.layerId().equals(layerId)) {
          return layerTargets.resolveLayerTransforms(layer, expression.inferredProxies());
        }
      }
    }
    return List.of();
  }

  private static boolean isHidden(List<LayerTransformTarget> transforms) {
    return transforms.stream().anyMatch(target -> target.exact() && !target.proxy().isVisible());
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

  /** The expression's layers when a timeline moves any of them or the character is looking at something, else null. */
  private SeparateLayers separateLayers(
      VnCharacter character, String characterId, String expression, VnSpriteBox box) {
    List<String> layerPaths = sprites.layerPathsFor(character.getExpressionPath(expression));
    if (layerPaths.size() <= 1) return null;
    List<SpriteLayer> layers = layerTargets.spriteLayers(character, expression, characterId, layerPaths);
    Map<String, Entity2D> inferredProxies = layerTargets.inferredReplacementProxies(
        character, characterId, expression, layers);
    VnEyeFocus.Draw focus = eyeFocus.resolve(
        frame.state(), character, expression, characterId, layers, box, this::characterFocusPoint);
    boolean separate = focus.active()
        || layers.stream().anyMatch(layer -> layerTargets.hasAnyLayerTransformProxy(layer, inferredProxies));
    return separate ? new SeparateLayers(layers, inferredProxies, focus) : null;
  }

  /**
   * Draws the layers one by one when a timeline moves any of them or the character is looking at something.
   *
   * @return false when neither applies, so the caller can draw the finished sprite instead
   */
  boolean renderLayers(VnCharacter character, String characterId, String expression, VnSpriteBox box) {
    SeparateLayers separate = separateLayers(character, characterId, expression, box);
    if (separate == null) return false;
    VnEyeFocus.Draw focus = separate.focus();

    for (SpriteLayer layer : separate.layers()) {
      Image image = loadLayerOrReport(layer, box);
      if (image == null) continue;
      VnSpriteBox layerBox = box;
      if (focus.isMappedLayer(layer.layerId())) {
        // Only one of the character's eye layers is drawn, in the place of the one the expression uses.
        if (!layer.layerId().equals(focus.replacementSlotLayerId())) continue;
        layer = new SpriteLayer(focus.selectedPath(), focus.selectedLayerId(),
            layerTargets.timelineDeclaredLayerTargetNames(character, characterId, expression, focus.selectedLayerId()),
            layer.groupTargets());
        image = loadLayerOrReport(layer, box);
        if (image == null) continue;
        layerBox = box.at(box.x() + focus.nudgeX(), box.y() + focus.nudgeY());
      }
      List<LayerTransformTarget> transforms = layerTargets.resolveLayerTransforms(layer, separate.inferredProxies());
      if (!isHidden(transforms)) drawLayer(image, layer.path(), transforms, layerBox, 1.0);
    }
    return true;
  }

  private Image loadLayerOrReport(SpriteLayer layer, VnSpriteBox box) {
    Image image = sprites.loadLayer(layer.path());
    if (isLoaded(image)) return image;
    reportMissing(layer.path(), "layer:" + layer.layerId(), box);
    return null;
  }

  private void drawLayer(
      Image image, String path, List<LayerTransformTarget> transforms, VnSpriteBox box, double alpha) {
    gc.save();
    for (LayerTransformTarget target : transforms) {
      if (target.proxy() instanceof Sprite2D sprite) alpha *= sprite.getAlpha();
    }
    if (alpha < 0.999) gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)));
    for (LayerTransformTarget target : transforms) applyLayerTransform(target, box);
    drawCharacterImage(image, path, box);
    gc.restore();
  }

  private void applyLayerTransform(LayerTransformTarget target, VnSpriteBox box) {
    Entity2D proxy = target.proxy();
    gc.translate(
        VnTimelineProxies.timelineTransformOffsetX(proxy, box.x()),
        VnTimelineProxies.timelineTransformOffsetY(proxy, box.y()));
    transformAround(box, VnTimelineProxies.transformOriginX(target), VnTimelineProxies.transformOriginY(target),
        proxy.getRotationDeg(), proxy.getScaleX(), proxy.getScaleY());
  }

  /** Applies the timeline groups that contain this character or group, outermost first. */
  private void applyGroupTransforms(String targetId) {
    if (timelineAccessor == null) return;
    String parentId = frame.state().getDynamicGroups().get(targetId);
    if (parentId == null) return;
    applyGroupTransforms(parentId);

    Entity2D proxy = timelineAccessor.getProxy(parentId);
    if (proxy == null) return;
    gc.translate(proxy.getX(), proxy.getY());
    rotateAndScale(proxy.getRotationDeg(), proxy.getScaleX(), proxy.getScaleY());
  }

  /** The point others look at when they look at this character, or null when the character is not on screen. */
  private double[] characterFocusPoint(String characterId) {
    VnState state = frame.state();
    CharacterPosition position = state.getCharacterPosition(characterId);
    VnState.CharacterSlot slot = position == null ? null : state.getVisibleCharacters().get(position);
    VnState.CharacterVisual visual = position == null ? null : state.getCharacterVisual(position);
    if (slot == null) {
      VnState.DetachedCharacterSlot detached = state.getDetachedCharacter(characterId);
      if (detached == null || detached.getSlot() == null) return null;
      position = detached.getBasePosition();
      slot = detached.getSlot();
      visual = detached.getVisual();
    }
    VnCharacter character = frame.scenario().getCharacter(slot.getCharacterId());
    if (character == null) return null;
    Actor actor = Actor.of(character, characterId, position, visual);
    VnSpriteBox box = displaced(actor, place(actor, sprites.loadComposite(character.getExpressionPath(slot.getExpression()))));
    return new double[] {box.x() + box.width() * 0.5, box.y() + box.height() * 0.26};
  }

  private void drawCharacterImage(Image image, String path, VnSpriteBox box) {
    Image rendered = imageEffects.frame(
        image, characterEffect.id(), characterEffect.parameters(), frame.animationTime());
    drawCallStats.incrementCharacterLayer();
    gc.drawImage(lighting.character(rendered, path, box), box.x(), box.y(), box.width(), box.height());
  }

  private void reportMissing(String path, String context, VnSpriteBox box) {
    MissingAssetPlaceholder.report(gc, path, context, box.x(), box.y(), box.width(), box.height());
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
}
