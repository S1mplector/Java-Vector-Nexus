package com.jvn.editor.ui;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.stage.VnStagePreset;

import javafx.scene.paint.Color;

/** Text forms of single values in the Scene Lighting Studio's files and fields: colors, numbers, blend modes, bounds. */
final class LightingValues {
  private LightingValues() {}

  static final String[] BLEND_MODES = {
      "Normal",
      "Multiply",
      "Screen",
      "Overlay",
      "Soft Light",
      "Hard Light",
      "Color Dodge",
      "Color Burn",
      "Difference",
      "Exclusion",
      "Lighten",
      "Darken",
      "Add",
      "Subtract"
  };

  static String colorToHex(Color color) {
    Color c = color == null ? Color.WHITE : color;
    int r = (int) Math.round(Scalars.clampPreferMin(c.getRed(), 0.0, 1.0) * 255.0);
    int g = (int) Math.round(Scalars.clampPreferMin(c.getGreen(), 0.0, 1.0) * 255.0);
    int b = (int) Math.round(Scalars.clampPreferMin(c.getBlue(), 0.0, 1.0) * 255.0);
    return String.format(Locale.ROOT, "#%02X%02X%02X", r, g, b);
  }

  static Color parseColor(String raw, Color fallback) {
    String value = ImageToolSupport.trimPath(raw);
    if (value.isBlank()) return fallback == null ? Color.WHITE : fallback;
    try {
      return Color.web(value);
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return fallback == null ? Color.WHITE : fallback;
    }
  }

  static String canonicalBlendMode(String raw, String fallback) {
    String mode = ImageToolSupport.trimPath(raw);
    if (!mode.isBlank()) {
      for (String candidate : BLEND_MODES) {
        if (candidate.equalsIgnoreCase(mode)) return candidate;
      }
    }
    String fb = ImageToolSupport.trimPath(fallback);
    if (!fb.isBlank()) {
      for (String candidate : BLEND_MODES) {
        if (candidate.equalsIgnoreCase(fb)) return candidate;
      }
    }
    return BLEND_MODES[0];
  }

  static String formatDouble(double value) {
    return String.format(Locale.ROOT, "%.4f", value);
  }

  static String formatNormalized(double value) {
    return String.format(Locale.ROOT, "%.3f", value);
  }

  static String framingString(VnStagePreset.ShadowFraming framing, double units) {
    if (framing == null) return "";
    return formatNormalized(framing.offsetX() * units) + "," + formatNormalized(framing.offsetY() * units) + ","
        + formatNormalized(framing.scaleX() * units) + "," + formatNormalized(framing.scaleY() * units) + ","
        + formatNormalized(framing.angle());
  }

  static String floorContactsString(List<Double> contacts, double scale) {
    return contacts.stream().map(value -> formatNormalized(value * scale)).collect(java.util.stream.Collectors.joining(","));
  }

  static String boundsString(VnStagePreset.Bounds bounds, double units) {
    return formatNormalized(bounds.x() * units) + "," + formatNormalized(bounds.y() * units) + ","
        + formatNormalized(bounds.width() * units) + "," + formatNormalized(bounds.height() * units);
  }

  static double[] parsePercentVector(String input) {
    double[] values = Stream.of(input.split(",")).map(String::strip).mapToDouble(Double::parseDouble).toArray();
    if (values.length != 4 || java.util.Arrays.stream(values).anyMatch(value -> !Double.isFinite(value))) {
      throw new IllegalArgumentException("Expected four percentages");
    }
    for (int i = 0; i < values.length; i++) values[i] /= 100;
    return values;
  }

  static String groundProjectionString(VnStagePreset.GroundProjection ground, double units) {
    return formatNormalized(ground.groundX() * units) + "," + formatNormalized(ground.groundY() * units) + ","
        + formatNormalized(ground.horizon() * units) + "," + formatNormalized(ground.strength() * units);
  }

  static double setupPercentage(String raw, double fallback) {
    double value = TextValues.parseFiniteDouble(raw, fallback);
    return Math.abs(value) <= 1 ? value * 100 : value;
  }

  static String escapeSetupValue(String value) {
    return Objects.toString(value, "").replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n");
  }
}
