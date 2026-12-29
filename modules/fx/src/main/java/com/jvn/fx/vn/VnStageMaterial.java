package com.jvn.fx.vn;

import com.jvn.core.vn.stage.VnStagePreset.SubjectMaterial;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;

/**
 * Tangent-space normal-map response with a Blinn–Phong highlight.
 *
 * <p>A normal map is a picture whose colors say in which direction the surface points at each place. With it, a
 * flat character gets lit folds and edges, and shiny surfaces get highlights. Red stands for right, green for
 * up and blue for towards the viewer.
 */
public final class VnStageMaterial {
  private final PixelReader normals;
  private final int width;
  private final int height;
  private final double strength;
  private final double specular;
  private final double gloss;

  /**
   * Creates a material.
   *
   * @param normalMap direction of the surface at each point, or {@code null} for a flat one. Its size can
   *     differ from that of the character.
   * @param material strength of the relief, strength of highlights and how sharp these are
   */
  public VnStageMaterial(Image normalMap, SubjectMaterial material) {
    normals = normalMap == null ? null : normalMap.getPixelReader();
    width = normalMap == null ? 0 : (int) normalMap.getWidth();
    height = normalMap == null ? 0 : (int) normalMap.getHeight();
    strength = material.normalStrength();
    specular = material.specular();
    gloss = material.gloss();
  }

  /**
   * Returns the normal map's color at a point. Pass it to {@link #response} for each light.
   *
   * @param u horizontal position as a fraction of the picture, 0 through 1
   * @param v vertical position as a fraction of the picture, 0 through 1
   * @return the color as ARGB, or 0 if there is no normal map or it has no effect
   */
  public int sample(double u, double v) {
    if (normals == null || width == 0 || height == 0 || strength <= 0) return 0;
    return normals.getArgb((int) Math.round(u * (width - 1)), (int) Math.round(v * (height - 1)));
  }

  /**
   * Returns the factor by which a surface changes the light. The three values for the light only give a
   * direction, so their unit doesn't matter as long as it is the same.
   *
   * @param normal value from {@link #sample}; a transparent one means a flat surface
   * @param lightX distance to the light to the right
   * @param lightY distance to the light downwards
   * @param lightHeight distance of the light in front of the picture
   * @return 1 for no change, less where the surface faces away, and possibly more in a highlight
   */
  public double response(int normal, double lightX, double lightY, double lightHeight) {
    if ((normal >>> 24) == 0) return 1;
    double nx = ((normal >>> 16) & 255) * (2.0 / 255) - 1;
    double ny = 1 - ((normal >>> 8) & 255) * (2.0 / 255);
    double nz = (normal & 255) * (2.0 / 255) - 1;
    double normalLength = Math.sqrt(nx * nx + ny * ny + nz * nz);
    if (normalLength < 1e-6) return 1;
    double inverseLightLength = 1 / Math.sqrt(lightX * lightX + lightY * lightY + lightHeight * lightHeight);
    double lx = lightX * inverseLightLength;
    double ly = lightY * inverseLightLength;
    double lz = lightHeight * inverseLightLength;
    double diffuse = Math.max(0, (nx * lx + ny * ly + nz * lz) / normalLength);
    double modifier = 1 + (diffuse - 1) * strength;
    if (diffuse <= 0 || specular <= 0) return modifier;
    // The viewer points out of the image. Normalize (L + V) for the halfway vector.
    double cosine = (nx * lx + ny * ly + nz * (lz + 1)) / (normalLength * Math.sqrt(2 + 2 * lz));
    return modifier + specular * strength * Math.pow(Math.clamp(cosine, 0, 1), gloss);
  }
}
