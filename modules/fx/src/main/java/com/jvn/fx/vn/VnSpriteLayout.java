package com.jvn.fx.vn;

import com.jvn.core.vn.VnCharacter;

/** Size and baseline of a character sprite. Pictures shaped like the screen fill it instead of using the character framing. */
record VnSpriteLayout(double width, double height, double baselineY, boolean canvasAligned) {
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

  static double characterScale(VnCharacter character) {
    if (character == null) return 1.0;
    return Math.max(0.1, Math.min(3.0, character.getScale()));
  }
}
