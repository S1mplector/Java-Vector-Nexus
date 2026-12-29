package com.jvn.fx.scene2d;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FxImageAdjustmentsTest {

  @Test
  void recognizesExactDimmingMatrixForGpuShader() {
    double[] matrix = brightnessMatrix(0.35);

    assertEquals(0.35, FxImageAdjustments.dimming(matrix), 0.0000001);
  }

  @Test
  void leavesExposureAndGeneralColorMatricesOnExactCpuFallback() {
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(brightnessMatrix(1.0))));
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(brightnessMatrix(1.2))));

    double[] tinted = brightnessMatrix(0.8);
    tinted[1] = 0.1;
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(tinted)));
  }

  @Test
  void rejectsMissingAndNonFiniteMatrices() {
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(null)));
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(new double[4])));

    double[] matrix = brightnessMatrix(0.5);
    matrix[0] = Double.NaN;
    assertTrue(Double.isNaN(FxImageAdjustments.dimming(matrix)));
  }

  private static double[] brightnessMatrix(double brightness) {
    return new double[] {
        brightness, 0.0, 0.0, 0.0, 0.0,
        0.0, brightness, 0.0, 0.0, 0.0,
        0.0, 0.0, brightness, 0.0, 0.0,
        0.0, 0.0, 0.0, 1.0, 0.0
    };
  }
}
