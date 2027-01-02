package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;
import javafx.scene.layout.Pane;

final class SidebarPanelArtwork {
  private SidebarPanelArtwork() {}

  static Pane of(AeroIcon.Kind kind, double size) {
    Pane icon = switch (kind) {
      case DIAGNOSTICS -> CommandArtwork.of(CommandIcon.Kind.DIAGNOSTICS, size);
      case SETTINGS -> CommandArtwork.of(CommandIcon.Kind.OPTIONS, size);
      case TRASH_BIN -> CommandArtwork.of(CommandIcon.Kind.TRASH, size);
      default -> WatercolorIcon.region(WatercolorIcon.key(kind), size);
    };
    icon.getStyleClass().add("jvn-sidebar-panel-bespoke-artwork");
    return icon;
  }
}
