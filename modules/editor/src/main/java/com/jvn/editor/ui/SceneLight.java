package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.jvn.core.math.Scalars;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import com.jvn.core.vn.stage.VnStagePreset.ShadowQuality;

import javafx.scene.paint.Color;

/**
 * A light being edited in the Scene Lighting Studio. It is a plain, mutable object: the studio's controls and
 * mouse handlers change the fields directly on the JavaFX thread, and nothing is checked here.
 *
 * <p>Positions, radius and outline are fractions of the scene, with the origin in the upper left. Intensity,
 * softness and silhouette use the ranges of the studio's sliders, 0 through 100. The game uses 0 through 1;
 * {@link #toPreset} converts them. {@link LightingSetupFormat} saves and loads the fields, so a new one must be
 * added there too.
 */
final class SceneLight {
  /** Radius of a new light, as a fraction of the scene. */
  static final double DEFAULT_LIGHT_RADIUS = 0.22;
  /** Strength of a new light's rim around the character, 0 through 100. */
  static final double DEFAULT_LIGHT_SILHOUETTE = 28.0;

  /** Name shown in the list of lights. May be blank, see {@link #fallbackLightName}. */
  String name;
  /** Horizontal center of the lit area. {@link #sourceX} is where the light comes from. */
  double sceneX;
  double sceneY;
  double sourceX;
  double sourceY;
  Color color;
  /** Strength, 0 through 100. */
  double intensity;
  /** Size of the lit area. Loading limits it to 0.05 through 0.80. */
  double radius;
  /** How gradually the edge fades, 0 through 100. */
  double softness;
  /** Strength of the rim light around the character, 0 through 100. */
  double silhouette;
  SceneLightShape shape;
  SceneLightLayer layer;
  LightBlend blend = LightBlend.PHYSICAL;
  LightFalloff falloff = LightFalloff.CLASSIC;
  boolean castsShadows = true;
  ShadowQuality shadowQuality = ShadowQuality.SOFT;
  /** Opening angle in degrees up to 175, or 0 to derive it from the radius. */
  double beamAngle;
  /** Proportions of an area light, 0 through 1. */
  double areaAspect;
  /** How the light falls on the floor, or {@code null} if it doesn't. */
  VnStagePreset.GroundProjection groundProjection;
  /** Whether the light is switched off. */
  boolean muted;
  /** Whether the studio protects the light from changes. The game ignores it. */
  boolean locked;
  /** Whether only this light and other soloed ones shine. */
  boolean solo;
  /** Group the author has put the light in, or an empty text for none. */
  String group;
  /** Corners of the outline as x and y, or {@code null}. Only used for {@link SceneLightShape#POLYGON}. */
  List<double[]> polygon;

  /**
   * Creates a warm radial light on the character, with its source above and to the left of the position.
   *
   * @param name name shown in the list of lights
   * @param sceneX horizontal center of the lit area, 0 through 1
   * @param sceneY vertical center of the lit area, 0 through 1
   */
  SceneLight(String name, double sceneX, double sceneY) {
    this.name = name;
    this.sceneX = sceneX;
    this.sceneY = sceneY;
    this.sourceX = defaultLightSourceX(sceneX);
    this.sourceY = defaultLightSourceY(sceneY);
    this.color = Color.web("#ffd7a8");
    this.intensity = 42.0;
    this.radius = DEFAULT_LIGHT_RADIUS;
    this.softness = 55.0;
    this.silhouette = DEFAULT_LIGHT_SILHOUETTE;
    this.shape = SceneLightShape.RADIAL;
    this.layer = SceneLightLayer.CHARACTER;
    this.muted = false;
    this.locked = false;
    this.solo = false;
    this.group = "";
    this.polygon = null;
  }

  /**
   * Returns whether the light is a polygon light with a usable outline, which takes at least three corners. A
   * polygon light without one is drawn and listed like the others, but its outline isn't saved.
   */
  boolean isPolygon() {
    return shape == SceneLightShape.POLYGON && polygon != null && polygon.size() >= 3;
  }

  @Override public String toString() {
    return String.format(
        Locale.ROOT,
        "%s · %s · %s [%.0f%%, %.0f%%]",
        (name == null || name.isBlank()) ? "Light" : name,
        layer,
        isPolygon() ? "poly" : (shape == null ? SceneLightShape.RADIAL : shape).persistedValue(),
        sceneX * 100.0,
        sceneY * 100.0
    );
  }

  /**
   * Returns the same light with the units used by the game. The outline is copied, so later changes in the
   * studio don't affect the result.
   */
  VnStagePreset.Light toPreset() {
    return new VnStagePreset.Light(
        name, VnStagePreset.LightType.from(shape.persistedValue()),
        VnStagePreset.LightLayer.from(layer.persistedValue()), sceneX, sceneY,
        sourceX, sourceY, LightingValues.colorToHex(color), intensity / 100, radius,
        softness / 100, silhouette / 100, muted, locked, solo, group,
        ScenePolygons.presetPoints(polygon), blend, falloff, castsShadows, shadowQuality, beamAngle, areaAspect,
        groundProjection);
  }

  /** Returns the source position for a new light aimed at {@code targetX}. */
  static double defaultLightSourceX(double targetX) {
    return Scalars.clampPreferMin(targetX - 0.12, 0.0, 1.0);
  }

  /** Returns the source position for a new light aimed at {@code targetY}. */
  static double defaultLightSourceY(double targetY) {
    return Scalars.clampPreferMin(targetY - 0.18, 0.0, 1.0);
  }

  /**
   * Turns a light into a polygon light with this outline, and moves and sizes it to fit.
   *
   * <p>The center becomes the average of the corners. The source moves by the same distance, so the direction
   * of the light stays the same unless the source reaches the edge of the scene. The radius only grows, to at
   * least 18 percent of the longer side of the outline.
   *
   * @param light the light to change; {@code null} is ignored
   * @param polygon corners in fractions of the scene, which are copied. Nothing changes for {@code null} or
   *     fewer than three corners.
   */
  static void applyPolygonToLight(SceneLight light, List<double[]> polygon) {
    if (light == null || polygon == null || polygon.size() < 3) return;
    double previousTargetX = light.sceneX;
    double previousTargetY = light.sceneY;
    light.shape = SceneLightShape.POLYGON;
    light.polygon = new ArrayList<>();
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    double sumX = 0.0;
    double sumY = 0.0;
    for (double[] pt : polygon) {
      double[] copy = new double[]{pt[0], pt[1]};
      light.polygon.add(copy);
      sumX += copy[0];
      sumY += copy[1];
      minX = Math.min(minX, copy[0]);
      minY = Math.min(minY, copy[1]);
      maxX = Math.max(maxX, copy[0]);
      maxY = Math.max(maxY, copy[1]);
    }
    light.sceneX = Scalars.clampPreferMin(sumX / polygon.size(), 0.0, 1.0);
    light.sceneY = Scalars.clampPreferMin(sumY / polygon.size(), 0.0, 1.0);
    light.sourceX = Scalars.clampPreferMin(light.sourceX + (light.sceneX - previousTargetX), 0.0, 1.0);
    light.sourceY = Scalars.clampPreferMin(light.sourceY + (light.sceneY - previousTargetY), 0.0, 1.0);
    double polygonSpan = Math.max(maxX - minX, maxY - minY);
    light.radius = Scalars.clampPreferMin(Math.max(light.radius, polygonSpan * 0.18), 0.05, 0.80);
  }

  /** Returns the light's name, or {@code Light} if it is blank or the light is {@code null}. */
  static String fallbackLightName(SceneLight light) {
    if (light == null || light.name == null || light.name.isBlank()) return "Light";
    return light.name;
  }

  /**
   * Returns the second line of an entry in the list of lights: shape, intensity in percent, whether it is
   * soloed or locked, and its group if it has one. The light must not be {@code null}.
   */
  static String describeLightMeta(SceneLight light) {
    return light.shape + " · " + Math.round(light.intensity) + "%"
        + (light.solo ? " · Solo" : "") + (light.locked ? " · Locked" : "")
        + (light.group == null || light.group.isBlank() ? "" : " · " + light.group);
  }
}
