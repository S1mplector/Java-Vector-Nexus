package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ToggleButton;

/** Watercolor artwork for the runtime window command strip. */
public final class RuntimeConsoleIcon extends Pane {
  public enum Kind {
    RUN,
    STOP,
    CLEAR,
    COPY,
    BUILD_OUTPUT,
    AUTO_SCROLL,
    WORD_WRAP,
    LAUNCH_OPTIONS
  }

  private static final double SIZE = 24.0;
  private final Kind kind;

  private RuntimeConsoleIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.RUN : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("runtime-console-command-icon");

    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), SIZE));
  }

  public static RuntimeConsoleIcon of(Kind kind) {
    return new RuntimeConsoleIcon(kind);
  }

  public Kind kind() {
    return kind;
  }

  /**
   * Applies the same icon-owned hover/press treatment used by welcome-chip Aero icons.
   * The surrounding JavaFX button remains visually transparent.
   */
  public void installButtonTreatment(ButtonBase button) {
    if (button == null) return;
    if (!button.getStyleClass().contains("runtime-console-aero-button")) {
      button.getStyleClass().add("runtime-console-aero-button");
    }
    button.hoverProperty().addListener((obs, wasHovered, hovered) -> updateButtonEffect(button));
    button.pressedProperty().addListener((obs, wasPressed, pressed) -> updateButtonEffect(button));
    if (button instanceof ToggleButton toggle) {
      toggle.selectedProperty().addListener((obs, wasSelected, selected) -> updateButtonEffect(button));
    }
    updateButtonEffect(button);
  }

  private void updateButtonEffect(ButtonBase button) {
    Color accent = accentFor(kind);
    boolean selected = button instanceof ToggleButton toggle && toggle.isSelected();
    if (button.isPressed()) {
      setScaleX(0.94);
      setScaleY(0.94);
      setEffect(new DropShadow(4.0, accent.deriveColor(0, 0.85, 0.9, 0.72)));
    } else if (button.isHover()) {
      setScaleX(1.06);
      setScaleY(1.06);
      setEffect(new DropShadow(9.0, accent.deriveColor(0, 1.08, 1.15, 0.92)));
    } else if (selected) {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(new DropShadow(6.0, accent.deriveColor(0, 0.95, 1.05, 0.72)));
    } else {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(null);
    }
  }

  private static Color accentFor(Kind kind) {
    return switch (kind) {
      case RUN -> Color.web("#75e69e");
      case STOP -> Color.web("#f294ac");
      case CLEAR -> Color.web("#79c7e9");
      case COPY, BUILD_OUTPUT, WORD_WRAP -> Color.web("#9ad9ff");
      case AUTO_SCROLL -> Color.web("#70e0c0");
      case LAUNCH_OPTIONS -> Color.web("#f3b963");
    };
  }
}
