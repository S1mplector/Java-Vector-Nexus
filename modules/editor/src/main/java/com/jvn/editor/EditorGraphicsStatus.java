package com.jvn.editor;

import com.jvn.core.diagnostics.GraphicsPipeline;
import java.util.Locale;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;

/** Tells the user whether JavaFX draws with the graphics card, and what to do if it doesn't. */
final class EditorGraphicsStatus {
  /**
   * What the status bar shows.
   *
   * @param hardwareAccelerated whether the graphics card is used
   * @param chipText short text for the status bar
   * @param tooltip explanation, with advice if the graphics card isn't used
   */
  record Snapshot(boolean hardwareAccelerated, String chipText, String tooltip) {}

  private EditorGraphicsStatus() {}

  /**
   * Returns the status of the running program. JavaFX must have been started, because only then is it known
   * which way of drawing it has chosen.
   */
  static Snapshot detect() {
    return classify(
        Platform.isSupported(ConditionalFeature.SCENE3D),
        GraphicsPipeline.requestedMode(),
        System.getProperty("os.name", ""));
  }

  /**
   * Decides what to show. Drawing in software is reported differently if the user has chosen it than if the
   * graphics card failed.
   *
   * @param hardwareFeaturesAvailable whether JavaFX offers 3D, which it only does with the graphics card
   * @param requestedMode setting of the user; {@code null} means automatic
   * @param operatingSystem name of the system, for advice that fits; may be {@code null}
   */
  static Snapshot classify(
      boolean hardwareFeaturesAvailable,
      GraphicsPipeline.Mode requestedMode,
      String operatingSystem) {
    GraphicsPipeline.Mode mode =
        requestedMode == null ? GraphicsPipeline.Mode.AUTO : requestedMode;
    if (hardwareFeaturesAvailable) {
      return new Snapshot(
          true,
          "GPU active",
          "JavaFX hardware rendering is active. " + GraphicsPipeline.statusText() + ".");
    }
    if (mode == GraphicsPipeline.Mode.SOFTWARE) {
      return new Snapshot(
          false,
          "GPU off",
          "JavaFX software rendering was selected in Editor Settings. "
              + "Choose Prefer GPU acceleration and restart JVN to enable hardware rendering.");
    }

    boolean linux = operatingSystem != null
        && operatingSystem.toLowerCase(Locale.ROOT).contains("linux");
    String recovery = linux
        ? " Verify `glxinfo -B` succeeds and restart after installing or updating GPU drivers."
        : " Verify the system graphics driver is installed and restart JVN.";
    return new Snapshot(
        false,
        "GPU fallback",
        "JavaFX hardware rendering is unavailable, so complex editor windows may be rendered "
            + "in software." + recovery);
  }
}
