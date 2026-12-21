package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.layout.StackPane;

/** Small Aero-style glyphs for the editor's shared notices and report actions. */
final class DialogIcon extends StackPane {
  enum Kind { ERROR, WARNING, INFO, REPORT, COPY, CLOSE }

  private DialogIcon(Kind kind, double size) {
    CommandIcon.Kind command = switch (kind) {
      case ERROR -> CommandIcon.Kind.ERROR;
      case WARNING -> CommandIcon.Kind.WARNING;
      case INFO -> CommandIcon.Kind.ABOUT;
      case REPORT -> CommandIcon.Kind.DOCUMENT;
      case COPY -> CommandIcon.Kind.COPY;
      case CLOSE -> CommandIcon.Kind.CLOSE;
    };
    getChildren().setAll(CommandArtwork.of(command, size));
    getStyleClass().addAll("editor-notice-icon",
        "editor-notice-icon-" + kind.name().toLowerCase(java.util.Locale.ROOT));
    setMinSize(size, size);
    setPrefSize(size, size);
    setMaxSize(size, size);
    setMouseTransparent(true);
  }

  static DialogIcon of(Kind kind, double size) {
    return new DialogIcon(kind, size);
  }
}
