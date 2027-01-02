package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;

/**
 * Icons for the buttons above the list of messages. All have the same size, and clicks go through them to the
 * button.
 */
public final class DiagnosticsToolbarIcon extends Pane {
  /** What the button does. */
  public enum Kind {
    RESCAN,
    OPEN,
    PREVIOUS,
    NEXT,
    COPY_REPORT,
    CLEAR_FILTER,
    SORT_LINE,
    SORT_SEVERITY
  }

  private static final double SIZE = 20.0;
  private final Kind kind;

  private DiagnosticsToolbarIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.RESCAN : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("vns-diagnostics-command-icon");

    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), SIZE));
  }

  /** Creates an icon. {@code null} gives the one for checking again. */
  public static DiagnosticsToolbarIcon of(Kind kind) {
    return new DiagnosticsToolbarIcon(kind);
  }

  public Kind kind() {
    return kind;
  }
}
