package com.jvn.editor.ui;

import java.util.List;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import com.jvn.fx.vn.VnStageLightField;
import com.jvn.fx.vn.VnStageLightingSupport;

import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/** Draws the lit character of the Scene Lighting Studio with the game's lighting, at the sizes the studio needs. */
final class LightingRaster {
  private LightingRaster() {}

  static final double INTERACTION_PREVIEW_SCALE = 0.62;
  static final int MAX_IDLE_PREVIEW_RASTER = 4096;
  static final int MAX_INTERACTION_PREVIEW_RASTER = 1152;

  /** Returns the size for exporting: that of the source image. */
  static TintRasterSpec buildFullResolutionTintRasterSpec(Image source) {
    int sourceWidth = source == null ? 1 : Math.max(1, (int) Math.round(source.getWidth()));
    int sourceHeight = source == null ? 1 : Math.max(1, (int) Math.round(source.getHeight()));
    return new TintRasterSpec(sourceWidth, sourceHeight, false, false);
  }

  /**
   * Returns the width or height of a preview. While the user drags something, it follows the size on screen to stay
   * fast.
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

  /** Returns the strength of a light with an outline at a point. Everything is in pixels. */
  static double scenePolygonLightWeightPx(double px, double py, List<double[]> polygon, double radiusPx, double softness) {
    return new VnStageLightField(VnStagePreset.LightType.POLYGON, px, py, px, py,
        radiusPx, softness, LightFalloff.CLASSIC, polygon).weight(px, py);
  }

  /** Identifies a rendered image by everything that {@link #render} uses. */
  static String tintKey(String tag, Image source, CharacterRenderContext context, TintRasterSpec spec,
      VnStagePreset stage) {
    return ImageToolSupport.trimPath(tag) + "|" + source.getWidth() + "x" + source.getHeight() + "|" + spec + "|"
        + context + "|" + stage.getCacheToken();
  }

  /**
   * Returns the settings of the character as the game reads them.
   *
   * @param rig the lights, and the occluders that shade them
   */
  static VnStagePreset characterStage(SubjectGrade grade, List<TintZone> zones, VnStagePreset rig,
      VnStagePreset.SubjectMaterial material) {
    return new VnStagePreset("", "", "", "", null, rig.getLights(), rig.getOccluders(),
        zones.stream().map(TintZone::toPreset).toList(), material, grade.toPreset());
  }

  /** Where the character is drawn on the canvas, in pixels. Lights are placed relative to the canvas. */
  record CharacterRenderContext(
      double canvasWidth,
      double canvasHeight,
      double drawX,
      double drawY,
      double drawWidth,
      double drawHeight
  ) {}

  /** The size of the image to compute, and whether it is a preview or one made while dragging. */
  record TintRasterSpec(
      int outputWidth,
      int outputHeight,
      boolean preview,
      boolean interaction
  ) {}

  /** The tint of the whole character, in the ranges of the studio's sliders. */
  record SubjectGrade(Color color, double strength, double saturation, double contrast) {
    /** The same grade with the units used by the game. */
    VnStagePreset.SubjectGrade toPreset() {
      return new VnStagePreset.SubjectGrade(LightingValues.colorToHex(color), strength / 100, saturation / 100,
          contrast / 100);
    }
  }

  /**
   * Draws the character with its grade, then the zones in order, then the lights, all like the game.
   *
   * @param source an image whose pixels can be read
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
