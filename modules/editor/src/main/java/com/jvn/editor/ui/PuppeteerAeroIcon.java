package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.control.ButtonBase;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

/** Watercolor toolbar and panel icons for Puppeteer. */
public final class PuppeteerAeroIcon extends StackPane {
  /** What the button does. */
  public enum Kind {
    COPY, PASTE, HISTORY, DUPLICATE, ADD_ALL, SAVE_CLIP, LOAD_CLIP, CHARACTER_SLOT,
    PREVIOUS, NEXT, FOCUS, ZOOM_FIT, DISTRIBUTE, REVERSE, STRETCH, COMPRESS,
    RIPPLE, COMPACT_EXPORT,
    REWIND, PLAY, PAUSE, STOP, UNDO, REDO,
    FIT_DURATION, LOOP, LOOP_IN, LOOP_OUT, CLEAR,
    PRESET, SNAP, RUNTIME_PREVIEW, VIEWPORT_STABILIZE, AUTO_KEY,
    SNAP_GRID, SNAP_ENTITY, ORBIT, ORBIT_ALIGN, HELP,
    ADD_AUDIO_CUE, ADD_EXPRESSION_CUE, MANAGE_EVENTS,
    SYNC, REGISTER, RECORD_GIF, COPY_CODE, VERIFY
  }

  private final Kind kind;
  private final double iconSize;

  private PuppeteerAeroIcon(Kind kind, double requestedSize) {
    this.kind = kind == null ? Kind.COPY : kind;
    this.iconSize = Math.max(18, Math.min(28, requestedSize));
    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("puppeteer-aero-icon");
    Region object = this.kind == Kind.SYNC ? RefreshIcon.explorer(iconSize)
        : artwork(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), iconSize);
    object.getStyleClass().add("jvn-puppeteer-bespoke-shell");
    getChildren().setAll(object);
    Color glow = glowFor(this.kind);
    parentProperty().addListener((observable, oldParent, newParent) -> {
      if (newParent instanceof ButtonBase button) installButtonTreatment(button, glow);
    });
  }

  /** Painted artwork for authoring controls and the virtualized entity list. */
  public static Region artwork(String name, double size) {
    Region icon = "refresh".equals(name) ? RefreshIcon.explorer(size)
        : new StackPane(WatercolorIcon.view(name, size));
    icon.setMouseTransparent(true);
    icon.getStyleClass().add("puppeteer-icon-" + name);
    return icon;
  }

  /** Creates an icon with 23 pixels. */
  public static PuppeteerAeroIcon of(Kind kind) {
    return new PuppeteerAeroIcon(kind, 23);
  }

  /**
   * Creates an icon.
   *
   * @param kind what the button does; {@code null} means {@code COPY}
   * @param size width and height in pixels, limited to 18 through 28
   */
  public static PuppeteerAeroIcon of(Kind kind, double size) {
    return new PuppeteerAeroIcon(kind, size);
  }

  public Kind kind() { return kind; }

  /** Returns the width and height in pixels after limiting. */
  public double iconSize() { return iconSize; }

  private void installButtonTreatment(ButtonBase button, Color glow) {
    if (!button.getStyleClass().contains("puppeteer-aero-button")) {
      button.getStyleClass().add("puppeteer-aero-button");
    }
    button.hoverProperty().addListener((obs, before, hovered) -> updateEffect(button, glow));
    button.pressedProperty().addListener((obs, before, pressed) -> updateEffect(button, glow));
    updateEffect(button, glow);
  }

  private void updateEffect(ButtonBase button, Color glow) {
    if (button.isPressed()) {
      setScaleX(0.92);
      setScaleY(0.92);
      setEffect(new DropShadow(iconSize * 0.16, glow));
    } else if (button.isHover()) {
      setScaleX(1.07);
      setScaleY(1.07);
      setEffect(new DropShadow(iconSize * 0.36, glow));
    } else {
      setScaleX(1);
      setScaleY(1);
      setEffect(null);
    }
  }

  private static Color glowFor(Kind kind) {
    return switch (kind) {
      case ADD_ALL, SAVE_CLIP, LOAD_CLIP, PLAY, REGISTER, ADD_AUDIO_CUE, ADD_EXPRESSION_CUE, VERIFY ->
          Color.web("#62e2a2");
      case PREVIOUS, NEXT, FOCUS, ZOOM_FIT, REWIND, UNDO, REDO, SYNC, COPY_CODE,
          VIEWPORT_STABILIZE -> Color.web("#62c8ff");
      case DISTRIBUTE, REVERSE, STRETCH, COMPRESS -> Color.web("#ac8cff");
      case RIPPLE, COMPACT_EXPORT, PAUSE, LOOP, LOOP_IN, LOOP_OUT, PRESET ->
          Color.web("#ffc04f");
      case RUNTIME_PREVIEW, ORBIT, ORBIT_ALIGN -> Color.web("#b98cff");
      case STOP, CLEAR, AUTO_KEY, RECORD_GIF -> Color.web("#ff716d");
      default -> Color.web("#a9d7f5");
    };
  }
}
