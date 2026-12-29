package com.jvn.editor.ui;

import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;

/**
 * Creates tooltips with headings, lists and emphasized words from a short text. Use a plain {@code Tooltip} for
 * text without formatting.
 */
public final class EditorTooltip {
  private EditorTooltip() {}

  /**
   * Creates a tooltip from a text in the format of {@link HelpText}. It is at most 320 pixels wide. The
   * tooltip's own text is the one without formatting.
   *
   * @param source the text; {@code null} gives an empty tooltip
   */
  public static Tooltip rich(String source) {
    HelpText.Rendered rendered = HelpText.render(source);
    VBox content = rendered.view();
    content.setPrefWidth(Math.min(320, content.prefWidth(-1)));
    Tooltip tooltip = new Tooltip(rendered.text());
    tooltip.getStyleClass().add("editor-rich-tooltip");
    tooltip.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
    tooltip.setGraphic(content);
    return tooltip;
  }
}
