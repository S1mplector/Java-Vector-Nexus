package com.jvn.fx.menu;

import com.jvn.core.menu.MainMenuScene;
import com.jvn.fx.menu.MenuRenderer.Rect;
import com.jvn.fx.ui.ProjectFontResolver;
import com.jvn.fx.ui.RenderedBoundsListener;
import java.io.File;
import java.util.Locale;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** The tutorial's autumn title. Text and actions come from the project, separately from the scenery. */
final class WoodlandTitle {
  private WoodlandTitle() {}

  // Use one set of rectangles for the editor, keyboard focus, painting and pointer input.
  private static Rect row(MainMenuScene scene, int index, double w, double h) {
    var custom = MenuRenderer.explicitItemRect(scene.getItem(index), 0, w, h);
    if (custom != null) return custom;
    var layout = scene.getMenuLayout();
    double width = w * (layout == null ? .302 : layout.listWidthFactor());
    double x = w * (layout != null && layout.listXCenter() != null ? layout.listXCenter() : .798);
    double top = layout == null ? .352 : layout.listYStart();
    if (top <= 1) top *= h;
    double pitch = (layout == null ? 56 : layout.lineHeight()) * h / 720;
    pitch = Math.min(Math.max(1, pitch), Math.max(1, h * .95 - top) / Math.max(1, scene.getItemCount()));
    return new Rect(Math.clamp(x - width / 2, 0, w - width), top + index * pitch, width, pitch);
  }

  static int hover(MainMenuScene scene, double w, double h, double x, double y) {
    for (int i = 0; i < scene.getItemCount(); i++) {
      if (scene.isItemEnabled(i) && row(scene, i, w, h).contains(x, y)) return i;
    }
    return -1;
  }

  static void draw(GraphicsContext g, MainMenuScene scene, MenuTheme theme, File root,
                   double w, double h, double fontScale, RenderedBoundsListener listener) {
    if (w <= 0 || h <= 0) return;
    var layout = scene.getMenuLayout();
    double unit = Math.min(w / 1280, h / 720);
    double x = w * (layout != null && layout.titleX() != null ? layout.titleX() : .798);
    double y = layout != null && layout.titleY() != null ? layout.titleY() : .185;
    if (y <= 1) y *= h;
    double span = Math.min(w * .4, 432 * unit);
    Color blue = theme.getAccentColor();
    g.save();
    try {
      // Feather the paper behind the lettering so individual leaves cannot obscure thin strokes.
      g.save();
      g.translate(x, y + 15 * unit);
      g.scale(span * .78, 136 * unit);
      Color paper = Color.web("#fffaf0");
      g.setFill(new RadialGradient(0, 0, 0, 0, 1, false, CycleMethod.NO_CYCLE,
          new Stop(0, paper.deriveColor(0, 1, 1, .92)),
          new Stop(.56, paper.deriveColor(0, 1, 1, .82)),
          new Stop(1, Color.TRANSPARENT)));
      g.fillRect(-1, -1, 2, 2);
      g.restore();

      g.setTextAlign(TextAlignment.CENTER);
      g.setTextBaseline(VPos.CENTER);
      String title = scene.getDisplayTitle();
      g.setFill(theme.getTitleColor());
      g.setFont(ProjectFontResolver.resolve(root, theme.getTitleFontFamily(), FontWeight.LIGHT,
          theme.getTitleFontSize() * unit, "SansSerif"));
      g.fillText((title == null ? "Tutorial" : title).toUpperCase(Locale.ROOT), x, y, span * .94);
      if (listener != null) listener.accept("@title", x - span / 2, y - 40 * unit, span, 80 * unit, 0, 0, w, h);

      String subtitle = scene.getDisplaySubtitle();
      double lineY = y + 61 * unit;
      double gap = 0;
      if (subtitle != null && !subtitle.isBlank()) {
        // Use the interface font so version digits and prerelease suffixes stay legible.
        g.setFont(Font.font("SansSerif", 21 * unit));
        g.setFill(theme.getHintColor());
        g.fillText(subtitle, x, lineY, span * .44);
        gap = span * .25;
      }
      g.setFill(band(theme.getHintColor(), .65));
      if (gap == 0) {
        g.fillRect(x - span / 2, lineY, span, Math.max(1, unit));
      } else {
        g.fillRect(x - span / 2, lineY, span / 2 - gap, Math.max(1, unit));
        g.fillRect(x + gap, lineY, span / 2 - gap, Math.max(1, unit));
      }

      var labels = scene.getDisplayItems();
      for (int i = 0; i < scene.getItemCount(); i++) {
        Rect r = row(scene, i, w, h);
        if (listener != null) listener.accept(scene.getItem(i).id(), r.x(), r.y(), r.w(), r.h(), 0, 0, w, h);
        boolean enabled = scene.isItemEnabled(i);
        boolean selected = enabled && i == scene.getSelected();
        double cy = r.y() + r.h() / 2;
        double height = r.h() * .91;
        g.setFill(band(Color.WHITE, selected ? .96 : .79));
        g.fillRect(r.x(), cy - height / 2, r.w(), height);
        if (selected) {
          g.setFill(band(blue, .37));
          g.fillRect(r.x(), cy - height / 2, r.w(), height);
          g.setFill(band(Color.WHITE, .48));
          g.fillRect(r.x(), cy - height / 2, r.w(), height * .44);
          g.setFill(band(blue, .82));
          g.fillRect(r.x(), cy + height / 2 - unit, r.w(), unit);
          leaf(g, r.x() + r.w() * .068, cy, Math.min(1.05 * unit, height / 38), blue);
        }
        g.setFont(ProjectFontResolver.resolve(root, theme.getItemFontFamily(), FontWeight.NORMAL,
            Math.min(theme.getItemFontSize() * unit * fontScale, height * .82), "SansSerif"));
        g.setFill(!enabled ? theme.getItemColor().deriveColor(0, .35, 1, .52)
            : selected ? theme.getItemSelectedColor() : theme.getItemColor());
        g.fillText(labels[i], r.x() + r.w() / 2, cy, r.w() * .75);
      }
    } finally {
      g.restore();
    }
  }

  private static LinearGradient band(Color color, double opacity) {
    Color edge = color.deriveColor(0, 1, 1, 0);
    Color center = color.deriveColor(0, 1, 1, opacity);
    return new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
        new Stop(0, edge), new Stop(.2, center), new Stop(.8, center), new Stop(1, edge));
  }

  /** Small glass maple leaf beside the active label. */
  private static void leaf(GraphicsContext g, double x, double y, double scale, Color blue) {
    g.save();
    g.translate(x, y);
    g.scale(scale, scale);
    g.rotate(30);
    g.setStroke(blue.darker());
    g.setLineWidth(1.2);
    g.strokeLine(0, 3, 0, 16);
    g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
        new Stop(0, Color.web("#c8fbff")), new Stop(.48, blue.brighter()),
        new Stop(.54, blue), new Stop(1, blue.darker())));
    g.beginPath();
    g.appendSVGPath("M0 -16 L4 -4 L11 -10 L8 0 L15 -2 L8 5 L11 8 L1 7 L0 10 L-1 7 L-11 8 L-8 5 L-15 -2 L-8 0 L-11 -10 L-4 -4 Z");
    g.fill();
    g.stroke();
    g.setStroke(Color.web("#eeffff"));
    g.setLineWidth(.9);
    g.strokeLine(0, -11, 0, 7);
    g.strokeLine(-7, -5, 0, 5);
    g.strokeLine(7, -5, 0, 5);
    g.restore();
  }
}
