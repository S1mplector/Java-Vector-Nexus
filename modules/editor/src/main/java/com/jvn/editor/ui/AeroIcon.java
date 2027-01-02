package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;
import javafx.scene.CacheHint;
import javafx.scene.control.ButtonBase;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

public final class AeroIcon extends StackPane {
  public enum Kind {
    PROJECT, TRASH_BIN, STORY_MAP, INSPECTOR, DIAGNOSTICS, LABEL_FLOW, TIMELINE_OUTLINE, ASSETS,
    LAYOUT, STORYBOARD, LAYERS, IMAGE_ATTRIBUTES, LIGHTING, VERSION_CONTROL,
    PUPPETEER, SCRIPT_EDITOR, SETTINGS,
    NEW_PROJECT, OPEN_PROJECT, RUN, BUILD, REFRESH, ENTRY_SCRIPT, MANIFEST,
    README, DOCUMENTATION, REVEAL, ARROW_BACK, HELP, WHATS_NEW, NO_PROJECT,
    VNS_RUN_LABEL, VNS_RUN_CURSOR, VNS_RUN_ENTRY, VNS_SYMBOLS, VNS_SNIPPET, VNS_FIND,
    VNS_COMMANDS, VNS_WORD_WRAP, VNS_DIFF, VNS_DIAGNOSTICS, VNS_PREVIEW
  }

  private record Palette(Color top, Color bottom, Color edge) {}

  private final Kind kind;
  private final double iconSize;

  private AeroIcon(Kind kind, double size) {
    this.kind = kind == null ? Kind.PROJECT : kind;
    this.iconSize = clampSize(size);
    Region glyph = glyphFor(this.kind, iconSize);
    glyph.setMouseTransparent(true);

    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setPickOnBounds(false);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("jvn-aero-icon");
    getChildren().setAll(glyph);
    parentProperty().addListener((obs, oldParent, newParent) -> {
      if (newParent instanceof ButtonBase button) installButtonTreatment(button);
    });
  }

  public static AeroIcon of(Kind kind, double size) {
    return new AeroIcon(kind, size);
  }

  public static AeroIcon runProject(double size) {
    return of(Kind.RUN, size);
  }

  public static AeroIcon buildProject(double size) {
    return of(Kind.BUILD, size);
  }

  public Kind kind() {
    return kind;
  }

  public double iconSize() {
    return iconSize;
  }

  private void installButtonTreatment(ButtonBase button) {
    if (!button.getStyleClass().contains("aero-icon-button")) {
      button.getStyleClass().add("aero-icon-button");
    }
    button.hoverProperty().addListener((obs, wasHovered, hovered) -> updateButtonEffect(button, hovered));
    button.pressedProperty().addListener((obs, wasPressed, pressed) -> updateButtonEffect(button, button.isHover()));
    updateButtonEffect(button, button.isHover());
  }

  private void updateButtonEffect(ButtonBase button, boolean hovered) {
    if (button.isPressed()) {
      setScaleX(0.94);
      setScaleY(0.94);
      setEffect(new DropShadow(Math.max(3, iconSize * 0.16), paletteFor(kind).bottom()));
    } else if (hovered) {
      setScaleX(1.04);
      setScaleY(1.04);
      setEffect(new DropShadow(Math.max(7, iconSize * 0.34), paletteFor(kind).top()));
    } else {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(null);
    }
  }

  private static Region glyphFor(Kind kind, double size) {
    Region glyph = isSidebarPanelKind(kind) ? SidebarPanelArtwork.of(kind, size) : switch (kind) {
      case RUN -> CommandArtwork.of(CommandIcon.Kind.PLAY, size);
      case BUILD -> CommandArtwork.of(CommandIcon.Kind.BUILD, size);
      case REFRESH -> RefreshIcon.of(size);
      case HELP -> CommandArtwork.of(CommandIcon.Kind.HELP, size);
      case DOCUMENTATION -> CommandArtwork.of(CommandIcon.Kind.DOCUMENTATION, size);
      default -> WatercolorIcon.region(WatercolorIcon.key(kind), size);
    };
    glyph.setCache(true);
    glyph.setCacheHint(CacheHint.SPEED);
    return glyph;
  }

  private static boolean isSidebarPanelKind(Kind kind) {
    return switch (kind) {
      case PROJECT, TRASH_BIN, STORY_MAP, INSPECTOR, DIAGNOSTICS, LABEL_FLOW,
          TIMELINE_OUTLINE, ASSETS, LAYOUT, STORYBOARD, LAYERS, IMAGE_ATTRIBUTES,
          LIGHTING, VERSION_CONTROL, PUPPETEER, SCRIPT_EDITOR, SETTINGS -> true;
      default -> false;
    };
  }

  private static Palette paletteFor(Kind kind) {
    return switch (kind) {
      case PROJECT, OPEN_PROJECT, ASSETS, DOCUMENTATION, REVEAL ->
          palette("#ffe37a", "#b76a17", "#fff1b0");
      case TRASH_BIN -> palette("#d9e5ec", "#61717e", "#f5fbff");
      case STORY_MAP, STORYBOARD, RUN ->
          palette("#ffbd69", "#c5521c", "#ffe0a2");
      case INSPECTOR, SCRIPT_EDITOR, IMAGE_ATTRIBUTES ->
          palette("#79d8ff", "#2267ad", "#c9f2ff");
      case DIAGNOSTICS -> palette("#72ddff", "#19547a", "#dff8ff");
      case LABEL_FLOW, VERSION_CONTROL, ENTRY_SCRIPT, NEW_PROJECT ->
          palette("#8de8aa", "#26824e", "#d8ffe4");
      case VNS_RUN_LABEL ->
          palette("#75e8d6", "#1d8074", "#d4fff8");
      case VNS_RUN_CURSOR ->
          palette("#8bdfff", "#26689f", "#dff7ff");
      case VNS_RUN_ENTRY ->
          palette("#8de8aa", "#26824e", "#d8ffe4");
      case VNS_SYMBOLS ->
          palette("#79d8ff", "#2267ad", "#c9f2ff");
      case VNS_SNIPPET ->
          palette("#c4b4ff", "#6450a8", "#eee9ff");
      case VNS_FIND ->
          palette("#8bdfff", "#26689f", "#dff7ff");
      case VNS_COMMANDS ->
          palette("#b9c9f6", "#324f88", "#eef4ff");
      case VNS_WORD_WRAP ->
          palette("#b8d9ef", "#4a708b", "#eef8ff");
      case VNS_DIFF ->
          palette("#a5ecc2", "#28755a", "#e0fff0");
      case VNS_DIAGNOSTICS ->
          palette("#b8eaff", "#245c84", "#e9f9ff");
      case VNS_PREVIEW ->
          palette("#72ddff", "#19547a", "#dff8ff");
      case LAYOUT, LAYERS, MANIFEST, README, TIMELINE_OUTLINE ->
          palette("#b9c9d8", "#586b7e", "#edf6ff");
      case LIGHTING, PUPPETEER ->
          palette("#f7a9dc", "#9a478c", "#ffd9ef");
      case SETTINGS -> palette("#69e5ff", "#206aa6", "#eef6ff");
      case BUILD -> palette("#87e79a", "#2d873e", "#ddffe3");
      case REFRESH -> palette("#7edbff", "#2471b3", "#d7f5ff");
      case ARROW_BACK -> palette("#ffb55d", "#b74c15", "#ffe0b0");
      case HELP -> palette("#a9e5fb", "#235b82", "#f1fbff");
      case WHATS_NEW -> palette("#c5b6ff", "#5f449e", "#f0ebff");
      case NO_PROJECT -> palette("#d8e7f0", "#344b5c", "#edf8ff");
    };
  }

  private static Palette palette(String top, String bottom, String edge) {
    return new Palette(Color.web(top), Color.web(bottom), Color.web(edge));
  }

  private static double clampSize(double size) {
    if (!Double.isFinite(size)) return 24;
    return Math.max(14, Math.min(48, size));
  }
}
