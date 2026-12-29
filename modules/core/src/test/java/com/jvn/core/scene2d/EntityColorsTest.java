package com.jvn.core.scene2d;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests the colors that scenes and stories read from an entity. */
class EntityColorsTest {
  private final double[] matrix = new double[EntityColors.MATRIX_LENGTH];

  @Test
  void unchangedEntityHasNoColors() {
    assertFalse(EntityColors.read(new Entity2D(), matrix));
  }

  @Test
  void brightnessChangesColorsButNotAlpha() {
    Entity2D entity = new Entity2D();
    entity.setBrightness(2);
    entity.setColorMatrixValue(4, 0.1);
    entity.setColorMatrixValue(19, 0.3);
    assertTrue(EntityColors.read(entity, matrix));
    assertArrayEquals(new double[] {2, 0, 0, 0, 0.2, 0, 2, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 1, 0.3}, matrix, 1e-9);
  }

  @Test
  void combinedMatrixAppliesTheFirstOneFirst() {
    double[] addRed = new Entity2D().getColorMatrix();
    addRed[4] = 0.5;
    double[] redToGreen = new Entity2D().getColorMatrix();
    redToGreen[5] = 1;
    double[] expected = addRed.clone();
    expected[5] = 1;
    expected[9] = 0.5;
    assertArrayEquals(expected, EntityColors.combine(addRed, redToGreen), 1e-9);
  }
}
