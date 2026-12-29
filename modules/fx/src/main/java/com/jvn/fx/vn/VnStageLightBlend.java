package com.jvn.fx.vn;

import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import javafx.scene.effect.BlendMode;

/**
 * Canvas equivalent of the stage light's raster blend mode. Lights in backgrounds and characters are calculated
 * pixel by pixel, but those that lie above the artwork are drawn on the canvas, which has blend modes of its
 * own.
 */
public final class VnStageLightBlend {
  private VnStageLightBlend() {}

  /**
   * Returns the JavaFX blend mode for a light.
   *
   * @param blend blend mode of the light
   * @return the matching mode. Physical light has no equivalent and is drawn normally.
   */
  public static BlendMode canvasMode(LightBlend blend) {
    return switch (blend) {
      case PHYSICAL, NORMAL -> BlendMode.SRC_OVER;
      case ADD -> BlendMode.ADD;
      case SCREEN -> BlendMode.SCREEN;
      case MULTIPLY -> BlendMode.MULTIPLY;
      case OVERLAY -> BlendMode.OVERLAY;
      case SOFT_LIGHT -> BlendMode.SOFT_LIGHT;
    };
  }
}
