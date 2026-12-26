package com.jvn.fx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.junit.jupiter.api.Test;

class FxTextMetricsTest {

  @Test
  void measuresTextAndFontMetricsConsistently() {
    FxTextMetrics metrics = new FxTextMetrics();
    Font font = Font.font("SansSerif", 18);

    double widthA = metrics.width("Menu Entry", font);
    double widthB = metrics.width("Menu Entry", font);

    assertEquals(widthA, widthB);
    assertTrue(metrics.ascent(font) > 0.0);
    assertTrue(metrics.height(font) > 0.0);

    metrics.clear();

    assertEquals(widthA, metrics.width("Menu Entry", font));
  }

  @Test
  void creatingTheSameFontOnEveryFrameDoesNotFillTheCache() {
    FxTextMetrics metrics = new FxTextMetrics();
    double width = metrics.width("Save", Font.font("SansSerif", FontWeight.BOLD, 18));

    for (int frame = 0; frame < 500; frame++) {
      assertEquals(width, metrics.width("Save", Font.font("SansSerif", FontWeight.BOLD, 18)));
    }

    assertEquals(1, metrics.rememberedFonts());
  }

  @Test
  void fontsOfDifferentSizeOrWeightAreMeasuredSeparately() {
    FxTextMetrics metrics = new FxTextMetrics();
    double normal = metrics.width("Wide menu entry", Font.font("SansSerif", FontWeight.NORMAL, 18));
    double bold = metrics.width("Wide menu entry", Font.font("SansSerif", FontWeight.BOLD, 18));
    double large = metrics.width("Wide menu entry", Font.font("SansSerif", FontWeight.NORMAL, 36));

    assertTrue(bold > normal, "bold " + bold + ", normal " + normal);
    assertTrue(large > normal * 1.5, "large " + large + ", normal " + normal);
    assertEquals(3, metrics.rememberedFonts());
  }

  @Test
  void keepsMeasurementsOfALimitedNumberOfFonts() {
    FxTextMetrics metrics = new FxTextMetrics();
    for (int size = 1; size <= 300; size++) metrics.width("Text", Font.font("SansSerif", size));

    assertEquals(64, metrics.rememberedFonts());
  }
}
