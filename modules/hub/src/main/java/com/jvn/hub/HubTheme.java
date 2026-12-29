package com.jvn.hub;

import java.awt.Color;
import java.awt.LinearGradientPaint;

/** The Graphite Aero palette shared by the Hub and its dialogs, and how its colors are mixed. */
final class HubTheme {
  private HubTheme() {}

  // Graphite Aero palette shared by the Hub and its dialogs.
  static final Color BG             = Color.decode("#101010");
  static final Color BG_TOP         = Color.decode("#2a2a2a");
  static final Color BG_BOTTOM      = Color.decode("#1e1e1e");
  static final Color PANEL_BG              = Color.decode("#212121");
  static final Color PANEL_BG_TOP          = Color.decode("#3c3c3c");
  static final Color HOVER_BG       = Color.decode("#303030");
  static final Color PRESSED_BG     = Color.decode("#303030");
  static final Color BORDER_NEUTRAL        = Color.decode("#5b5b5b");
  static final Color SELECTION_BG          = Color.decode("#494949");
  static final Color FOCUS_RING            = Color.decode("#b1b1b1");
  static final Color TEXT_PRIMARY   = Color.decode("#f0f0f0");
  static final Color TEXT_MUTED     = Color.decode("#9a9a9a");
  static final Color TEXT_SOFT      = Color.decode("#c5c5c5");
  /** High-contrast neutral for emphasis (version tag, dates, running-task state). */
  static final Color ACCENT_NEUTRAL = Color.decode("#c2c2c2");
  static final Color ACCENT_GREEN   = Color.decode("#7ed39a");
  static final Color ACCENT_DEV     = Color.decode("#8cc5ff");
  static final Color ACCENT_RENDER  = Color.decode("#c58cff");
  static final Color ACCENT_TOOLS   = Color.decode("#68c7d8");
  static final Color ACCENT_SAFE    = Color.decode("#ffd166");
  static final Color ACCENT_ERROR   = Color.decode("#f38ba8");
  static final Color ACCENT_MAINTENANCE = Color.decode("#ff9933");
  static final Color LOG_TEXT       = Color.decode("#cfcfcf");

  /** Mixes the color with white. {@code amount} is from 0 to 1. */
  static Color lighten(Color color, float amount) {
    float t = Math.max(0f, Math.min(1f, amount));
    int r = Math.round(color.getRed() + (255 - color.getRed()) * t);
    int g = Math.round(color.getGreen() + (255 - color.getGreen()) * t);
    int b = Math.round(color.getBlue() + (255 - color.getBlue()) * t);
    return new Color(r, g, b, color.getAlpha());
  }

  /** Returns the glossy gradient of buttons and headers, from top to bottom, for a control of this height. */
  static LinearGradientPaint chromePaint(int height, Color upper, Color lower) {
    return new LinearGradientPaint(0f, 0f, 0f, Math.max(1f, height),
        new float[] {0f, 0.47f, 0.51f, 1f},
        new Color[] {lighten(upper, 0.07f), upper, lower, lighten(lower, 0.035f)});
  }

  /** Returns the color with another opacity, from 0 to 1. */
  static Color alpha(Color color, float alpha) {
    return new Color(
        color.getRed(),
        color.getGreen(),
        color.getBlue(),
        Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f));
  }
}
