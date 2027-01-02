package com.jvn.fx.vn;

import com.jvn.fx.ui.PaintedIcons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * A tiny extruded arrow, projected onto the existing canvas with painted faces. It can replace the
 * usual sign that the player may continue; a story chooses it with the variable {@code ui.continueIndicator}.
 */
final class SpinningArrow {
  /** Corners of the arrow in pixels around its center. */
  private static final double[][] OUTLINE = {{-12,-5},{2,-5},{2,-12},{15,0},{2,12},{2,5},{-12,5}};
  /** A side of the arrow after projection, with its average depth. Higher depths are closer to the viewer. */
  private record Face(double[] x, double[] y, double depth, Color color) {}
  private SpinningArrow() {}

  /**
   * Draws the arrow. It makes one turn around its vertical axis in three seconds.
   *
   * @param gc context to draw on; its state is restored afterwards
   * @param x horizontal center in pixels
   * @param y vertical center in pixels
   * @param millis animation time in milliseconds
   * @param still whether to show it at a fixed angle, for players who want less motion
   */
  static void draw(GraphicsContext gc, double x, double y, long millis, boolean still) {
    double angle = still ? .4 : millis * Math.PI / 1500;
    double cos = Math.cos(angle), sin = Math.sin(angle);
    double[][] points = new double[14][3];
    for (int i = 0; i < 14; i++) {
      double[] p = OUTLINE[i % 7]; double z = i < 7 ? -3 : 3;
      double rx = p[0] * cos + z * sin, rz = -p[0] * sin + z * cos;
      double perspective = 90 / (90 - rz);
      points[i] = new double[]{x + rx * perspective, y + p[1] * perspective, rz};
    }
    List<Face> faces = new ArrayList<>(9);
    faces.add(face(points, new int[]{0,1,2,3,4,5,6}, Color.web("#d7c5f1").deriveColor(0, 1, .85 + .15 * Math.abs(cos), 1)));
    faces.add(face(points, new int[]{7,8,9,10,11,12,13}, Color.web("#f5edff").deriveColor(0, 1, .85 + .15 * Math.abs(cos), 1)));
    for (int i = 0; i < 7; i++) {
      int next = (i + 1) % 7;
      faces.add(face(points, new int[]{i,next,next+7,i+7}, Color.web("#89749f").deriveColor(0, 1, .8 + .2 * Math.abs(sin), 1)));
    }
    faces.sort(Comparator.comparingDouble(Face::depth));
    gc.save(); gc.setLineWidth(.6); gc.setStroke(Color.web("#776487"));
    for (Face face : faces) {
      int count = face.x().length;
      gc.setFill(face.color());
      gc.fillPolygon(face.x(), face.y(), count);
      if (count == OUTLINE.length) {
        // The start and tip reverse order as the arrow turns. Follow the projected face.
        double left = (face.x()[0] + face.x()[6]) / 2;
        double width = face.x()[3] - left;
        if (Math.abs(width) > .5) {
          gc.save();
          gc.beginPath();
          gc.moveTo(face.x()[0], face.y()[0]);
          for (int i = 1; i < count; i++) gc.lineTo(face.x()[i], face.y()[i]);
          gc.closePath();
          gc.clip();
          gc.translate(left, y);
          gc.scale(width / 27, 1);
          gc.drawImage(PaintedIcons.image("arrow-right"), -3, -15, 33, 30);
          gc.restore();
        }
      }
      gc.strokePolygon(face.x(), face.y(), count);
    }
    gc.restore();
  }

  /**
   * Collects the corners of one side and works out its depth.
   *
   * @param points projected corners with their depth
   * @param indices corners that belong to the side, in order
   */
  private static Face face(double[][] points, int[] indices, Color color) {
    double[] x = new double[indices.length], y = new double[indices.length]; double depth = 0;
    for (int i = 0; i < indices.length; i++) { double[] point = points[indices[i]]; x[i] = point[0]; y[i] = point[1]; depth += point[2]; }
    return new Face(x, y, depth / indices.length, color);
  }
}
