package com.jvn.fx.vn;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.fx.FxImageMemory;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

/**
 * Applies a stage's lights to its background and characters, and draws its light overlays.
 *
 * <p>Lighting works pixel by pixel and takes longer than a frame. It therefore runs in the background, see
 * {@link VnStageRenderJobs}, and the results are cached. Until a result is ready, the previous version of the
 * picture or the unlit one is shown. A still picture has no later frame that could correct this, so it waits
 * for its lighting.
 *
 * <p>Call {@link #beginFrame} first on every frame. All methods must be called on the JavaFX thread.
 */
final class VnStageLighting {
  private static final long MIB = VnImages.MIB;
  static final long STAGE_BACKGROUND_CACHE_BUDGET_BYTES = 48L * MIB;
  static final long STAGE_CHARACTER_CACHE_BUDGET_BYTES = 64L * MIB;
  // Position is bucketed to this grid (in scene pixels) when building the stage-lighting
  // cache key, so idle-bob/breathing jitter of a few pixels reuses the last lit bitmap
  // instead of forcing a full per-pixel relight every frame. Lighting falloff is smooth
  // over distances far larger than this, so the visual difference is imperceptible; any
  // movement crossing a bucket boundary still relights correctly.
  private static final double LIGHTING_CACHE_POSITION_GRID_PX = 4.0;

  private final GraphicsContext gc;
  private final DrawCallStats drawCallStats;
  private final VnImages images;
  final BoundedImageCache<Image> stageBackgroundCache = new BoundedImageCache<>(
      16, STAGE_BACKGROUND_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  final BoundedImageCache<Image> stageCharacterCache = new BoundedImageCache<>(
      64, STAGE_CHARACTER_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  private final VnStageRenderJobs stageRenderJobs = new VnStageRenderJobs();
  final BoundedImageCache<VnStageLightingSupport.PixelData> stageSourcePixels = new BoundedImageCache<>(
      /**
       * Pixels of unlit pictures. Lighting reads these in the background, where JavaFX images shouldn't be
       * used.
       */
      24, 32L * MIB, data -> (long) data.width() * data.height() * 4);
  private VnStagePreset lightingStage;
  private double lightingWidth;
  private double lightingHeight;
  /** Counts the character pictures of a frame, so that the same picture can be drawn twice with different light. */
  private int lightingDrawSlot;
  private boolean frozen;
  /**
   * A number for each picture, used in cache keys. Animated effects create several pictures from one file, so
   * the path isn't enough.
   */
  private final Map<Image, Long> effectFrameIds = new WeakHashMap<>();
  private long nextEffectFrameId;
  private VnStagePreset characterRigStage;
  private double characterRigWidth;
  private double characterRigHeight;
  private VnStageLightingSupport.CharacterRig characterRig;
  private VnStagePreset overlayStage;
  private double overlayWidth;
  private double overlayHeight;
  private final Map<VnStagePreset.LightLayer, VnStageLightOverlay> stageOverlays =
      new EnumMap<>(VnStagePreset.LightLayer.class);

  /**
   * Creates the lighting without an active stage.
   *
   * @param gc context that light overlays are drawn on
   * @param drawCallStats counts how often characters are lit again
   * @param images where normal maps are loaded from
   */
  VnStageLighting(GraphicsContext gc, DrawCallStats drawCallStats, VnImages images) {
    this.gc = gc;
    this.drawCallStats = drawCallStats;
    this.images = images;
  }

  /**
   * Collects finished lighting work and sets the stage for the frame. Work for another stage or size is
   * canceled.
   *
   * @param stage active stage, or {@code null} for no lighting
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param frozen whether this is a still picture, which waits for its lighting instead of showing an earlier
   *     version
   */
  void beginFrame(VnStagePreset stage, double width, double height, boolean frozen) {
    this.frozen = frozen;
    if (stage != lightingStage || lightingWidth != width || lightingHeight != height) {
      stageRenderJobs.clear();
      lightingStage = stage;
      lightingWidth = width;
      lightingHeight = height;
    }
    stageRenderJobs.collect();
    lightingDrawSlot = 0;
  }

  /** Cancels running work and drops all lit pictures, so that changed files and settings are used. */
  void clear() {
    effectFrameIds.clear();
    stageBackgroundCache.clear();
    stageCharacterCache.clear();
    stageSourcePixels.clear();
    stageRenderJobs.clear();
    characterRigStage = null;
    characterRig = null;
    stageOverlays.clear();
  }

  /** Stops the background threads for good. */
  void close() {
    stageRenderJobs.close();
  }

  /**
   * Returns the background lit for a stage.
   *
   * @param backgroundPath path of the picture, which identifies it in the cache
   * @param img the unlit picture
   * @param stage stage with lights and color settings
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @return the lit picture in the size of the scene, or {@code img} while it isn't ready
   */
  Image background(String backgroundPath, Image img, VnStagePreset stage, double width, double height) {
    String slot = "background|" + backgroundPath;
    String key = slot + "|stage:" + stage.getCacheToken() + "|size:" + Math.round(width) + "x" + Math.round(height);
    Image lit = stageBackgroundCache.get(key);
    if (lit == null && frozen) {
      var raster = VnStageLightingSupport.shadeBackground(stagePixels(img), stage, width, height);
      if (raster != null) {
        lit = raster.image();
        stageBackgroundCache.put(key, lit);
      }
    } else if (lit == null && stageRenderJobs.canSubmit(slot)) {
      var source = stagePixels(img);
      if (source != null) {
        stageRenderJobs.submit(slot, key, img, stageBackgroundCache,
            () -> VnStageLightingSupport.shadeBackground(source, stage, width, height));
      }
    }
    return lit != null ? lit : img;
  }

  /**
   * Returns the character picture lit for the active stage, or the best earlier version while the new one is
   * prepared. A character's light depends on where it stands, so this is needed again while it moves.
   *
   * @param rendered the picture after image effects
   * @param spriteTag path of the picture, by which the stage recognizes the character that has settings of its
   *     own
   * @param box where the picture is drawn
   * @return the lit picture, or {@code rendered} if the stage has no light for characters or nothing is ready
   *     yet
   */
  Image character(Image rendered, String spriteTag, VnSpriteBox box) {
    VnStagePreset stage = lightingStage;
    if (stage == null || !stage.hasCharacterLighting()) return rendered;
    double canvasWidth = lightingWidth;
    double canvasHeight = lightingHeight;
    String renderedTag = spriteTag + "|effect:" + effectFrameId(rendered);
    String slot = "sprite|" + renderedTag + "|draw:" + lightingDrawSlot++;
    String key = stageCharacterCacheKey(renderedTag, stage.getCacheToken(), box.x(), box.y(), box.width(), box.height(), canvasWidth, canvasHeight);
    Image lit = stageCharacterCache.get(key);
    if (lit == null && (frozen || stageRenderJobs.canSubmit(slot))) {
      String normalPath = stage.getSubjectMaterial().normalMap();
      Image normalImage = normalPath.isBlank() || !stage.matchesSubject(spriteTag) ? null : images.loadSpriteLayer(normalPath);
      var pixels = stagePixels(rendered);
      var normals = stagePixels(normalImage);
      var rig = characterRig(stage, canvasWidth, canvasHeight);
      Supplier<VnStageLightingSupport.Raster> shade = () -> VnStageLightingSupport.shadeCharacter(
          pixels, spriteTag, box.x(), box.y(), box.width(), box.height(), canvasWidth, canvasHeight, stage, normals, rig);
      if (pixels != null) {
        if (frozen) {
          var raster = shade.get();
          lit = raster == null ? rendered : raster.image();
          stageCharacterCache.put(key, lit);
        } else {
          stageRenderJobs.submit(slot, key, rendered, stageCharacterCache, shade);
        }
        drawCallStats.incrementStageLightingRecomposite();
      }
    }
    if (lit == null) lit = stageRenderJobs.previous(slot, stageCharacterCache);
    return lit == null ? rendered : lit;
  }

  /**
   * Draws the lights of one layer above the artwork. They are prepared when they are first needed, and again
   * when the stage or size changes.
   *
   * @param stage active stage, or {@code null} for none
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param layer layer whose lights are drawn
   */
  void renderOverlays(VnStagePreset stage, double width, double height, VnStagePreset.LightLayer layer) {
    if (stage != overlayStage || width != overlayWidth || height != overlayHeight) {
      stageOverlays.clear();
      overlayStage = stage;
      overlayWidth = width;
      overlayHeight = height;
    }
    if (stage == null || stage.getLights().isEmpty()) return;
    stageOverlays.computeIfAbsent(layer, key -> VnStageLightOverlay.prepare(stage, key, width, height)).draw(gc);
  }

  /** Returns the prepared lights that all characters of a stage share. */
  private VnStageLightingSupport.CharacterRig characterRig(VnStagePreset stage, double width, double height) {
    if (characterRigStage != stage || characterRigWidth != width || characterRigHeight != height) {
      characterRigStage = stage;
      characterRigWidth = width;
      characterRigHeight = height;
      characterRig = new VnStageLightingSupport.CharacterRig(stage, width, height);
    }
    return characterRig;
  }

  /** Returns the number of a picture, and gives it a new one if it has none. */
  private long effectFrameId(Image image) { return effectFrameIds.computeIfAbsent(image, ignored -> ++nextEffectFrameId); }

  /**
   * Returns the pixels of a picture from the cache.
   *
   * @return the pixels, or {@code null} if there is no picture or it can't be read yet
   */
  private VnStageLightingSupport.PixelData stagePixels(Image image) {
    if (image == null) return null;
    return stageSourcePixels.computeIfAbsent(Long.toString(effectFrameId(image)), ignored -> VnStageLightingSupport.PixelData.capture(image));
  }

  /**
   * Builds the stage-lighting cache key for a character layer.
   *
   * <p>Position is snapped to {@link #LIGHTING_CACHE_POSITION_GRID_PX} so idle-bob/breathing jitter reuses the
   * last lit bitmap instead of forcing a relight every frame; the draw itself still uses the exact float
   * position passed separately to {@code gc.drawImage}. Everything else that can change rendered output (sprite
   * identity, stage/lighting config, drawn size, canvas size) stays exact so a real change always invalidates
   * the cache.
   *
   * @param spriteTag identity of the picture
   * @param stageCacheToken identity of the stage and its settings
   * @param x left edge of the character in scene pixels
   * @param y top edge of the character in scene pixels
   * @param drawWidth width of the character in scene pixels
   * @param drawHeight height of the character in scene pixels
   * @param canvasWidth width of the scene in pixels
   * @param canvasHeight height of the scene in pixels
   * @return the key
   */
  static String stageCharacterCacheKey(
      String spriteTag,
      String stageCacheToken,
      double x,
      double y,
      double drawWidth,
      double drawHeight,
      double canvasWidth,
      double canvasHeight) {
    long gx = Math.round(x / LIGHTING_CACHE_POSITION_GRID_PX);
    long gy = Math.round(y / LIGHTING_CACHE_POSITION_GRID_PX);
    return spriteTag
        + "|stage:" + stageCacheToken
        + "|pos:" + gx + "," + gy
        + "|size:" + Math.round(drawWidth) + "x" + Math.round(drawHeight)
        + "|canvas:" + Math.round(canvasWidth) + "x" + Math.round(canvasHeight);
  }
}
