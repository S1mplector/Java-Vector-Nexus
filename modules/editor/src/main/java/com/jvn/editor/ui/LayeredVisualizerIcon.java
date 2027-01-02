package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;

/** Watercolor icons for Layered Image Visualizer commands, each on a 22-pixel grid. */
public final class LayeredVisualizerIcon extends Pane {
  /**
   * The commands that have an icon. {@code REFRESH_ERROR} replaces {@code REFRESH_SET} after a scan has failed,
   * and the names with {@code AS} ask for a file.
   */
  public enum Kind {
    REFRESH_SET,
    REFRESH_ERROR,
    NEW_SET,
    LOAD_PRESET,
    DELETE_PRESET,
    SAVE_PRESET,
    CHOOSE_FOLDER,
    REVEAL_FOLDER,
    COPY_CHARPRESET,
    SAVE_CHARPRESET,
    CHARPRESET_AS,
    EXPORT_BUNDLE,
    EXPORT_PNG,
    PNG_AS,
    SAVE_SETUP,
    SETUP_AS,
    IMPORT_SETUP,
    RANDOMIZE,
    DEFAULTS,
    CLEAR_LAYERS,
    PREVIOUS_VARIANT,
    NEXT_VARIANT,
    RESET_VIEW,
    FULLSCREEN,
    EXIT_FULLSCREEN,
    HIDE_CONTROLS,
    SHOW_CONTROLS
  }

  private static final double SIZE = 22.0;

  private final Kind kind;

  /**
   * Builds the artwork.
   *
   * @param requestedKind command to show; {@code null} means {@link Kind#REFRESH_SET}
   */
  private LayeredVisualizerIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.REFRESH_SET : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("layered-visualizer-command-icon");

    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), SIZE));
  }

  /**
   * Creates a new icon for a command.
   *
   * @param kind command to show; {@code null} means {@link Kind#REFRESH_SET}
   */
  public static LayeredVisualizerIcon of(Kind kind) {
    return new LayeredVisualizerIcon(kind);
  }

  /** Returns the command that the icon shows. */
  public Kind kind() {
    return kind;
  }
}
