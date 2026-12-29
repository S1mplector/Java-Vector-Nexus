package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnBoundsPolygons.clipToLocalPolygon;
import static com.jvn.fx.vn.VnBoundsPolygons.hasPolygon;
import static com.jvn.fx.vn.VnBoundsPolygons.strokeLocalPolygon;
import static com.jvn.fx.vn.VnStyledText.resolveAlignedTextX;

import java.util.List;
import java.util.function.UnaryOperator;

import com.jvn.core.math.Scalars;
import com.jvn.core.ui.BoundsPointCodec;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.fx.ui.AeroGlass;
import com.jvn.fx.ui.FxTextMetrics;
import com.jvn.fx.ui.RenderedBoundsListener;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Draws the choice menu and finds the choice under the mouse. Both use the same geometry, so a choice reacts
 * exactly where it is drawn.
 *
 * <p>A choice looks different when it is disabled, selected with the keyboard or under the mouse. It is drawn,
 * depending on the project's style, with a picture, as glass or as a colored box, and may have an outline that
 * isn't rectangular.
 */
final class VnChoiceRenderer {
  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;
  private final VnStyledText styledText;
  private final UnaryOperator<String> resolveText;
  private VnUiLayoutSpec layout;
  private VnUiAppearance ui;
  private RenderedBoundsListener boundsListener;

  /**
   * Creates a renderer. {@link #setStyle} must be called before it is used.
   *
   * @param gc context to draw on
   * @param textMetrics measures the texts
   * @param styledText used to align the texts
   * @param resolveText translates a text and fills in its variables
   */
  VnChoiceRenderer(GraphicsContext gc, FxTextMetrics textMetrics, VnStyledText styledText,
                   UnaryOperator<String> resolveText) {
    this.gc = gc;
    this.textMetrics = textMetrics;
    this.styledText = styledText;
    this.resolveText = resolveText;
  }

  /** Sets where the choices are and what they look like. */
  void setStyle(VnUiLayoutSpec layout, VnUiAppearance ui) {
    this.layout = layout;
    this.ui = ui;
  }

  /**
   * Sets who is told where the choices are drawn, or {@code null} for nobody. Only the first choice is
   * reported, because the others follow from it.
   */
  void setRenderedBoundsListener(RenderedBoundsListener listener) {
    boundsListener = listener;
  }

  /**
   * Draws the choices from top to bottom. A choice selected with the keyboard takes the highlight from the one
   * under the mouse, so that only one is highlighted at a time.
   *
   * @param choices choices to draw; nothing happens for {@code null} or an empty list
   * @param state current state, which knows the selected choice and which ones are available
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param hoverIndex index of the choice under the mouse, or -1
   */
  void render(List<Choice> choices, VnState state, double width, double height, int hoverIndex) {
    if (choices == null || choices.isEmpty()) return;
    ChoiceGeometry geo = computeChoiceGeometry(choices.size(), width, height);
    if (boundsListener != null) boundsListener.accept("Choices", geo.choiceX(), geo.startY(), geo.choiceWidth(), geo.choiceHeight(), 0, 0, width, height);

    int selectedIndex = state.getFocusedChoiceIndex();
    for (int i = 0; i < choices.size(); i++) {
      Choice choice = choices.get(i);
      double y = geo.startY() + i * (geo.choiceHeight() + geo.choiceGap());
      boolean enabled = state.isChoiceAvailable(choice);
      boolean selected = i == selectedIndex;
      boolean hovered = selectedIndex < 0 && i == hoverIndex;

      Image buttonImage = !enabled
          ? firstNonNull(ui.choiceButtonDisabledImage, ui.choiceButtonImage)
          : selected ? firstNonNull(ui.choiceButtonSelectedImage, ui.choiceButtonImage)
          : hovered ? firstNonNull(ui.choiceButtonHoverImage, ui.choiceButtonImage) : ui.choiceButtonImage;
      double radius = ui.choiceCornerRadius;
      boolean clipChoiceButton = hasPolygon(ui.choiceButtonBoundsPolygon);
      boolean glass = ui.glass && buttonImage == null && !clipChoiceButton;
      if (buttonImage != null) {
        if (clipChoiceButton) {
          gc.save();
          clipToLocalPolygon(gc, ui.choiceButtonBoundsPolygon, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
          gc.drawImage(buttonImage, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
          gc.restore();
        } else {
          gc.drawImage(buttonImage, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
        }
      } else if (glass) {
        gc.save();
        if (!enabled) gc.setGlobalAlpha(gc.getGlobalAlpha() * .58);
        ((selected || hovered) && enabled ? AeroGlass.FOCUSED : AeroGlass.BUTTON)
            .draw(gc, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight(), 8);
        gc.restore();
      } else {
        Color bg = !enabled ? ui.choiceDisabledColor : selected ? ui.choiceSelectedColor : hovered ? ui.choiceHoverColor : ui.choiceBgColor;
        if (clipChoiceButton) {
          gc.save();
          clipToLocalPolygon(gc, ui.choiceButtonBoundsPolygon, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
          gc.setFill(bg);
          gc.fillRect(geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
          gc.restore();
        } else {
          gc.setFill(bg);
          gc.fillRoundRect(geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight(), radius, radius);
        }
      }

      // Border
      Color borderColor = !enabled ? ui.choiceDisabledBorderColor : selected ? ui.choiceSelectedBorderColor : hovered ? ui.choiceHoverBorderColor : ui.choiceBorderColor;
      gc.setStroke(borderColor);
      gc.setLineWidth(ui.choiceBorderWidth);
      if (!glass) {
        if (clipChoiceButton) {
          strokeLocalPolygon(gc, ui.choiceButtonBoundsPolygon, geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight());
        } else {
          gc.strokeRoundRect(geo.choiceX(), y, geo.choiceWidth(), geo.choiceHeight(), radius, radius);
        }
      }

      // Text
      Color textColor = !enabled ? ui.choiceDisabledTextColor : selected ? ui.choiceSelectedTextColor : hovered ? ui.choiceHoverTextColor : ui.choiceTextColor;
      gc.setFill(textColor);
      gc.setFont(ui.choiceFont);
      String choiceText = resolveText.apply(choice.getText());
      double contentX = geo.choiceX() + layout.choiceTextXPadding();
      double contentWidth = Math.max(0, geo.choiceWidth() - layout.choiceTextXPadding() * 2);
      double textWidth = textMetrics.width(choiceText, ui.choiceFont);
      double textBaselineY = layout.choiceTextYAlign() >= 0.0
          ? styledText.resolvePaddedTextBaselineY(
              y,
              geo.choiceHeight(),
              layout.choiceTextTopPadding(),
              layout.choiceTextBottomPadding(),
              ui.choiceFont,
              layout.choiceTextYAlign())
          : y + geo.choiceHeight() / 2 + ui.choiceTextBaselineOffset;
      gc.fillText(
          choiceText,
          resolveAlignedTextX(contentX, contentWidth, textWidth, ui.choiceTextXAlign),
          textBaselineY
      );
    }
  }

  /**
   * Finds the choice at a point, within its outline if it has one. Disabled choices are found as well.
   *
   * @param choices choices that are shown; may be {@code null}
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @return index of the choice, or -1 if there is none
   */
  int hoveredIndex(List<Choice> choices, double width, double height, double mouseX, double mouseY) {
    if (choices == null || choices.isEmpty()) return -1;
    ChoiceGeometry geo = computeChoiceGeometry(choices.size(), width, height);

    for (int i = 0; i < choices.size(); i++) {
      double y = geo.startY() + i * (geo.choiceHeight() + geo.choiceGap());
      if (hasPolygon(ui.choiceButtonBoundsPolygon)) {
        if (BoundsPointCodec.containsInRect(
            ui.choiceButtonBoundsPolygon,
            geo.choiceX(),
            y,
            geo.choiceWidth(),
            geo.choiceHeight(),
            mouseX,
            mouseY
        )) return i;
      } else if (mouseX >= geo.choiceX() && mouseX <= geo.choiceX() + geo.choiceWidth()
          && mouseY >= y && mouseY <= y + geo.choiceHeight()) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Works out the position of the choices from the layout and keeps them within the scene. Without a vertical
   * position in the layout, they are centered.
   *
   * @param count how many choices there are
   */
  private ChoiceGeometry computeChoiceGeometry(int count, double width, double height) {
    double choiceHeight = Math.max(12, layout.choiceHeight());
    double choiceGap = Math.max(0, layout.choiceGap());
    double choiceWidth = Scalars.clampFinite(width * layout.choiceWidthFactor(), 20, width);
    double choiceX = width * layout.choiceXCenter() - choiceWidth / 2.0;
    choiceX = Scalars.clampFinite(choiceX, 0, Math.max(0, width - choiceWidth));
    double totalHeight = count * choiceHeight + Math.max(0, count - 1) * choiceGap;
    double startY = layout.choiceYStart() < 0
        ? (height - totalHeight) / 2.0
        : (height * layout.choiceYStart()) - totalHeight * layout.choiceYAnchor();
    startY = Scalars.clampFinite(startY, 0, Math.max(0, height - totalHeight));
    return new ChoiceGeometry(choiceX, startY, choiceWidth, choiceHeight, choiceGap);
  }

  /** Returns the first picture, or the second one if the first is missing. */
  private static Image firstNonNull(Image primary, Image fallback) {
    return primary != null ? primary : fallback;
  }

  /** Position and size of the first choice, and the distance between two choices. */
  private record ChoiceGeometry(double choiceX, double startY, double choiceWidth, double choiceHeight, double choiceGap) {}
}
