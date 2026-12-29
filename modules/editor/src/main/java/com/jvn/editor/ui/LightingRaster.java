package com.jvn.editor.ui;

import java.util.List;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import com.jvn.fx.vn.VnStageLightField;
import com.jvn.fx.vn.VnStageLightingSupport;

import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Draws the lit character of the Scene Lighting Studio with the game's lighting code, at the sizes the studio
 * needs, and builds the key under which the result is kept.
 *
 * <p>Lighting is computed for each pixel, so its cost grows with the size of the picture. The settled preview
 * and exports therefore use many pixels, while a smaller picture is computed as long as the user drags
 * something. The studio calls these methods on the JavaFX thread and keeps the last result itself; nothing is
 * cached here.
 */
final class LightingRaster {
  private LightingRaster() {}

  /** Pixels of the picture for each pixel on the screen while the user drags something. */
  static final double INTERACTION_PREVIEW_SCALE = 0.62;
  /** Largest width and height of the settled preview, in pixels. */
  static final int MAX_IDLE_PREVIEW_RASTER = 4096;
  /** Largest width and height while the user drags something, in pixels. */
  static final int MAX_INTERACTION_PREVIEW_RASTER = 1152;

  /** Returns the size for exporting: that of the source image without a limit, or 1 by 1 for {@code null}. */
  static TintRasterSpec buildFullResolutionTintRasterSpec(Image source) {
    int sourceWidth = source == null ? 1 : Math.max(1, (int) Math.round(source.getWidth()));
    int sourceHeight = source == null ? 1 : Math.max(1, (int) Math.round(source.getHeight()));
    return new TintRasterSpec(sourceWidth, sourceHeight, false, false);
  }

  /**
   * Returns the width or height of a preview picture. It is never larger than the source image.
   *
   * <p>The settled preview uses the size of the source up to {@link #MAX_IDLE_PREVIEW_RASTER}, so that it is
   * sharp. While the user drags something, the size follows the one on the screen to stay fast, up to
   * {@link #MAX_INTERACTION_PREVIEW_RASTER}.
   *
   * @param sourceDimension width or height of the source image in pixels
   * @param drawDimension width or height on the canvas in pixels; ignored for the settled preview
   * @param interactive whether the user is dragging something
   * @return the width or height in pixels, at least 1
   */
  static int computePreviewRasterDimension(int sourceDimension, double drawDimension, boolean interactive) {
    int safeSource = Math.max(1, sourceDimension);
    int hardCap = interactive ? MAX_INTERACTION_PREVIEW_RASTER : MAX_IDLE_PREVIEW_RASTER;
    if (!interactive) {
      // Keep the settled preview sharp. Only the active drag/draw path should
      // fall back to a display-sized raster.
      return Math.max(1, Math.min(safeSource, hardCap));
    }
    double qualityScale = interactive ? INTERACTION_PREVIEW_SCALE : 1.0;
    int target = (int) Math.round(Math.max(1.0, drawDimension * qualityScale));
    return Math.max(1, Math.min(Math.min(safeSource, hardCap), target));
  }

  /**
   * Returns the strength of a light with an outline at a point, for finding the light under the mouse.
   * Everything is in pixels.
   *
   * @param polygon corners of the outline
   * @param radiusPx distance at which the light outside the outline has faded out
   * @param softness how gradually the edge fades, 0 through 1
   * @return the strength; 0 means that the light doesn't reach the point
   */
  static double scenePolygonLightWeightPx(double px, double py, List<double[]> polygon, double radiusPx, double softness) {
    return new VnStageLightField(VnStagePreset.LightType.POLYGON, px, py, px, py,
        radiusPx, softness, LightFalloff.CLASSIC, polygon).weight(px, py);
  }

  /**
   * Returns a text that identifies a rendered picture by everything that {@link #render} uses. The picture can
   * be reused as long as the text stays the same.
   *
   * <p>The source image is identified by its tag and size, not by its pixels, so an image that is changed on
   * disk needs the kept picture to be discarded.
   *
   * @param tag asset tag of the character
   * @param stage settings from {@link #characterStage}
   */
  static String tintKey(String tag, Image source, CharacterRenderContext context, TintRasterSpec spec,
      VnStagePreset stage) {
    return ImageToolSupport.trimPath(tag) + "|" + source.getWidth() + "x" + source.getHeight() + "|" + spec + "|"
        + context + "|" + stage.getCacheToken();
  }

  /**
   * Collects the settings of the character as a preset, the form in which the game reads them. The preset has
   * no name, background or subject.
   *
   * @param grade tint of the whole character
   * @param zones tint zones, first one lowest
   * @param rig the lights, and the occluders that shade them
   * @param material how the surface reflects light
   */
  static VnStagePreset characterStage(SubjectGrade grade, List<TintZone> zones, VnStagePreset rig,
      VnStagePreset.SubjectMaterial material) {
    return new VnStagePreset("", "", "", "", null, rig.getLights(), rig.getOccluders(),
        zones.stream().map(TintZone::toPreset).toList(), material, grade.toPreset());
  }

  /**
   * Where the character is drawn on the canvas, in pixels. The lights are placed relative to the whole canvas,
   * so they fall on the character differently when it moves.
   *
   * @param canvasWidth width of the scene
   * @param canvasHeight height of the scene
   * @param drawX left edge of the character
   * @param drawY top edge of the character
   * @param drawWidth width of the character
   * @param drawHeight height of the character
   */
  record CharacterRenderContext(
      double canvasWidth,
      double canvasHeight,
      double drawX,
      double drawY,
      double drawWidth,
      double drawHeight
  ) {}

  /**
   * The size of the picture to compute.
   *
   * @param outputWidth width in pixels
   * @param outputHeight height in pixels
   * @param preview whether it is only shown and not exported
   * @param interaction whether it is made while the user drags something, at a lower resolution
   */
  record TintRasterSpec(
      int outputWidth,
      int outputHeight,
      boolean preview,
      boolean interaction
  ) {}

  /**
   * The tint of the whole character, in the ranges of the studio's sliders.
   *
   * @param color color mixed into the character
   * @param strength how much of it is mixed in, 0 through 100
   * @param saturation change of the saturation, -100 through 100
   * @param contrast change of the contrast, -100 through 100
   */
  record SubjectGrade(Color color, double strength, double saturation, double contrast) {
    /** The same grade with the units used by the game. */
    VnStagePreset.SubjectGrade toPreset() {
      return new VnStagePreset.SubjectGrade(LightingValues.colorToHex(color), strength / 100, saturation / 100,
          contrast / 100);
    }
  }

  /**
   * Draws the character with its grade, then the zones in order, then the lights, all like the game. The
   * picture is computed at once on the calling thread.
   *
   * @param source an image whose pixels can be read, so it must have finished loading
   * @param context where the character is in the scene
   * @param spec size of the result. It is limited to the size of the source.
   * @param stage the settings from {@link #characterStage}
   * @param normalMap direction of the surface at each point, or {@code null} for a flat one
   * @return the lit image, or {@code source} itself if the settings don't change it
   */
  static Image render(Image source, CharacterRenderContext context, TintRasterSpec spec, VnStagePreset stage,
      Image normalMap) {
    int width = (int) Math.max(1, Math.min(Math.round(source.getWidth()), spec.outputWidth()));
    int height = (int) Math.max(1, Math.min(Math.round(source.getHeight()), spec.outputHeight()));
    return VnStageLightingSupport.renderCharacterPreview(source, normalMap, stage, context.drawX(), context.drawY(),
        context.drawWidth(), context.drawHeight(), context.canvasWidth(), context.canvasHeight(), width, height);
  }
}
