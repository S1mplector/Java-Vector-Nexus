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

/** Draws the choice menu and finds the choice under the mouse. */
final class VnChoiceRenderer {
  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;
  private final VnStyledText styledText;
  private final UnaryOperator<String> resolveText;
  private VnUiLayoutSpec layout;
  private VnUiAppearance ui;
  private RenderedBoundsListener boundsListener;

  VnChoiceRenderer(GraphicsContext gc, FxTextMetrics textMetrics, VnStyledText styledText,
                   UnaryOperator<String> resolveText) {
    this.gc = gc;
    this.textMetrics = textMetrics;
    this.styledText = styledText;
    this.resolveText = resolveText;
  }

  void setStyle(VnUiLayoutSpec layout, VnUiAppearance ui) {
    this.layout = layout;
    this.ui = ui;
  }

  void setRenderedBoundsListener(RenderedBoundsListener listener) {
    boundsListener = listener;
  }

  /** Draws the choices. A choice selected with the keyboard takes the highlight from the one under the mouse. */
  void render(List<Choice> choices, VnState state, double width, double height, int hoverIndex) {
    if (choices == null || choices.isEmpty()) return;
    ChoiceGeometry geo = computeChoiceGeometry(choices.size(), width, height);
    if (boundsListener != null) boundsListener.accept("Choices", geo.choiceX(), geo.startY(), geo.choiceWidth(), geo.choiceHeight(), 0, 0, width, height);

    int selectedIndex = state.getFocusedChoiceIndex();
    for (int i = 0; i < choices.size(); i++) {
      Choice choice = choices.get(i);
      double y = geo.startY() + i * (geo.choiceHeight() + geo.choiceGap());
      boolean enabled = choice.isEnabled() && choiceConditionSatisfied(choice, state);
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

  private static boolean choiceConditionSatisfied(Choice c, VnState state) {
    String cond = c.getCondition();
    if (cond == null || cond.isEmpty()) return true;
    String[] toks = cond.trim().split("\\s+");
    if (toks.length < 3) return true;
    Object lhs = null;
    if (toks.length >= 1) lhs = state != null ? state.getVariables().get(toks[0]) : null;
    String op = toks.length >= 2 ? toks[1] : "==";
    String rhsRaw = toks.length >= 3 ? toks[2] : "";
    Object rhs = parseScalar(rhsRaw);
    if (lhs instanceof Number ln && rhs instanceof Number rn) {
      double a = ln.doubleValue();
      double b = rn.doubleValue();
      if ("==".equals(op)) return a == b;
      if ("!=".equals(op)) return a != b;
      if (">".equals(op)) return a > b;
      if ("<".equals(op)) return a < b;
      if (">=".equals(op)) return a >= b;
      if ("<=".equals(op)) return a <= b;
      return false;
    }
    String a = lhs == null ? "" : lhs.toString();
    String b = rhs == null ? "" : rhs.toString();
    if ("==".equals(op)) return a.equals(b);
    if ("!=".equals(op)) return !a.equals(b);
    return false;
  }

  private static Object parseScalar(String s) {
    if (s == null) return "";
    String t = s.trim();
    if (t.equalsIgnoreCase("true")) return Boolean.TRUE;
    if (t.equalsIgnoreCase("false")) return Boolean.FALSE;
    try { if (t.contains(".")) return Double.parseDouble(t); else return Integer.parseInt(t); }
    catch (Exception ignored) { // reason: not a number; caller treats it as a string
    }
    return t;
  }

  private static Image firstNonNull(Image primary, Image fallback) {
    return primary != null ? primary : fallback;
  }

  private record ChoiceGeometry(double choiceX, double startY, double choiceWidth, double choiceHeight, double choiceGap) {}
}
