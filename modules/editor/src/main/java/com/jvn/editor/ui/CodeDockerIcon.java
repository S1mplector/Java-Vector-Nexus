package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;

/**
 * Icons for the buttons above the code in Puppeteer. All have the same size, and clicks go through them to the
 * button.
 */
public final class CodeDockerIcon extends Pane {
  /** What the button does. */
  public enum Kind {
    COPY_CODE,
    REGENERATE,
    STAGE_PREVIEW,
    COMMIT,
    ROLLBACK,
    DIAGNOSTICS
  }

  private static final double SIZE = 22.0;
  private final Kind kind;

  private CodeDockerIcon(Kind kind) {
    this.kind = kind == null ? Kind.COPY_CODE : kind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().add("code-docker-command-icon");

    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), SIZE));
  }

  /** Creates an icon. {@code null} gives the one for copying. */
  public static CodeDockerIcon of(Kind kind) {
    return new CodeDockerIcon(kind);
  }

  public Kind kind() {
    return kind;
  }
}
