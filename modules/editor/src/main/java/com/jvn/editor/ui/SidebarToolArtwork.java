package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

final class SidebarToolArtwork {
  private SidebarToolArtwork() {}

  static Pane of(String key) {
    Pane art = WatercolorIcon.region(key, 20);
    art.getStyleClass().add("jvn-sidebar-tool-bespoke-artwork");
    art.setEffect(new DropShadow(1.7, 0, 0.85, Color.rgb(0, 0, 0, 0.82)));
    art.setCache(true);
    art.setCacheHint(CacheHint.SPEED);
    return art;
  }
}
