package com.jvn.editor.ui;

import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.fx.scene2d.FxBlitter2D;
import com.jvn.fx.vn.VnStageLightingSupport;

/**
 * The background of a Puppeteer scene, drawn with the colors and lights of a stage preset. It stays an ordinary
 * sprite, so it can be selected, moved and animated in the timeline like any other background.
 */
public final class PuppeteerStagePlate extends Sprite2D {
  private final VnStagePreset stage;

  /**
   * Creates the background.
   *
   * @param path image or video
   * @param width width in the scene
   * @param height height in the scene
   * @param stage preset whose lighting is applied
   */
  public PuppeteerStagePlate(String path, double width, double height, VnStagePreset stage) {
    super(path, width, height);
    this.stage = stage;
  }

  /**
   * Draws the image with the lighting of the preset. The lit picture is computed once for each preset and size
   * and then kept by the blitter. Videos, and images drawn with another blitter than the one for JavaFX, are
   * drawn without lighting.
   */
  @Override
  protected void drawLayer(Blitter2D blitter, String path, double dx, double dy) {
    String lower = path.toLowerCase(java.util.Locale.ROOT);
    if (blitter instanceof FxBlitter2D fx && !lower.endsWith(".mp4") && !lower.endsWith(".mov")) {
      double width = getWidth(), height = getHeight();
      String variant = stage.getCacheToken() + "|" + Math.round(width) + "x" + Math.round(height);
      fx.drawImageVariant(path, variant, source -> VnStageLightingSupport.renderBackgroundPreview(source, stage, width, height),
          dx, dy, width, height);
    } else {
      super.drawLayer(blitter, path, dx, dy);
    }
  }
}
