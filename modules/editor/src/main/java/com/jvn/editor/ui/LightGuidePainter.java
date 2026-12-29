package com.jvn.editor.ui;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

/**
 * Draws the handles, beams and footprints that show a light's position and direction in the lighting viewport.
 * They are aids for the author, not the light itself.
 *
 * <p>All coordinates and sizes are canvas pixels. A selected light is drawn stronger than the others. The
 * methods change the fill, stroke and line width of the canvas and don't restore them, so callers must set what
 * they need afterwards.
 */
final class LightGuidePainter {
  private LightGuidePainter() {}

  /**
   * Draws a diamond with an outline. The line width is the one that is set on the canvas.
   *
   * @param radius distance from the center to each corner
   */
  static void drawDiamondHandle(GraphicsContext g, double centerX, double centerY, double radius, Color fill, Color stroke) {
    double[] xs = {centerX, centerX + radius, centerX, centerX - radius};
    double[] ys = {centerY - radius, centerY, centerY + radius, centerY};
    g.setFill(fill);
    g.fillPolygon(xs, ys, 4);
    g.setStroke(stroke);
    g.strokePolygon(xs, ys, 4);
  }

  /**
   * Draws the handle at a light's source: a diamond with a ring and a soft glow in the light's color. The
   * opacity of {@code color} is ignored.
   *
   * @param radius distance from the center to the corners of the diamond. The glow reaches three times as far,
   *     or 3.8 times for a selected light.
   */
  static void drawEmitterHandle(GraphicsContext g,
                                        double centerX,
                                        double centerY,
                                        double radius,
                                        Color color,
                                        boolean selected) {
    double haloRadius = radius * (selected ? 3.8 : 3.0);
    g.setFill(new RadialGradient(
        0,
        0,
        centerX,
        centerY,
        haloRadius,
        false,
        CycleMethod.NO_CYCLE,
        new Stop(0.0, Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.42 : 0.28)),
        new Stop(0.48, Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.18 : 0.10)),
        new Stop(1.0, Color.color(color.getRed(), color.getGreen(), color.getBlue(), 0.0))
    ));
    g.fillOval(centerX - haloRadius, centerY - haloRadius, haloRadius * 2.0, haloRadius * 2.0);
    drawDiamondHandle(
        g,
        centerX,
        centerY,
        radius,
        Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.97 : 0.84),
        selected ? Color.WHITE : Color.color(1, 1, 1, 0.62));
    g.setStroke(Color.color(1, 1, 1, selected ? 0.34 : 0.18));
    g.setLineWidth(selected ? 1.5 : 1.0);
    g.strokeOval(centerX - radius * 1.15, centerY - radius * 1.15, radius * 2.3, radius * 2.3);
  }

  /**
   * Fills an outline with the light's color, which fades out from source to target, and draws its edge.
   *
   * @param xs horizontal positions of the corners
   * @param ys vertical positions of the corners, as many as in {@code xs}
   */
  static void fillBeamPolygon(GraphicsContext g,
                                      double sourceX,
                                      double sourceY,
                                      double targetX,
                                      double targetY,
                                      double[] xs,
                                      double[] ys,
                                      Color color,
                                      boolean selected) {
    g.setFill(new LinearGradient(
        sourceX,
        sourceY,
        targetX,
        targetY,
        false,
        CycleMethod.NO_CYCLE,
        new Stop(0.0, Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.24 : 0.14)),
        new Stop(0.58, Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.12 : 0.07)),
        new Stop(1.0, Color.color(color.getRed(), color.getGreen(), color.getBlue(), 0.0))
    ));
    g.fillPolygon(xs, ys, xs.length);
    g.setStroke(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.38 : 0.20));
    g.setLineWidth(selected ? 1.2 : 0.9);
    g.strokePolygon(xs, ys, xs.length);
  }

  /**
   * Draws a beam between source and target with a different width at each end. Draws nothing if both are at the
   * same point, because the beam then has no direction.
   *
   * @param startHalfWidth distance from the middle of the beam to its edge at the source
   * @param endHalfWidth distance from the middle of the beam to its edge at the target
   */
  static void drawBeam(GraphicsContext g,
                               double sourceX,
                               double sourceY,
                               double targetX,
                               double targetY,
                               double startHalfWidth,
                               double endHalfWidth,
                               Color color,
                               boolean selected) {
    double dx = targetX - sourceX;
    double dy = targetY - sourceY;
    double length = Math.hypot(dx, dy);
    if (length < 1e-6) return;
    double nx = dx / length;
    double ny = dy / length;
    double perpX = -ny;
    double perpY = nx;
    double[] xs = {
        sourceX + perpX * startHalfWidth,
        targetX + perpX * endHalfWidth,
        targetX - perpX * endHalfWidth,
        sourceX - perpX * startHalfWidth
    };
    double[] ys = {
        sourceY + perpY * startHalfWidth,
        targetY + perpY * endHalfWidth,
        targetY - perpY * endHalfWidth,
        sourceY - perpY * startHalfWidth
    };
    fillBeamPolygon(g, sourceX, sourceY, targetX, targetY, xs, ys, color, selected);
  }

  /**
   * Draws an ellipse around the center for the area that a light reaches.
   *
   * @param angleDeg clockwise rotation in degrees, usually the direction of the light
   * @param width size along the direction of the light
   * @param height size across it
   */
  static void drawFootprintEllipse(GraphicsContext g,
                                           double centerX,
                                           double centerY,
                                           double angleDeg,
                                           double width,
                                           double height,
                                           Color color,
                                           boolean selected) {
    g.save();
    g.translate(centerX, centerY);
    g.rotate(angleDeg);
    g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.17 : 0.11));
    g.fillOval(-width * 0.5, -height * 0.5, width, height);
    g.setStroke(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.92 : 0.58));
    g.setLineWidth(selected ? 1.9 : 1.1);
    g.strokeOval(-width * 0.5, -height * 0.5, width, height);
    g.restore();
  }

  /**
   * Draws a rounded rectangle around the center for the area that a light reaches, such as that of a window.
   *
   * @param angleDeg clockwise rotation in degrees, usually the direction of the light
   * @param width size along the direction of the light
   * @param height size across it
   */
  static void drawFootprintRect(GraphicsContext g,
                                        double centerX,
                                        double centerY,
                                        double angleDeg,
                                        double width,
                                        double height,
                                        Color color,
                                        boolean selected) {
    g.save();
    g.translate(centerX, centerY);
    g.rotate(angleDeg);
    g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.15 : 0.10));
    g.fillRoundRect(-width * 0.5, -height * 0.5, width, height, 8.0, 8.0);
    g.setStroke(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.92 : 0.58));
    g.setLineWidth(selected ? 1.8 : 1.1);
    g.strokeRoundRect(-width * 0.5, -height * 0.5, width, height, 8.0, 8.0);
    g.restore();
  }

  /**
   * Draws the beam and footprint that suit the light's shape, and a line from source to target, which is dashed
   * unless the light is selected.
   *
   * <p>A polygon light gets a beam to the middle of its outline and thin lines to some of its corners.
   * Directional and ambient lights only get the line. Nothing is drawn if source and target are at the same
   * point.
   *
   * @param light the light, for its shape and outline. {@code null} is drawn as a radial light.
   * @param canvasWidth width of the scene, to convert the outline from fractions
   * @param canvasHeight height of the scene
   * @param radius radius of the light in pixels
   * @param color color of the light; its opacity is ignored
   */
  static void drawLightVectorGuide(GraphicsContext g,
                                           SceneLight light,
                                           double canvasWidth,
                                           double canvasHeight,
                                           double sourceX,
                                           double sourceY,
                                           double targetX,
                                           double targetY,
                                           double radius,
                                           Color color,
                                           boolean selected) {
    double dx = targetX - sourceX;
    double dy = targetY - sourceY;
    double length = Math.hypot(dx, dy);
    if (length < 1e-6) return;
    double nx = dx / length;
    double ny = dy / length;
    double angleDeg = Math.toDegrees(Math.atan2(dy, dx));
    SceneLightShape shape = light == null || light.shape == null ? SceneLightShape.RADIAL : light.shape;
    Color guide = Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.92 : 0.58);
    double beamStart = Math.max(4.0, radius * 0.08);
    switch (shape) {
      case CONE -> {
        drawBeam(g, sourceX, sourceY, targetX, targetY, beamStart, radius * 0.76, color, selected);
        drawFootprintEllipse(g, targetX, targetY, angleDeg, radius * 1.55, radius * 0.82, color, selected);
      }
      case STRIP -> {
        drawBeam(g, sourceX, sourceY, targetX, targetY, beamStart, radius * 0.46, color, selected);
        drawFootprintRect(g, targetX, targetY, angleDeg, radius * 1.35, radius * 0.34, color, selected);
      }
      case WINDOW -> {
        drawBeam(g, sourceX, sourceY, targetX, targetY, beamStart * 1.2, radius * 0.62, color, selected);
        drawFootprintRect(g, targetX, targetY, angleDeg, radius * 1.12, radius * 1.48, color, selected);
      }
      case BOUNCE -> {
        double bounceTargetX = targetX - nx * Math.max(6.0, radius * 0.16);
        double bounceTargetY = targetY - ny * Math.max(6.0, radius * 0.16);
        drawBeam(g, sourceX, sourceY, bounceTargetX, bounceTargetY, beamStart * 1.5, radius * 0.52, color, selected);
        drawFootprintEllipse(g, targetX, targetY, angleDeg, radius * 1.62, radius * 0.62, color, selected);
      }
      case POLYGON -> {
        double[] centroid = ScenePolygons.polygonCentroid(light == null ? null : light.polygon, canvasWidth, canvasHeight);
        double centroidX = centroid[0];
        double centroidY = centroid[1];
        if (light != null && light.polygon != null && light.polygon.size() >= 3) {
          drawBeam(g, sourceX, sourceY, centroidX, centroidY, beamStart, Math.max(6.0, radius * 0.28), color, selected);
          int step = Math.max(1, light.polygon.size() / 3);
          g.setStroke(Color.color(color.getRed(), color.getGreen(), color.getBlue(), selected ? 0.46 : 0.24));
          g.setLineWidth(selected ? 1.1 : 0.8);
          for (int i = 0; i < light.polygon.size(); i += step) {
            double[] point = light.polygon.get(i);
            g.strokeLine(sourceX, sourceY, point[0] * canvasWidth, point[1] * canvasHeight);
          }
        }
      }
      case AREA, RADIAL -> {
        drawBeam(g, sourceX, sourceY, targetX, targetY, beamStart, radius * 0.54, color, selected);
        drawFootprintEllipse(g, targetX, targetY, angleDeg, radius * 1.22, radius * 1.00, color, selected);
      }
    }

    g.setStroke(guide);
    g.setLineWidth(selected ? 1.6 : 1.0);
    g.setLineDashes(selected ? null : new double[]{6, 4});
    g.strokeLine(sourceX, sourceY, targetX, targetY);
    g.setLineDashes((double[]) null);
  }
}
