package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/**
 * Icons for the buttons and messages of the version control tool. An icon grows and glows while the mouse is
 * over the button in which it is placed.
 */
public final class VersionControlIcon extends Pane {
  /** What the button does or the message means. */
  public enum Kind {
    CHECK_ONLINE,
    PULL,
    PUSH,
    FORCE_PULL,
    FORCE_PUSH,
    SNAPSHOT,
    SHELVE,
    RESTORE_SHELF,
    STAGE,
    UNSTAGE,
    DISCARD,
    DIFF,
    NEW_BRANCH,
    BRANCH,
    INITIALIZE,
    SETUP,
    WARNING,
    GUIDE_UP,
    CLOSE
  }

  private final Kind kind;
  private final double iconSize;
  private final Color glow;

  private VersionControlIcon(Kind requestedKind, double requestedSize) {
    kind = requestedKind == null ? Kind.CHECK_ONLINE : requestedKind;
    iconSize = Math.max(14, Math.min(28, requestedSize));
    glow = glowFor(kind);

    setMinSize(iconSize, iconSize);
    setPrefSize(iconSize, iconSize);
    setMaxSize(iconSize, iconSize);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().addAll("jvn-fx-icon", "jvn-vcs-aero-icon");
    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), iconSize));
    IconButtonGlow.install(this, iconSize, glow);
  }

  /** Creates an icon with 20 pixels. */
  public static VersionControlIcon of(Kind kind) {
    return of(kind, 20);
  }

  /**
   * Creates an icon.
   *
   * @param kind the icon; {@code null} means {@code CHECK_ONLINE}
   * @param size width and height in pixels, limited to 14 through 28
   */
  public static VersionControlIcon of(Kind kind, double size) {
    return new VersionControlIcon(kind, size);
  }

  public Kind kind() {
    return kind;
  }

  /** Returns the width and height in pixels after limiting. */
  public double iconSize() {
    return iconSize;
  }

  /** Returns the color of the glow. Commands that may lose work have a red one. */
  private static Color glowFor(Kind kind) {
    return switch (kind) {
      case CHECK_ONLINE, DIFF, SETUP, GUIDE_UP -> Color.web("#63c9f2");
      case PUSH, SNAPSHOT, STAGE, NEW_BRANCH, INITIALIZE -> Color.web("#68d66f");
      case PULL, RESTORE_SHELF, UNSTAGE, WARNING -> Color.web("#efbb55");
      case FORCE_PULL, FORCE_PUSH, DISCARD, CLOSE -> Color.web("#e65d77");
      case SHELVE, BRANCH -> Color.web("#a78ce5");
    };
  }
}
