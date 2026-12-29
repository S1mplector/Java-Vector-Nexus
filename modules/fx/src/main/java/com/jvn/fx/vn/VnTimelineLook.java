package com.jvn.fx.vn;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.EntityColors;
import com.jvn.fx.scene2d.FxImageAdjustments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.Effect;
import javafx.scene.image.Image;

/**
 * Draws pictures with the blur, brightness and color matrix that timelines gave a layer, its groups and its
 * character. Pictures without any of these are drawn directly.
 *
 * <p>For each picture, call {@link #reset()}, then {@link #add} for everything that affects it from the inside
 * to the outside, and then {@link #draw}. Changing the colors of a picture is slow, so the results are kept for
 * as long as consecutive frames need exactly the same ones.
 */
final class VnTimelineLook {
  /**
   * Identifies a recolored picture by its source and the values of the color matrix. Pictures compare by
   * identity.
   */
  private record RecoloredPicture(Image source, List<Double> matrix) {}

  private final GraphicsContext gc;
  private final double[] scratch = new double[EntityColors.MATRIX_LENGTH];
  /** What changes the picture that is drawn next, in the order in which it applies. */
  private final List<Entity2D> active = new ArrayList<>();
  // Recolored pictures are kept as long as every frame uses them.
  private Map<RecoloredPicture, Image> usedLastFrame = new HashMap<>();
  private Map<RecoloredPicture, Image> usedThisFrame = new HashMap<>();

  /**
   * Creates a look that draws onto a canvas.
   *
   * @param gc context to draw on
   */
  VnTimelineLook(GraphicsContext gc) {
    this.gc = gc;
  }

  /**
   * Ends the frame and releases recolored pictures that it did not use. Without this call, they are never
   * released.
   */
  void endFrame() {
    Map<RecoloredPicture, Image> unused = usedLastFrame;
    usedLastFrame = usedThisFrame;
    usedThisFrame = unused;
    usedThisFrame.clear();
  }

  /** Releases all recolored pictures, for example after the image files have changed. */
  void clear() {
    usedLastFrame.clear();
    usedThisFrame.clear();
    active.clear();
  }

  /**
   * Adds what an entity changes. Entities added later apply to the result of the earlier ones, so add a layer
   * before its group and the group before the character.
   *
   * @param entity entity with the values; one that changes nothing is ignored
   */
  void add(Entity2D entity) {
    if (changesPicture(entity)) active.add(entity);
  }

  /** Forgets the added entities. Recolored pictures are kept. */
  void reset() {
    active.clear();
  }

  /**
   * Returns whether an entity has blur, brightness or colors that a picture has to be drawn with. Position,
   * rotation, scale and opacity don't count.
   */
  static boolean changesPicture(Entity2D entity) {
    return entity.getBlurRadius() > 0.0 || entity.getBrightness() != 1.0 || entity.hasNonIdentityColorMatrix();
  }

  /**
   * Draws the picture with the changes of the added entities. The effect that was set on the canvas is restored
   * afterwards.
   *
   * <p>All blurs are combined into one and all colors into one matrix. A matrix that only makes the picture
   * darker is applied while drawing, which is much faster than recoloring the picture.
   *
   * @param picture picture to draw
   * @param box where to draw it
   */
  void draw(Image picture, VnSpriteBox box) {
    if (active.isEmpty()) {
      gc.drawImage(picture, box.x(), box.y(), box.width(), box.height());
      return;
    }
    double[] matrix = null;
    double blurSquared = 0.0;
    for (Entity2D entity : active) {
      if (EntityColors.read(entity, scratch)) {
        matrix = matrix == null ? scratch.clone() : EntityColors.combine(matrix, scratch);
      }
      // Blurring twice looks like blurring once with this radius.
      blurSquared += entity.getBlurRadius() * entity.getBlurRadius();
    }
    double dimming = FxImageAdjustments.dimming(matrix);
    Image drawn = matrix == null || !Double.isNaN(dimming) ? picture : recolored(picture, matrix);
    Effect before = gc.getEffect(null);
    gc.setEffect(FxImageAdjustments.effect(dimming, Math.sqrt(blurSquared)));
    gc.drawImage(drawn, box.x(), box.y(), box.width(), box.height());
    gc.setEffect(before);
  }

  /**
   * Returns the picture with its colors changed. The result of this frame or the last one is used if there is
   * one.
   */
  private Image recolored(Image picture, double[] matrix) {
    List<Double> values = new ArrayList<>(matrix.length);
    for (double value : matrix) values.add(value);
    RecoloredPicture key = new RecoloredPicture(picture, values);
    Image result = usedThisFrame.get(key);
    if (result == null) result = usedLastFrame.get(key);
    if (result == null) result = FxImageAdjustments.withColorMatrix(picture, matrix);
    usedThisFrame.put(key, result);
    return result;
  }
}
