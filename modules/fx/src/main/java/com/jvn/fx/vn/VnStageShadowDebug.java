package com.jvn.fx.vn;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.Light;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows where the shadows of one light fall and why. The editor and the headless renderer use it to explain a
 * stage to its author. It runs the same coverage and ray tests that shade gameplay pixels, so what it shows is
 * what the game does.
 */
public final class VnStageShadowDebug {
  private final VnStagePreset stage;
  private final VnStageLightField field;
  private final List<VnStageShadow> blockers;
  private final Light light;
  private final int width;
  private final int height;

  /**
   * Prepares the check of one light.
   *
   * @param preset stage with the objects that cast shadows
   * @param light light to check; if it casts no shadows, the mask is empty and no ray is blocked
   * @param width width of the raster in pixels
   * @param height height of the raster in pixels
   */
  public VnStageShadowDebug(VnStagePreset preset, Light light, int width, int height) {
    this.stage = preset;
    this.light = light;
    this.width = width;
    this.height = height;
    field = VnStageLightField.forLight(light, width, height, 1);
    blockers = light.castsShadows() ? VnStageShadow.prepare(preset.getOccluders(), width, height) : List.of();
  }

  /**
   * Returns an image that marks shadowed pixels in pink, more opaque where they are darker. Everything else is
   * transparent.
   *
   * @return the ARGB pixels in rows from the top
   */
  public int[] mask() {
    int[] pixels = new int[width * height];
    if (light.groundProjection() != null) {
      byte[] coverage = VnGroundShadows.mask(stage, width, height, light);
      if (coverage != null) for (int i = 0; i < coverage.length; i++) {
        int amount = coverage[i] & 255;
        if (amount > 0) pixels[i] = (Math.min(200, amount * 2) << 24) | 0xff406d;
      }
      return pixels;
    }
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        double blocked = blocked(x + 0.5, y + 0.5);
        if (blocked > 0) pixels[y * width + x] = ((int) Math.round(blocked * 184) << 24) | 0xff406d;
      }
    }
    return pixels;
  }

  /**
   * Returns light rays to a coarse grid of lit points or, for a light on the floor, to the corners of the
   * shadows.
   *
   * @return the rays in raster pixels. For a light on the floor, the last one goes from the lamp to the point
   *     below it.
   */
  public List<Ray> sampledRays() {
    List<Ray> rays = new ArrayList<>();
    if (light.groundProjection() != null) {
      var plane = light.groundProjection();
      double sx = plane.groundX() * width;
      double sy = plane.groundY() * height;
      for (var caster : stage.getOccluders()) {
        if (!caster.enabled()) continue;
        List<VnStagePreset.Point> projected = VnGroundShadows.project(light, caster);
        int stride = Math.max(1, projected.size() / 3);
        for (int i = 0; i < projected.size(); i += stride) {
          var point = projected.get(i);
          if (point.x() >= 0 && point.x() <= 1 && point.y() >= 0 && point.y() <= 1) {
            rays.add(new Ray(sx, sy, point.x() * width, point.y() * height, caster.opacity()));
          }
        }
      }
      rays.add(new Ray(light.sourceX() * width, light.sourceY() * height, sx, sy, 0));
      return rays;
    }
    for (int row = 1; row <= 6; row++) {
      for (int col = 1; col <= 11; col++) {
        double x = col * width / 12.0;
        double y = row * height / 7.0;
        if (field.weight(x, y) > 0.015) {
          rays.add(new Ray(field.raySourceX(x), field.raySourceY(y), x, y, blocked(x, y)));
        }
      }
    }
    return rays;
  }

  /** Returns how much of the light a pixel loses to shadows. Pixels that the light doesn't reach lose nothing. */
  private double blocked(double x, double y) {
    if (field.weight(x, y) <= 0.001) return 0;
    return 1 - field.transmission(blockers, x, y, light.shadowQuality());
  }

  /**
   * A light ray in raster pixels.
   *
   * @param sourceX horizontal start
   * @param sourceY vertical start
   * @param x horizontal end
   * @param y vertical end
   * @param blocked how much of the light is lost, 0 through 1
   */
  public record Ray(double sourceX, double sourceY, double x, double y, double blocked) {}
}
