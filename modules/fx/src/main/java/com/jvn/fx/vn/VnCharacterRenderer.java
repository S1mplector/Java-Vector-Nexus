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
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;

import org.jspecify.annotations.Nullable;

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
import com.jvn.core.vn.VnTimelineEffects;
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

  /**
   * A character on screen, before its expression is resolved.
   *
   * @param depth where the character is drawn among the others, higher in front
   * @param layerDepth null for the whole character. If a timeline moved some of its layers to another depth, the
   *     character has an entry for each depth, and this is the distance of the entry's layers from the character.
   */
  record Entry(CharacterPosition position, VnState.CharacterSlot slot, VnState.CharacterVisual visual, int order,
               double depth, @Nullable Double layerDepth) {
    private Entry atLayerDepth(double offset) {
      return new Entry(position, slot, visual, order, depth + offset, offset);
    }
  }

  /** A character with its place on screen. The visual holds its entrance and move animations. */
  private record Actor(VnCharacter character, String id, CharacterPosition position,
                       VnState.CharacterVisual visual, double alpha) {
    Actor fadedBy(double opacity) {
      return new Actor(character, id, position, visual, alpha * opacity);
    }

    static Actor of(VnCharacter character, String id, CharacterPosition position, VnState.CharacterVisual visual) {
      VnState.CharacterVisual shown = visual == null ? new VnState.CharacterVisual() : visual;
      return new Actor(character, id, position, shown, shown.getAlpha());
    }
  }

  /** The layers of an expression, when a timeline or eye focus needs them drawn one by one. */
  private record SeparateLayers(VnCharacter character, String characterId, String expression, List<SpriteLayer> layers,
                                Map<String, Entity2D> inferredProxies, VnEyeFocus.Draw focus) {
    SpriteLayer layer(String layerId) {
      for (SpriteLayer layer : layers) {
        if (layer.layerId().equals(layerId)) return layer;
      }
      return null;
    }
  }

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
  private final VnTimelineLook look;
  /** What timelines did to the character being drawn and to its groups. It applies to every layer. */
  private final List<Entity2D> characterLook = new ArrayList<>();
  /** The layers being drawn, see {@link Entry#layerDepth}. */
  private @Nullable Double drawnLayerDepth;

  VnCharacterRenderer(GraphicsContext gc, DrawCallStats drawCallStats, VnImages images, VnStageLighting lighting) {
    this.gc = gc;
    this.drawCallStats = drawCallStats;
    this.lighting = lighting;
    this.sprites = new VnSpriteImages(images);
    this.look = new VnTimelineLook(gc);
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
    look.endFrame();
    frame = null;
  }

  void clear() {
    imageEffects.clear();
    sprites.clear();
    look.clear();
    layerTargets.clear();
  }

  void close() {
    imageEffects.close();
  }

  /** The characters of the frame, from back to front. The list is reused by the next call. */
  List<Entry> ordered() {
    VnState state = frame.state();
    reusableCharacterEntries.clear();
    state.getVisibleCharacters().forEach((position, slot) ->
        addEntry(position, slot, state.getCharacterVisual(position), 0));
    int detachedOrder = 1_000;
    for (VnState.DetachedCharacterSlot detached : state.getDetachedCharacters().values()) {
      addEntry(detached.getBasePosition(), detached.getSlot(), detached.getVisual(), detachedOrder++);
    }
    reusableCharacterEntries.sort(Comparator.comparingDouble(Entry::depth).thenComparingInt(Entry::order));
    return reusableCharacterEntries;
  }

  private void addEntry(CharacterPosition position, VnState.CharacterSlot slot, VnState.CharacterVisual visual, int order) {
    if (slot == null) return;
    int ordinal = position == null ? 0 : position.getOrdinal();
    double depth = slot.getLayerOrder() + frame.state().getTimelineEffects(slot.getCharacterId()).depthOffset();
    Entry entry = new Entry(position, slot, visual, ordinal + order, depth, null);
    if (timelineAccessor == null || !timelineAccessor.hasLayerDepths()) {
      reusableCharacterEntries.add(entry);
      return;
    }
    TreeSet<Double> layerDepths = layerDepths(slot);
    if (layerDepths.size() == 1) {
      reusableCharacterEntries.add(entry);
    } else {
      for (double layerDepth : layerDepths) reusableCharacterEntries.add(entry.atLayerDepth(layerDepth));
    }
  }

  /** The distances of the character's layers from the character. 0 is always one of them. */
  private TreeSet<Double> layerDepths(VnState.CharacterSlot slot) {
    TreeSet<Double> depths = new TreeSet<>();
    depths.add(0.0);
    VnCharacter character = frame.scenario().getCharacter(slot.getCharacterId());
    if (character == null) return depths;
    addLayerDepths(depths, character, slot.getCharacterId(), slot.getExpression());
    VnState.ExpressionTransition transition = frame.state().getExpressionTransition(slot);
    if (transition != null && transition.appliesTo(slot.getExpression())) {
      addLayerDepths(depths, character, slot.getCharacterId(), transition.getFromExpression());
    }
    return depths;
  }

  /** Adds the distances of the layers that one expression of the character has. */
  private void addLayerDepths(TreeSet<Double> depths, VnCharacter character, String characterId, String expression) {
    List<String> layerPaths = sprites.layerPathsFor(character.getExpressionPath(expression));
    if (layerPaths.size() <= 1) return;
    List<SpriteLayer> layers = layerTargets.spriteLayers(character, expression, characterId, layerPaths);
    Map<String, Entity2D> inferredProxies = layerTargets.inferredReplacementProxies(
        character, characterId, expression, layers);
    for (SpriteLayer layer : layers) depths.add(layerDepth(layer, inferredProxies));
  }

  /** How far a layer is in front of its character. Entries and drawing both use this, so that no layer is lost. */
  private double layerDepth(SpriteLayer layer, Map<String, Entity2D> inferredProxies) {
    // Adding 0 turns -0 into 0, which a set of numbers would keep apart.
    return VnTimelineProxies.depthOffset(layerTargets.resolveLayerTransforms(layer, inferredProxies)) + 0.0;
  }

  /** Whether the layers of this depth belong to the entry being drawn. */
  private boolean drawsLayerDepth(double layerDepth) {
    return drawnLayerDepth == null || drawnLayerDepth == layerDepth;
  }

  void render(Entry entry) {
    VnState.CharacterSlot slot = entry.slot();
    VnCharacter character = frame.scenario().getCharacter(slot.getCharacterId());
    if (character == null) return;
    characterEffect = effectFor(slot.getCharacterId());
    drawnLayerDepth = entry.layerDepth();
    characterLook.clear();
    VnTimelineEffects effects = frame.state().getTimelineEffects(slot.getCharacterId());
    if (!effects.isEmpty()) characterLook.add(effects.entity());
    addGroupLook(slot.getCharacterId());
    Actor actor = Actor.of(character, slot.getCharacterId(), entry.position(), entry.visual())
        .fadedBy(frame.state().getTimelineOpacity(slot.getCharacterId()));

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
        renderExpression(actor, from, VnLayerCrossfade.fadeOut(actor.alpha(), transition.getProgress()));
        renderExpression(actor, to, VnLayerCrossfade.fadeIn(actor.alpha(), transition.getProgress()));
        return;
      }
    }
    renderExpression(actor, slot.getExpression(), actor.alpha());
  }

  /** Adds what timelines did to the timeline groups that contain this character or group, innermost first. */
  private void addGroupLook(String targetId) {
    if (timelineAccessor == null) return;
    for (String id = frame.state().getDynamicGroups().get(targetId); id != null;
        id = frame.state().getDynamicGroups().get(id)) {
      Entity2D proxy = timelineAccessor.getProxy(id);
      if (proxy != null && VnTimelineLook.changesPicture(proxy)) characterLook.add(proxy);
    }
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

    VnSpriteBox moved = movedByTimeline(actor, box);
    if (moved != null) {
      gc.save();
      applyTimelineTransform(actor, moved);
      if (sprite == null) {
        fillPlaceholder(moved);
      } else if (!renderLayers(actor.character(), actor.id(), expression, moved)) {
        drawComposite(sprite, imagePath, moved);
      }
      gc.restore();
      return;
    }

    if (sprite == null) {
      if (!drawsLayerDepth(0.0)) return;
      VnSpriteBox displaced = displaced(actor, box);
      fillPlaceholder(displaced);
      gc.setStroke(Color.WHITE);
      gc.setLineWidth(2);
      gc.strokeRoundRect(displaced.x(), displaced.y(), displaced.width(), displaced.height(), 20, 20);
      return;
    }

    VnSpriteBox displaced = displaced(actor, box);
    gc.save();
    if (keepsPlaceWithSeparateLayers(actor.character())) {
      applyTimelineTransform(actor, displaced);
      if (!renderLayers(actor.character(), actor.id(), expression, displaced)) {
        drawComposite(sprite, imagePath, displaced);
      }
    } else if (!renderLayers(actor.character(), actor.id(), expression, box)) {
      applyTimelineTransform(actor, displaced);
      drawComposite(sprite, imagePath, displaced);
    }
    gc.restore();
  }

  /**
   * Whether what a finished timeline did to the whole character also counts while its layers are drawn one by one.
   * Without declared layers, the movement of a single layer is recorded for the whole character too, so
   * applying both would move that layer twice.
   */
  private static boolean keepsPlaceWithSeparateLayers(VnCharacter character) {
    return !character.getLayerIds().isEmpty();
  }

  /** Where a running timeline puts the character, or null when none moves it. */
  private VnSpriteBox movedByTimeline(Actor actor, VnSpriteBox box) {
    Entity2D proxy = timelineAccessor == null ? null : timelineAccessor.getProxy(actor.id());
    if (!VnTimelineProxies.hasTimelinePosition(proxy)) return null;
    VnSpriteBox start = movedBySlide(actor, box);
    return box.at(
        VnTimelineProxies.timelineDrawX(proxy, start.x()), VnTimelineProxies.timelineDrawY(proxy, start.y()));
  }

  private void fillPlaceholder(VnSpriteBox box) {
    if (!drawsLayerDepth(0.0)) return;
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
    ToDoubleFunction<CharacterPosition> left = position -> position.computeScreenX(frame.width(), layout.width());
    ToDoubleFunction<CharacterPosition> top =
        position -> position.computeScreenY(frame.height(), layout.height(), layout.baselineY());
    CharacterPosition position = actor.position();
    VnState.CharacterVisual visual = actor.visual();
    return new VnSpriteBox(
        left.applyAsDouble(position) + visual.getSlideDistance(position, left) + visual.getOffsetX(),
        top.applyAsDouble(position) + visual.getSlideDistance(position, top) + visual.getOffsetY(),
        layout.width(),
        layout.height());
  }

  /** Moves the box by the character's recorded timeline displacement, unless an animation already moves it. */
  private VnSpriteBox displaced(Actor actor, VnSpriteBox box) {
    VnSpriteBox start = movedBySlide(actor, box);
    VnState.TimelineDisplacement displacement = frame.state().getSettledTimelineDisplacement(actor.id());
    if (displacement == null) return start;
    boolean moveX = displacement.hasX() && !actor.visual().isOffsetX();
    boolean moveY = displacement.hasY() && !actor.visual().isOffsetY();
    return box.at(
        moveX ? start.x() + displacement.getX() : start.x(),
        moveY ? start.y() + displacement.getY() : start.y());
  }

  /** Moves the box by what is left of the timeline movement from before the character started to slide. */
  private static VnSpriteBox movedBySlide(Actor actor, VnSpriteBox box) {
    VnState.TimelineTransform before = actor.visual().getSlideTransform();
    return before == null ? box : box.at(box.x() + before.getX(), box.y() + before.getY());
  }

  /** Applies the scale and rotation that timelines gave the whole character, also before a slide that still runs. */
  private void applyTimelineTransform(Actor actor, VnSpriteBox box) {
    VnTimelineEffects effects = frame.state().getTimelineEffects(actor.id());
    applyTransform(frame.state().getTimelineTransform(actor.id()), effects.entity(), box);
    applyTransform(actor.visual().getSlideTransform(), VnTimelineEffects.NONE.entity(), box);
  }

  private void applyTransform(
      VnState.@Nullable TimelineTransform transform, Entity2D matrix, VnSpriteBox box) {
    double scaleX = transform != null && transform.hasScaleX() ? transform.getScaleX() : 1.0;
    double scaleY = transform != null && transform.hasScaleY() ? transform.getScaleY() : 1.0;
    double rotation = transform != null && transform.hasRotation() ? transform.getRotationDeg() : 0.0;
    if (Math.abs(rotation) <= 1e-6 && Math.abs(scaleX - 1.0) <= 1e-6 && Math.abs(scaleY - 1.0) <= 1e-6
        && !matrix.hasSupplementalTransform()) {
      return;
    }
    double originX = transform != null && transform.hasPivotX() ? transform.getPivotX() : 0.5;
    double originY = transform != null && transform.hasPivotY() ? transform.getPivotY() : 1.0;
    transformAround(box, originX, originY, rotation, scaleX, scaleY, matrix);
  }

  /**
   * Rotates and scales what is drawn next around a point given as a fraction of the box, after changing it with the
   * matrix of an entity.
   */
  private void transformAround(VnSpriteBox box, double originX, double originY, double rotationDeg,
                               double scaleX, double scaleY, Entity2D matrix) {
    double pivotX = box.x() + originX * box.width();
    double pivotY = box.y() + originY * box.height();
    gc.translate(pivotX, pivotY);
    rotateAndScale(rotationDeg, scaleX, scaleY);
    VnTimelineProxies.applyMatrix(gc, matrix);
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
    VnSpriteBox moved = movedByTimeline(actor, box);
    VnSpriteBox displaced = displaced(actor, box);
    boolean keepsPlace = keepsPlaceWithSeparateLayers(character);
    if (moved != null) {
      box = moved;
    } else if (keepsPlace) {
      box = displaced;
    }
    SeparateLayers fromLayers = separateLayers(character, actor.id(), from, box);
    SeparateLayers toLayers = separateLayers(character, actor.id(), to, box);
    boolean sameEyes = fromLayers != null && toLayers != null && fromLayers.focus().active()
        && fromLayers.focus().selectedPath().equals(toLayers.focus().selectedPath());

    gc.save();
    applyGroupTransforms(actor.id());
    boolean settled = moved == null && (keepsPlace || (fromLayers == null && toLayers == null));
    if (settled) box = displaced;
    if (settled || moved != null) applyTimelineTransform(actor, box);
    for (VnLayerCrossfade.LayerDrawPlanEntry entry : VnLayerCrossfade.buildLayerCrossfadePlan(
        transition.getLayerDiff(), character.getExpressionLayerIds(from), character.getExpressionLayerIds(to),
        layerPathsById(character, from), layerPathsById(character, to), actor.alpha(), transition.getProgress())) {
      String layerId = entry.layerId();
      double alpha = entry.alpha();
      if (sameEyes && (fromLayers.focus().isMappedLayer(layerId) || toLayers.focus().isMappedLayer(layerId))) {
        // Both expressions show the same eyes, so draw them once instead of fading between them.
        if (!layerId.equals(toLayers.focus().replacementSlotLayerId())) continue;
        alpha = actor.alpha();
      }
      if (alpha <= 0.001) continue;

      SeparateLayers source = toLayers != null && toLayers.layer(layerId) != null ? toLayers : fromLayers;
      SpriteLayer layer = source == null ? null : source.layer(layerId);
      if (layer != null) {
        drawSeparateLayer(source, layer, box, alpha);
        continue;
      }
      if (!drawsLayerDepth(0.0)) continue;
      Image image = sprites.loadLayer(entry.path());
      if (image == null) {
        reportMissing(entry.path(), actor.id() + ":" + from + "->" + to + ":" + layerId, box);
      } else {
        drawLayer(image, entry.path(), List.of(), box, alpha);
      }
    }
    gc.restore();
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
    return separate ? new SeparateLayers(character, characterId, expression, layers, inferredProxies, focus) : null;
  }

  /**
   * Draws the layers one by one when a timeline moves any of them or the character is looking at something.
   *
   * @return false when neither applies, so the caller can draw the finished sprite instead
   */
  boolean renderLayers(VnCharacter character, String characterId, String expression, VnSpriteBox box) {
    SeparateLayers separate = separateLayers(character, characterId, expression, box);
    if (separate == null) return false;
    for (SpriteLayer layer : separate.layers()) drawSeparateLayer(separate, layer, box, 1.0);
    return true;
  }

  private void drawSeparateLayer(SeparateLayers separate, SpriteLayer layer, VnSpriteBox box, double alpha) {
    if (drawnLayerDepth != null && !drawsLayerDepth(layerDepth(layer, separate.inferredProxies()))) return;
    VnEyeFocus.Draw focus = separate.focus();
    VnSpriteBox layerBox = box;
    if (focus.isMappedLayer(layer.layerId())) {
      // Only one of the character's eye layers is drawn, in the place of the one the expression uses.
      if (!layer.layerId().equals(focus.replacementSlotLayerId())) return;
      layer = new SpriteLayer(focus.selectedPath(), focus.selectedLayerId(),
          layerTargets.timelineDeclaredLayerTargetNames(
              separate.character(), separate.characterId(), separate.expression(), focus.selectedLayerId()),
          layer.groupTargets());
      layerBox = box.at(box.x() + focus.nudgeX(), box.y() + focus.nudgeY());
    }
    Image image = loadLayerOrReport(layer, box);
    if (image == null) return;
    List<LayerTransformTarget> transforms = layerTargets.resolveLayerTransforms(layer, separate.inferredProxies());
    if (!isHidden(transforms)) drawLayer(image, layer.path(), transforms, layerBox, alpha);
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
    if (alpha < 0.999) gc.setGlobalAlpha(gc.getGlobalAlpha() * Math.max(0.0, Math.min(1.0, alpha)));
    for (LayerTransformTarget target : transforms) applyLayerTransform(target, box);
    look.reset();
    for (int i = transforms.size() - 1; i >= 0; i--) look.add(transforms.get(i).proxy());
    characterLook.forEach(look::add);
    drawCharacterImage(image, path, box);
    gc.restore();
  }

  private void applyLayerTransform(LayerTransformTarget target, VnSpriteBox box) {
    Entity2D proxy = target.proxy();
    gc.translate(
        VnTimelineProxies.timelineTransformOffsetX(proxy, box.x()),
        VnTimelineProxies.timelineTransformOffsetY(proxy, box.y()));
    transformAround(box, VnTimelineProxies.transformOriginX(target), VnTimelineProxies.transformOriginY(target),
        proxy.getRotationDeg(), proxy.getScaleX(), proxy.getScaleY(), proxy);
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
    VnTimelineProxies.applyMatrix(gc, proxy);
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

  /** Draws the finished sprite, which has the depth of the character. */
  private void drawComposite(Image sprite, String path, VnSpriteBox box) {
    if (!drawsLayerDepth(0.0)) return;
    look.reset();
    characterLook.forEach(look::add);
    drawCharacterImage(sprite, path, box);
  }

  private void drawCharacterImage(Image image, String path, VnSpriteBox box) {
    Image rendered = imageEffects.frame(
        image, characterEffect.id(), characterEffect.parameters(), frame.animationTime());
    drawCallStats.incrementCharacterLayer();
    look.draw(lighting.character(rendered, path, box), box);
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
