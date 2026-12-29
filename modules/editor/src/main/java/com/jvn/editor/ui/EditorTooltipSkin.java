package com.jvn.editor.ui;

import javafx.scene.control.PopupControl;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.TooltipSkin;

/**
 * Limits the width of tooltips to 360 pixels, so that long texts are wrapped. A tooltip whose width was set in
 * the code keeps it. The style sheet {@code editor-aero.css} selects this class for tooltips, so no Java code
 * mentions it.
 */
public final class EditorTooltipSkin extends TooltipSkin {
  /** Creates the skin. JavaFX calls this when it shows a tooltip. */
  public EditorTooltipSkin(Tooltip tooltip) {
    super(tooltip);
    if (!tooltip.maxWidthProperty().isBound() && tooltip.getMaxWidth() == PopupControl.USE_COMPUTED_SIZE) {
      tooltip.setMaxWidth(360);
    }
  }
}
