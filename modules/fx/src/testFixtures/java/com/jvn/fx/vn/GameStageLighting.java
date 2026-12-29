package com.jvn.fx.vn;

import com.jvn.core.vn.stage.VnStagePreset;
import javafx.scene.image.Image;

/** Gives tests of other modules the character lighting that {@link VnRenderer} uses in the game. */
public final class GameStageLighting {
  private GameStageLighting() {}

  /**
   * Returns a character as the game lights it, or {@code source} itself if the stage doesn't change it.
   *
   * @param tag the character's image tag, which decides whether the stage's grade and zones apply
   * @param x left edge of the character on the stage in pixels
   * @param y top edge of the character on the stage in pixels
   * @param normalMap direction of the surface at each point, or {@code null} for a flat one
   */
  public static Image character(Image source, String tag, double x, double y, double width, double height,
      double stageWidth, double stageHeight, VnStagePreset stage, Image normalMap) {
    return VnStageLightingSupport.buildLitCharacter(source, tag, x, y, width, height, stageWidth, stageHeight, stage,
        normalMap, new VnStageLightingSupport.CharacterRig(stage, stageWidth, stageHeight));
  }
}
