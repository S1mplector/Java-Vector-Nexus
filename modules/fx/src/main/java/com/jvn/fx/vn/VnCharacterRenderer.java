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

/**
 * Draws the characters on screen, including expression changes, movement by timelines, layer animation and eye
 * focus.
 *
 * <p>A character is normally drawn as one finished sprite, which {@link VnSpriteImages} has put together from
 * its layers. Its layers are only drawn one by one when they have to differ from each other: while a timeline
 * moves some of them, while the eyes follow something, or while an expression change fades single layers.
 *
 * <p>Use it in this order for each frame: {@link #beginFrame}, {@link #ordered()}, {@link #render} for each
 * entry, and {@link #endFrame()}. The entries are drawn by the caller, because other parts of the scene can be
 * between two characters. Not thread-safe.
 */
final class VnCharacterRenderer {
  /**
   * What all characters of one frame have in common.
   *
   * @param state current state of the story
   * @param scenario script that defines the characters
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param characterHeightFactor height of a character as a fraction of the scene's height. It doesn't apply to
   *     pictures shaped like the screen, see {@link VnSpriteLayout}.
   * @param characterBaselineY where the feet of a character are, as a fraction of the scene's height
   * @param animationTime time in milliseconds for animated character effects
   */
  record Frame(VnState state, VnScenario scenario, double width, double height,
               double characterHeightFactor, double characterBaselineY, long animationTime) {}

  /**
   * A character on screen, before its expression is resolved.
   *
   * @param position place on the stage; may be {@code null}
   * @param slot which character is shown with which expression
   * @param visual entrance, offset and slide of the character
   * @param order decides between characters of the same depth, higher in front
   * @param depth where the character is drawn among the others, higher in front
   * @param layerDepth {@code null} for the whole character. If a timeline moved some of its layers to another
   *     depth, the character has an entry for each depth, and this is the distance of the entry's layers from
   *     the character.
   */
  record Entry(CharacterPosition position, VnState.CharacterSlot slot, VnState.CharacterVisual visual, int order,
               double depth, @Nullable Double layerDepth) {
    /** Returns the entry for those layers of the character that are at a distance from it. */
    private Entry atLayerDepth(double offset) {
      return new Entry(position, slot, visual, order, depth + offset, offset);
    }
  }

  /**
   * A character with its place on screen.
   *
   * @param character definition of the character
   * @param id id by which the state and timelines address it
   * @param position place on the stage
   * @param visual its entrance and move animations, never {@code null}
   * @param alpha opacity from the entrance and from timelines, 0 through 1
   */
  private record Actor(VnCharacter character, String id, CharacterPosition position,
                       VnState.CharacterVisual visual, double alpha) {
    /** Returns the same character with its opacity multiplied by another one. */
    Actor fadedBy(double opacity) {
      return new Actor(character, id, position, visual, alpha * opacity);
    }

    /**
     * Creates an actor that is as opaque as its entrance animation makes it.
     *
     * @param visual animations of the character, or {@code null} if it has none
     */
    static Actor of(VnCharacter character, String id, CharacterPosition position, VnState.CharacterVisual visual) {
      VnState.CharacterVisual shown = visual == null ? new VnState.CharacterVisual() : visual;
      return new Actor(character, id, position, shown, shown.getAlpha());
    }
  }

  /**
   * The layers of one expression, prepared for drawing them one by one.
   *
   * @param character definition of the character
   * @param characterId id by which timelines address it
   * @param expression name of the expression
   * @param layers the layers from the lowest to the highest
   * @param inferredProxies timeline entities that layers take over from the layers they replace, by layer id
   * @param focus which eyes are shown and where; inactive if the character isn't looking at anything
   */
  private record SeparateLayers(VnCharacter character, String characterId, String expression, List<SpriteLayer> layers,
                                Map<String, Entity2D> inferredProxies, VnEyeFocus.Draw focus) {
    /** Returns the layer with an id, or {@code null} if the expression doesn't have it. */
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

  /**
   * Creates a renderer.
   *
   * @param gc context that the characters are drawn on
   * @param drawCallStats counts the drawn layers
   * @param images where the pictures are loaded from
   * @param lighting lights each picture for the active stage
   */
  VnCharacterRenderer(GraphicsContext gc, DrawCallStats drawCallStats, VnImages images, VnStageLighting lighting) {
    this.gc = gc;
    this.drawCallStats = drawCallStats;
    this.lighting = lighting;
    this.sprites = new VnSpriteImages(images);
    this.look = new VnTimelineLook(gc);
  }

  /**
   * Sets where the entities that timelines move are looked up.
   *
   * @param accessor source of the entities, or {@code null} for none
   */
  void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    timelineAccessor = accessor;
    layerTargets.setTimelineAccessor(accessor);
  }

  /** Sets the project whose eye focus profiles are used, or {@code null} for those of the running game. */
  void setProjectRoot(File root) {
    eyeFocus.setProjectRoot(root);
  }

  /**
   * Starts a frame. The stage lighting must already have started the same frame.
   *
   * @param frame values that apply until {@link #endFrame()}
   */
  void beginFrame(Frame frame) {
    this.frame = frame;
    sprites.beginFrame();
  }

  /**
   * Ends the frame and releases pictures that it didn't use. Call this even if drawing failed, or the pictures
   * stay in memory.
   */
  void endFrame() {
    sprites.endFrame();
    look.endFrame();
    frame = null;
  }

  /** Drops all prepared pictures and layer information, so that changed files and definitions are used. */
  void clear() {
    imageEffects.clear();
    sprites.clear();
    look.clear();
    layerTargets.clear();
  }

  /** Stops the background work on character effects. Characters drawn afterwards have no effects. */
  void close() {
    imageEffects.close();
  }

  /**
   * Lists the characters of the frame. Characters in display slots of their own are in front of those at normal
   * positions if they have the same depth.
   *
   * @return the entries from back to front. The list is reused by the next call, so don't keep it.
   */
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

  /**
   * Adds a character to the list, once for each depth at which it has layers. Without layers at a depth of
   * their own, which is the usual case, that is a single entry for the whole character.
   *
   * @param order added to the order of the position, to place some characters in front of others
   */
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

  /**
   * Adds the distances of the layers that one expression of the character has. An expression with one picture
   * has none.
   */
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

  /**
   * Draws one entry of {@link #ordered()}, including a running change of its expression.
   *
   * <p>If the two expressions have layers with known differences, only the layers that change are faded.
   * Otherwise, the complete old and new sprites are faded over each other. Nothing is drawn if the scenario
   * doesn't define the character.
   */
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

  /** Returns the image effect that the story's variables give a character. An invalid setting means no effect. */
  private CharacterImageEffect effectFor(String characterId) {
    try {
      return CharacterImageEffect.from(frame.state().getVariables(), characterId);
    } catch (IllegalArgumentException invalid) {
      // reason: a mistyped effect setting must not hide the character
      return CharacterImageEffect.NONE;
    }
  }

  /**
   * Draws one expression of a character with a given opacity, inside the timeline groups that contain the
   * character. Nothing is drawn if the character doesn't have the expression.
   */
  private void renderExpression(Actor actor, String expression, double alpha) {
    String imagePath = actor.character().getExpressionPath(expression);
    if (imagePath == null || alpha <= 0.001) return;
    gc.save();
    if (alpha < 0.999) gc.setGlobalAlpha(alpha);
    applyGroupTransforms(actor.id());
    renderSprite(actor, expression, imagePath);
    gc.restore();
  }

  /**
   * Draws an expression at its place, as one sprite or layer by layer.
   *
   * <p>Three cases have to be told apart: a timeline is moving the character now, a finished timeline has left
   * it somewhere else, or neither. {@link #keepsPlaceWithSeparateLayers} explains why the second case depends
   * on the character's definition. If no layer could be loaded, a gray box is drawn and the missing files are
   * reported.
   */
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
   * Returns whether what a finished timeline did to the whole character also counts while its layers are drawn
   * one by one.
   *
   * <p>Without declared layers, the movement of a single layer is recorded for the whole character too, so
   * applying both would move that layer twice.
   */
  private static boolean keepsPlaceWithSeparateLayers(VnCharacter character) {
    return !character.getLayerIds().isEmpty();
  }

  /**
   * Returns where a running timeline puts the character.
   *
   * @param box place of the character without the timeline
   * @return the new place, or {@code null} if no timeline is moving it
   */
  private VnSpriteBox movedByTimeline(Actor actor, VnSpriteBox box) {
    Entity2D proxy = timelineAccessor == null ? null : timelineAccessor.getProxy(actor.id());
    if (!VnTimelineProxies.hasTimelinePosition(proxy)) return null;
    VnSpriteBox start = movedBySlide(actor, box);
    return box.at(
        VnTimelineProxies.timelineDrawX(proxy, start.x()), VnTimelineProxies.timelineDrawY(proxy, start.y()));
  }

  /** Draws the gray box that stands for a character without pictures. */
  private void fillPlaceholder(VnSpriteBox box) {
    if (!drawsLayerDepth(0.0)) return;
    gc.setFill(PLACEHOLDER_COLOR);
    gc.fillRoundRect(box.x(), box.y(), box.width(), box.height(), 20, 20);
  }

  /**
   * Works out where a character is drawn from its position, its size and the animations of its entrance.
   * Timelines are not included.
   *
   * @param sprite picture of the character, or {@code null} to reserve space for a placeholder
   */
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

  /**
   * Draws a change between two expressions whose layers are known. Unchanged layers stay as they are, so that
   * only the parts that differ fade.
   *
   * <p>The place must follow the same rules as {@link #renderSprite}, or the character jumps when the fade
   * starts or ends. If both expressions look at something with the same eyes, these are drawn once instead of
   * being faded.
   */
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

  /**
   * Returns whether a timeline has hidden a layer or one of its groups. An entity that was only inferred from a
   * replaced layer doesn't count, because it wasn't meant for this layer.
   */
  private static boolean isHidden(List<LayerTransformTarget> transforms) {
    return transforms.stream().anyMatch(target -> target.exact() && !target.proxy().isVisible());
  }

  /**
   * Returns the pictures of an expression's layers by layer id, from the lowest to the highest. Layers without
   * a picture are left out.
   */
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

  /**
   * Prepares the layers of an expression for drawing them one by one, if that is necessary.
   *
   * @param box place of the character, from which the eyes look at their target
   * @return the layers, or {@code null} if the finished sprite looks the same because no timeline moves a layer
   *     and the character isn't looking at anything
   */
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
   * @param character definition of the character
   * @param characterId id by which timelines address it
   * @param expression name of the expression
   * @param box place of the character
   * @return {@code false} if neither applies and nothing was drawn, so that the caller can draw the finished
   *     sprite
   */
  boolean renderLayers(VnCharacter character, String characterId, String expression, VnSpriteBox box) {
    SeparateLayers separate = separateLayers(character, characterId, expression, box);
    if (separate == null) return false;
    for (SpriteLayer layer : separate.layers()) drawSeparateLayer(separate, layer, box, 1.0);
    return true;
  }

  /**
   * Draws one layer with everything that timelines and eye focus do to it. The layer is skipped if it belongs
   * to another depth, is hidden, or is an eye layer other than the one that is shown.
   *
   * @param alpha opacity of the layer from a fade, 0 through 1
   */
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

  /**
   * Loads the picture of a layer. If that fails, the missing file is reported and marked in the scene.
   *
   * @return the picture, or {@code null} if it can't be drawn
   */
  private Image loadLayerOrReport(SpriteLayer layer, VnSpriteBox box) {
    Image image = sprites.loadLayer(layer.path());
    if (isLoaded(image)) return image;
    reportMissing(layer.path(), "layer:" + layer.layerId(), box);
    return null;
  }

  /**
   * Draws the picture of a layer with its timeline changes. Movements are applied from the outermost group to
   * the layer, blur and colors from the layer to the outermost group and then to the character.
   *
   * @param transforms timeline entities of the layer, with the outermost group first; empty for none
   */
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

  /** Applies the movement, rotation and scale that a timeline gives a layer or group to everything drawn next. */
  private void applyLayerTransform(LayerTransformTarget target, VnSpriteBox box) {
    Entity2D proxy = target.proxy();
    gc.translate(
        VnTimelineProxies.timelineTransformOffsetX(proxy, box.x()),
        VnTimelineProxies.timelineTransformOffsetY(proxy, box.y()));
    transformAround(box, VnTimelineProxies.transformOriginX(target), VnTimelineProxies.transformOriginY(target),
        proxy.getRotationDeg(), proxy.getScaleX(), proxy.getScaleY(), proxy);
  }

  /**
   * Applies the timeline groups that contain this character or group, outermost first. Groups can be nested;
   * the parent of each is found in the state.
   *
   * @param targetId id of a character or group
   */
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

  /**
   * Returns the point that others look at when they look at this character, which is about the height of its
   * eyes.
   *
   * @return horizontal and vertical position in scene pixels, or {@code null} if the character isn't on screen
   */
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

  /**
   * Draws the finished sprite. It has the depth of the character, so it is left out in entries for layers at
   * another depth.
   */
  private void drawComposite(Image sprite, String path, VnSpriteBox box) {
    if (!drawsLayerDepth(0.0)) return;
    look.reset();
    characterLook.forEach(look::add);
    drawCharacterImage(sprite, path, box);
  }

  /**
   * Draws a picture of a character after applying its image effect, the lights of the stage and the changes of
   * timelines, in this order.
   *
   * @param path path of the picture, by which the stage recognizes characters with settings of their own
   */
  private void drawCharacterImage(Image image, String path, VnSpriteBox box) {
    Image rendered = imageEffects.frame(
        image, characterEffect.id(), characterEffect.parameters(), frame.animationTime());
    drawCallStats.incrementCharacterLayer();
    look.draw(lighting.character(rendered, path, box), box);
  }

  /**
   * Reports a missing picture and marks its place in the scene.
   *
   * @param context what the picture was needed for, to help the author find it
   */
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
