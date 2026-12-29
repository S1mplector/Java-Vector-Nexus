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
 * A light being edited in the Scene Lighting Studio. Positions are fractions of the scene; strengths use the
 * ranges of the studio's sliders, and {@link #toPreset} converts them.
 */
final class SceneLight {
  static final double DEFAULT_LIGHT_RADIUS = 0.22;
  static final double DEFAULT_LIGHT_SILHOUETTE = 28.0;

  String name;
  double sceneX;
  double sceneY;
  double sourceX;
  double sourceY;
  Color color;
  double intensity;
  double radius;
  double softness;
  double silhouette;
  SceneLightShape shape;
  SceneLightLayer layer;
  LightBlend blend = LightBlend.PHYSICAL;
  LightFalloff falloff = LightFalloff.CLASSIC;
  boolean castsShadows = true;
  ShadowQuality shadowQuality = ShadowQuality.SOFT;
  double beamAngle;
  double areaAspect;
  VnStagePreset.GroundProjection groundProjection;
  boolean muted;
  boolean locked;
  boolean solo;
  String group;
  List<double[]> polygon;

  /** Creates a warm radial light on the character, with its source above and to the left of the position. */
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

  /** Returns true if the light has a usable outline. */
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

  /** The same light with the units used by the game. */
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
   * Gives the light an outline and moves and sizes the light to fit it. Outlines with fewer than three points are
   * ignored.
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

  /** Returns the light's name, or a general one if it has none. */
  static String fallbackLightName(SceneLight light) {
    if (light == null || light.name == null || light.name.isBlank()) return "Light";
    return light.name;
  }

  /** Returns shape, intensity, state and group for the list of lights. */
  static String describeLightMeta(SceneLight light) {
    return light.shape + " · " + Math.round(light.intensity) + "%"
        + (light.solo ? " · Solo" : "") + (light.locked ? " · Locked" : "")
        + (light.group == null || light.group.isBlank() ? "" : " · " + light.group);
  }
}
