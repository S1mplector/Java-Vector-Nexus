package com.jvn.hub;

import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.geom.AffineTransform;
import java.util.Locale;
import java.util.Properties;

import javax.swing.border.EmptyBorder;

import com.jvn.artwork.CommandIcon;

/** The Hub's size on this display: detecting a scale, the user's choice, and scaled fonts, gaps and icons. */
final class HubUiScale {
  private HubUiScale() {}

  static final int BASE_HUB_WIDTH = 640;
  static final int BASE_HUB_HEIGHT = 650;
  static final double MIN_UI_SCALE = 0.75;
  static final double MAX_UI_SCALE = 1.85;
  static final String UI_SCALE_KEY = "ui.scale";
  static {
    // Display detection initializes AWT. Register the process identity first.
    HubApplicationIcon.configureMacApplication();
  }

  static final HubDisplayProfile DISPLAY_PROFILE = HubDisplayProfile.detect();
  static double activeUiScale = initialUiScale();

  static int ui(int value) {
    if (value == 0) return 0;
    return Math.max(1, (int) Math.round(value * activeUiScale));
  }

  static float uiFont(float value) {
    return (float) (value * activeUiScale);
  }

  static float uiStroke(float value) {
    return (float) Math.max(1.0, value * activeUiScale);
  }

  static Dimension uiDimension(int width, int height) {
    return new Dimension(ui(width), ui(height));
  }

  static EmptyBorder uiPadding(int top, int left, int bottom, int right) {
    return new EmptyBorder(ui(top), ui(left), ui(bottom), ui(right));
  }

  static CommandIcon uiIcon(CommandIcon.Kind kind, int size) {
    return CommandIcon.of(kind, ui(size));
  }

  record HubDisplayProfile(
      double uiScale,
      int screenWidth,
      int screenHeight,
      int dpi,
      double deviceScale,
      boolean override) {

    static HubDisplayProfile detect() {
      double overrideScale = parseScaleOverride(System.getProperty("jvn.hub.uiScale"));
      if (!Double.isFinite(overrideScale)) overrideScale = parseScaleOverride(System.getenv("JVN_HUB_UI_SCALE"));
      if (Double.isFinite(overrideScale)) {
        return new HubDisplayProfile(clampScale(overrideScale), 0, 0, 0, 1.0, true);
      }

      int screenWidth = 0;
      int screenHeight = 0;
      int dpi = 96;
      double deviceScale = 1.0;
      try {
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        GraphicsDevice device = environment.getDefaultScreenDevice();
        GraphicsConfiguration configuration = device.getDefaultConfiguration();
        Rectangle bounds = configuration.getBounds();
        screenWidth = Math.max(0, bounds.width);
        screenHeight = Math.max(0, bounds.height);
        AffineTransform transform = configuration.getDefaultTransform();
        deviceScale = Math.max(Math.abs(transform.getScaleX()), Math.abs(transform.getScaleY()));
      } catch (Exception ignored) {
        // Headless or unusual desktop environments fall back to a normal 1x hub.
      }
      try {
        dpi = Toolkit.getDefaultToolkit().getScreenResolution();
      } catch (Exception ignored) {
        // Some containerized desktops do not expose DPI to AWT.
      }

      double scale = automaticScaleForDisplay(screenWidth, screenHeight, dpi);
      return new HubDisplayProfile(scale, screenWidth, screenHeight, dpi, deviceScale, false);
    }

    private static double parseScaleOverride(String raw) {
      if (raw == null || raw.isBlank()) return Double.NaN;
      try {
        double parsed = Double.parseDouble(raw.trim());
        return Double.isFinite(parsed) && parsed > 0.0 ? parsed : Double.NaN;
      } catch (NumberFormatException ignored) {
        return Double.NaN;
      }
    }

    static double clampScale(double value) {
      return Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, value));
    }
  }

  static double automaticScaleForDisplay(int screenWidth, int screenHeight, int dpi) {
      int longSide = Math.max(screenWidth, screenHeight);
      int shortSide = screenWidth > 0 && screenHeight > 0 ? Math.min(screenWidth, screenHeight) : 0;
      double resolutionScale = 1.0;
      if (longSide >= 3800 || shortSide >= 2100) {
        resolutionScale = 1.45;
      } else if (longSide >= 3200 || shortSide >= 1800) {
        resolutionScale = 1.32;
      } else if (longSide >= 2800 || shortSide >= 1600) {
        resolutionScale = 1.20;
      }

      double dpiScale = 1.0;
      if (dpi >= 216) {
        dpiScale = 1.50;
      } else if (dpi >= 168) {
        dpiScale = 1.35;
      } else if (dpi >= 132) {
        dpiScale = 1.20;
      }

      // Swing already renders in logical coordinates on HiDPI displays. Applying the
      // graphics transform again makes Retina windows roughly 1.5x too large.
      double scale = Math.max(resolutionScale, dpiScale);
      if (screenWidth > 0 && screenHeight > 0) {
        double widthCap = (screenWidth * 0.82) / BASE_HUB_WIDTH;
        double heightCap = (screenHeight * 0.82) / BASE_HUB_HEIGHT;
        double screenCap = Math.max(1.0, Math.min(widthCap, heightCap));
        scale = Math.min(scale, screenCap);
      }
      return HubDisplayProfile.clampScale(scale);
  }

  static double currentUiScale() {
    return activeUiScale;
  }

  static Dimension hubSizeForScale(double scale) {
    double bounded = HubDisplayProfile.clampScale(scale);
    return new Dimension(
        (int) Math.round(BASE_HUB_WIDTH * bounded),
        (int) Math.round(BASE_HUB_HEIGHT * bounded));
  }

  static String displayScaleSummary() {
    return String.format(Locale.ROOT, "Hub UI scale %.2fx", activeUiScale);
  }

  static String displayScaleDetails() {
    if (DISPLAY_PROFILE.override()) {
      return "Manual override from jvn.hub.uiScale or JVN_HUB_UI_SCALE.";
    }
    String screen = DISPLAY_PROFILE.screenWidth() > 0 && DISPLAY_PROFILE.screenHeight() > 0
        ? DISPLAY_PROFILE.screenWidth() + "x" + DISPLAY_PROFILE.screenHeight()
        : "unknown";
    String dpi = DISPLAY_PROFILE.dpi() > 0 ? Integer.toString(DISPLAY_PROFILE.dpi()) : "unknown";
    return "screen=" + screen
        + "; dpi=" + dpi
        + "; deviceScale=" + String.format(Locale.ROOT, "%.2f", DISPLAY_PROFILE.deviceScale());
  }

  static double initialUiScale() {
    if (DISPLAY_PROFILE.override()) return DISPLAY_PROFILE.uiScale();
    Properties properties = HubUiState.loadUiState();
    String value = properties.getProperty(UI_SCALE_KEY, "auto").trim();
    if (value.equalsIgnoreCase("auto")) return DISPLAY_PROFILE.uiScale();
    try {
      return HubDisplayProfile.clampScale(Double.parseDouble(value));
    } catch (NumberFormatException ignored) {
      return DISPLAY_PROFILE.uiScale();
    }
  }

  static boolean automaticUiScaleSelected() {
    if (DISPLAY_PROFILE.override()) return false;
    return HubUiState.loadUiState().getProperty(UI_SCALE_KEY, "auto").trim().equalsIgnoreCase("auto");
  }

  static double parseCustomUiScale(String rawValue) {
    if (rawValue == null || rawValue.isBlank()) return Double.NaN;
    String value = rawValue.trim().replace(" ", "");
    boolean percent = value.endsWith("%");
    if (percent) value = value.substring(0, value.length() - 1);
    if (value.indexOf(',') >= 0 && value.indexOf('.') < 0) value = value.replace(',', '.');
    try {
      double parsed = Double.parseDouble(value);
      if (!Double.isFinite(parsed)) return Double.NaN;
      double scale = percent || parsed > MAX_UI_SCALE ? parsed / 100.0 : parsed;
      return scale >= MIN_UI_SCALE && scale <= MAX_UI_SCALE ? scale : Double.NaN;
    } catch (NumberFormatException ignored) {
      return Double.NaN;
    }
  }
}
