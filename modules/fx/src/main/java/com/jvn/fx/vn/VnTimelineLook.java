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
 * Draws pictures with the blur, brightness and color matrix that timelines gave a layer, its groups and its character.
 * Pictures without any of these are drawn directly.
 */
final class VnTimelineLook {
  /** Pictures compare by identity. */
  private record RecoloredPicture(Image source, List<Double> matrix) {}

  private final GraphicsContext gc;
  private final double[] scratch = new double[EntityColors.MATRIX_LENGTH];
  /** What changes the picture that is drawn next, in the order in which it applies. */
  private final List<Entity2D> active = new ArrayList<>();
  // Recolored pictures are kept as long as every frame uses them.
  private Map<RecoloredPicture, Image> usedLastFrame = new HashMap<>();
  private Map<RecoloredPicture, Image> usedThisFrame = new HashMap<>();

  /** Creates a look that draws onto a canvas. */
  VnTimelineLook(GraphicsContext gc) {
    this.gc = gc;
  }

  /** Releases recolored pictures that the frame did not use. */
  void endFrame() {
    Map<RecoloredPicture, Image> unused = usedLastFrame;
    usedLastFrame = usedThisFrame;
    usedThisFrame = unused;
    usedThisFrame.clear();
  }

  /** Releases all recolored pictures. */
  void clear() {
    usedLastFrame.clear();
    usedThisFrame.clear();
    active.clear();
  }

  /** Adds what an entity changes. Entities added later apply to the result of the earlier ones. */
  void add(Entity2D entity) {
    if (changesPicture(entity)) active.add(entity);
  }

  /** Forgets the added entities. */
  void reset() {
    active.clear();
  }

  /** Whether an entity has blur, brightness or colors that a picture has to be drawn with. */
  static boolean changesPicture(Entity2D entity) {
    return entity.getBlurRadius() > 0.0 || entity.getBrightness() != 1.0 || entity.hasNonIdentityColorMatrix();
  }

  /** Draws the picture with the changes of the added entities. */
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

  /** Returns the picture in other colors, from the last frame if it was the same there. */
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
