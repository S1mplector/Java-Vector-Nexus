package com.jvn.core.scene2d;

/**
 * An entity that shows an image. It can show the whole image, a part of it (see {@link #region}), or several
 * images on top of each other, whose paths are separated by {@code |}, as in {@code base.png | eyes_happy.png}.
 *
 * <p>The origin of the entity is a fraction of the sprite's size: 0.5 and 1 put the middle of the bottom edge
 * at the entity's position. The image is always stretched to the size of the sprite.
 *
 * @see SpriteAnimation2D
 * @see SpriteSheet
 * @see SpriteAtlas
 */
public class Sprite2D extends Entity2D {

  /** Asset path for the image (or pipe-separated composite layers). */
  private String imagePath;

  /** Display width in logical pixels. */
  private double width;

  /** Display height in logical pixels. */
  private double height;

  /** Opacity multiplier for this sprite [0.0, 1.0]. */
  private double alpha = 1.0;

  /** Whether to draw a sub-region of the image instead of the full image. */
  private boolean useRegion = false;

  /** Source-region coordinates within the texture (used when {@link #useRegion} is true). */
  private double sx, sy, sw, sh;

  /**
   * Construct a sprite that draws the full image at the given display size.
   *
   * @param imagePath asset path (classpath or filesystem)
   * @param width     display width in logical pixels
   * @param height    display height in logical pixels
   */
  public Sprite2D(String imagePath, double width, double height) {
    this.imagePath = imagePath;
    this.width = width;
    this.height = height;
  }

  /**
   * Configure this sprite to draw a rectangular sub-region of an image.
   * Used for sprite-sheet / texture-atlas slicing.
   *
   * @param imagePath asset path
   * @param sx source X within the texture
   * @param sy source Y within the texture
   * @param sw source width
   * @param sh source height
   * @param dw display width
   * @param dh display height
   * @return this sprite for chaining
   */
  public Sprite2D region(String imagePath, double sx, double sy, double sw, double sh, double dw, double dh) {
    this.imagePath = imagePath;
    this.useRegion = true;
    this.sx = sx; this.sy = sy; this.sw = sw; this.sh = sh;
    this.width = dw; this.height = dh;
    return this;
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Accessors
  // ──────────────────────────────────────────────────────────────────────────

  /** @param a opacity [0.0 = invisible, 1.0 = fully opaque] */
  public void setAlpha(double a) { this.alpha = a; }

  /** @return current opacity */
  public double getAlpha() { return alpha; }

  /** @return current image asset path */
  public String getImagePath() { return imagePath; }

  /** @param path new image asset path */
  public void setImagePath(String path) { this.imagePath = path; }

  /** @return display width in logical pixels */
  public double getWidth() { return width; }

  /** @return display height in logical pixels */
  public double getHeight() { return height; }

  /**
   * Resize the sprite's display dimensions.
   *
   * @param w new width
   * @param h new height
   */
  public void setSize(double w, double h) { this.width = w; this.height = h; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Rendering
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Draw the sprite image (or region / composite layers) using the blitter.
   *
   * <p>The draw position is offset by {@code (-originX * width, -originY * height)}
   * so that the sprite's origin acts as the pivot for the inherited transform.</p>
   */
  @Override
  public void render(Blitter2D b) {
    if (imagePath == null) return;
    b.push();
    if (alpha != 1.0) b.setGlobalAlpha(alpha);
    double dx = -originX * width;
    double dy = -originY * height;
    if (useRegion) {
      b.drawImageRegion(imagePath, sx, sy, sw, sh, dx, dy, width, height);
    } else if (imagePath.indexOf('|') >= 0) {
      // Layer syntax: pathA | pathB | pathC (all rendered at the same transform).
      for (String layer : imagePath.split("\\|")) {
        String path = layer == null ? "" : layer.trim();
        if (!path.isEmpty()) {
          drawLayer(b, path, dx, dy);
        }
      }
    } else {
      drawLayer(b, imagePath, dx, dy);
    }
    b.pop();
  }

  /** Draws a full-image layer inside the sprite's transform and opacity state. */
  protected void drawLayer(Blitter2D blitter, String path, double dx, double dy) {
    blitter.drawImage(path, dx, dy, width, height);
  }
}
