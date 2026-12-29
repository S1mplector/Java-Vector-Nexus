package com.jvn.fx.vn;

import com.jvn.core.vn.VnCharacter;

/**
 * Size and baseline of a character sprite.
 *
 * <p>There are two kinds of character pictures. A cut-out figure is scaled to a fraction of the scene's height
 * and stands on the baseline. A picture shaped like the screen already contains the figure at its intended
 * place, so it fills the scene and the character framing is ignored.
 *
 * @param width width in scene pixels
 * @param height height in scene pixels
 * @param baselineY where the bottom of the sprite is, as a fraction of the scene's height
 * @param canvasAligned whether the picture is shaped like the screen and fills it
 */
record VnSpriteLayout(double width, double height, double baselineY, boolean canvasAligned) {
  /**
   * Works out the layout of a sprite. The picture keeps its proportions.
   *
   * @param imageWidth width of the picture, or 0 if it couldn't be loaded. A placeholder is then half as wide
   *     as it is high.
   * @param imageHeight height of the picture, or 0 if it couldn't be loaded
   * @param viewportWidth width of the scene in pixels
   * @param viewportHeight height of the scene in pixels
   * @param characterHeightFactor height of a cut-out figure as a fraction of the scene's height
   * @param characterBaselineY baseline of a cut-out figure as a fraction of the scene's height
   * @param characterScale scale of this character, for both kinds of pictures; invalid values mean 1
   */
  static VnSpriteLayout resolve(
      double imageWidth,
      double imageHeight,
      double viewportWidth,
      double viewportHeight,
      double characterHeightFactor,
      double characterBaselineY,
      double characterScale
  ) {
    double safeViewportHeight = Math.max(1.0, viewportHeight);
    double safeScale = Double.isFinite(characterScale) && characterScale > 0.0 ? characterScale : 1.0;
    boolean canvasAligned = isCanvasAlignedSprite(imageWidth, imageHeight, viewportWidth, safeViewportHeight);
    double spriteHeight = safeViewportHeight
        * (canvasAligned ? 1.0 : characterHeightFactor)
        * safeScale;
    double spriteWidth = imageWidth > 0.0 && imageHeight > 0.0
        ? imageWidth * (spriteHeight / imageHeight)
        : spriteHeight * 0.5;
    double baselineY = canvasAligned ? 1.0 : characterBaselineY;
    return new VnSpriteLayout(spriteWidth, spriteHeight, baselineY, canvasAligned);
  }

  /** Returns whether a picture has the proportions of the scene, with a tolerance of 0.1 percent. */
  private static boolean isCanvasAlignedSprite(
      double imageWidth,
      double imageHeight,
      double viewportWidth,
      double viewportHeight
  ) {
    if (imageWidth <= 0.0 || imageHeight <= 0.0 || viewportWidth <= 0.0 || viewportHeight <= 0.0) {
      return false;
    }
    double imageAspect = imageWidth / imageHeight;
    double viewportAspect = viewportWidth / viewportHeight;
    return Math.abs(imageAspect - viewportAspect) <= Math.max(1e-6, viewportAspect * 0.001);
  }

  /**
   * Returns the scale that a character's definition asks for, limited to 0.1 through 3.
   *
   * @param character definition of the character, or {@code null} for a scale of 1
   */
  static double characterScale(VnCharacter character) {
    if (character == null) return 1.0;
    return Math.max(0.1, Math.min(3.0, character.getScale()));
  }
}
