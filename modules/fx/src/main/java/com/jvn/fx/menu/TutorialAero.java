package com.jvn.fx.menu;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.*;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;

/**
 * Draws the bright sky with bubbles and the title in the glass style of the guided tutorial.
 *
 * <p>The sky is computed once, at a fixed size, and then only scaled, because its many soft gradients are too
 * slow to draw in every frame. {@link MenuRenderer} keeps one instance. For use on the JavaFX thread.
 */
final class TutorialAero {
  private Image sky;

  /**
   * Creates a color stop of a gradient.
   *
   * @param t position from 0 to 1
   */
  private static Stop stop(double t, String color) { return new Stop(t, Color.web(color)); }

  /** Creates a gradient from top to bottom. */
  private static LinearGradient vertical(double y, double height, Stop... stops) {
    return new LinearGradient(0, y, 0, y + height, false, CycleMethod.NO_CYCLE, stops);
  }

  /**
   * Draws the sky so that it covers the whole area. Where the shape of the area differs, the sky is cut off
   * instead of distorted. The first call paints it.
   */
  void backdrop(GraphicsContext gc, double w, double h) {
    if (sky == null) {
      Canvas canvas = new Canvas(1920, 1080);
      var g = canvas.getGraphicsContext2D();
      g.scale(2, 2);
      paintSky(g);
      sky = canvas.snapshot(null, null);
    }
    double scale = Math.max(w / sky.getWidth(), h / sky.getHeight());
    gc.drawImage(sky, (w - sky.getWidth() * scale) / 2, (h - sky.getHeight() * scale) / 2,
        sky.getWidth() * scale, sky.getHeight() * scale);
  }

  /** Paints the sky into an image of 1920 by 1080 pixels. */
  private static void paintSky(GraphicsContext g) {
    g.setFill(vertical(0, 540, stop(0, "#2865a9"), stop(.30, "#73bdea"), stop(.62, "#e2fbff"),
        stop(.78, "#9dd9f3"), stop(1, "#2365a7")));
    g.fillRect(0, 0, 960, 540);
    g.setFill(new RadialGradient(0, 0, 283, 64, 542, false, CycleMethod.NO_CYCLE,
        stop(0, "#ffffffeb"), stop(.24, "#d4faffaa"), stop(1, "#a9ffff00")));
    g.fillRect(0, 0, 960, 540);
    for (int i = 0; i < 22; i++) {
      double a = i * .285;
      g.setFill(Color.rgb(255,255,255, .06));
      g.fillPolygon(new double[]{283, 283 + 850 * Math.cos(a), 283 + 850 * Math.cos(a + .075)},
          new double[]{64, 64 + 850 * Math.sin(a), 64 + 850 * Math.sin(a + .075)}, 3);
    }
    // Overlapping, backlit waves leave a bright, quiet area behind the title.
    for (int i = 0; i < 3; i++) {
      g.save();
      if (i == 1) { g.translate(960, 0); g.scale(-1, 1); }
      g.translate(0, 48 * i);
      g.beginPath();
      g.moveTo(-20, 219);
      g.bezierCurveTo(215, 538, 661, 229, 980, 377);
      g.lineTo(980, 590); g.lineTo(-20, 590); g.closePath();
      g.setFill(vertical(260, 220, stop(0, "#f4ffffd4"), stop(.24, "#52cee780"),
          stop(.59, "#297cd380"), stop(1, "#123c8800")));
      g.fill();
      g.setStroke(Color.web("#ffffffcb")); g.setLineWidth(1.4); g.stroke();
      for (int line = 0; line < 13; line++) {
        g.beginPath(); g.moveTo(-20, 187 + line * 4);
        g.bezierCurveTo(228, 519 + line, 661, 252 - line * 5, 980, 345 + line * 6);
        g.setStroke(Color.web("#ffffff66")); g.setLineWidth(.55); g.stroke();
      }
      g.restore();
    }
    var random = new java.util.Random(35);
    for (int i = 0; i < 110; i++) {
      double x = random.nextDouble() * 960, y = 260 + random.nextDouble() * 290;
      double r = 1 + Math.pow(random.nextDouble(), 5) * 14;
      g.setFill(Color.rgb(255, 255, 255, random.nextDouble() * .48));
      g.fillOval(x, y, r, r);
    }
    for (double[] b : new double[][]{{43,153,49},{116,204,17},{93,116,9},{172,82,22},
        {793,119,36},{854,65,12},{910,240,64},{837,274,14},{732,191,8},
        {43,477,19},{880,493,31},{163,502,9}}) bubble(g, b[0], b[1], b[2]);
  }

  /** Paints one bubble with its highlight. */
  private static void bubble(GraphicsContext g, double x, double y, double r) {
    g.save();
    g.translate(x, y); g.scale(r, r);
    g.setFill(new RadialGradient(0, 0, 0, -.05, 1.06, false, CycleMethod.NO_CYCLE,
        stop(0, "#ffffff04"), stop(.72, "#408dcc20"), stop(.91, "#94edff61"), stop(1, "#ffffffee")));
    g.fillOval(-1, -1, 2, 2);
    g.setStroke(Color.web("#e8ffffcc")); g.setLineWidth(.026); g.strokeOval(-1,-1,2,2);
    g.rotate(-26);
    g.setFill(vertical(-.93, .7, stop(0, "#ffffffff"), stop(1, "#ffffff00")));
    g.fillOval(-.64, -.92, 1.28, .66);
    g.setStroke(Color.web("#ffffffbf")); g.setLineWidth(.055);
    g.strokeArc(-.89, -.89, 1.78, 1.78, 238, 83, ArcType.OPEN);
    g.restore();
  }

  /** Draws the title at the left edge, with a dark outline and a gradient like shiny enamel. */
  static void title(GraphicsContext g, Font font, String text) {
    double size = font.getSize(), baseline = size * 1.15;
    g.setFont(font);
    g.setFill(Color.web("#17478045"));
    g.fillText(text, 16, baseline + size * .06);
    g.setLineWidth(Math.max(2, size * .06));
    g.setStroke(Color.web("#f6ffff"));
    g.strokeText(text, 16, baseline);
    g.setLineWidth(Math.max(1, size * .023));
    g.setStroke(Color.web("#144a7d"));
    g.strokeText(text, 16, baseline);
    g.setFill(vertical(baseline - size * .73, size * .74, stop(0, "#ffffff"), stop(.42, "#afd9f5"),
        stop(.48, "#e7faff"), stop(.51, "#2165a7"), stop(.83, "#3589c4"), stop(1, "#94e7ff")));
    g.fillText(text, 16, baseline);
  }
}
