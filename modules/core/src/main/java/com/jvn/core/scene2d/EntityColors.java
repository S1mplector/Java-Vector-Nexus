package com.jvn.core.scene2d;

/** The colors an entity is drawn with. Scenes and stories share this, so that they look the same. */
public final class EntityColors {
  /** Number of values in a color matrix: four rows for red, green, blue and alpha with five columns each. */
  public static final int MATRIX_LENGTH = 20;
  private static final double EPSILON = 1e-9;

  private EntityColors() {}

  /**
   * Reads the entity's color matrix with its brightness applied.
   *
   * @param out receives the {@link #MATRIX_LENGTH} values; unchanged if the result is false
   * @return false if the entity keeps the colors of its picture
   */
  public static boolean read(Entity2D entity, double[] out) {
    double brightness = entity.getBrightness();
    boolean brightnessChanges = Math.abs(brightness - 1.0) > EPSILON;
    if (!brightnessChanges && !entity.hasNonIdentityColorMatrix()) return false;
    entity.getColorMatrix(out);
    if (brightnessChanges) {
      double factor = Double.isFinite(brightness) ? Math.max(0.0, brightness) : 1.0;
      // The first three rows are red, green and blue. Alpha keeps its values.
      for (int i = 0; i < 15; i++) out[i] *= factor;
    }
    return true;
  }

  /** Returns the matrix that has the effect of {@code first} followed by {@code second}. */
  public static double[] combine(double[] first, double[] second) {
    double[] result = new double[MATRIX_LENGTH];
    for (int row = 0; row < 4; row++) {
      for (int column = 0; column < 5; column++) {
        double value = column == 4 ? second[row * 5 + 4] : 0.0;
        for (int k = 0; k < 4; k++) value += second[row * 5 + k] * first[k * 5 + column];
        result[row * 5 + column] = value;
      }
    }
    return result;
  }
}
