package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import com.jvn.core.vn.stage.VnStagePreset.ShadowQuality;
import com.jvn.core.vn.stage.VnStagePresetLoader;

import javafx.scene.paint.Color;

/**
 * Saves and loads lights, zones and occluders in the two formats of the Scene Lighting Studio.
 *
 * <p>The project's state file keeps slider values under a prefix (the {@code ...Prefix} methods). Exported
 * {@code .tintsetup} and {@code .stagepreset} files hold values from 0 to 1 that the game also reads (the
 * {@code append} and {@code read} methods).
 */
final class LightingSetupFormat {
  private LightingSetupFormat() {}

  /** Removes every entry whose key starts with the prefix. */
  static void clearPrefix(Properties target, String prefix) {
    List<String> keys = new ArrayList<>(target.stringPropertyNames());
    for (String key : keys) {
      if (key.startsWith(prefix)) target.remove(key);
    }
  }

  /** Replaces the shadow casters stored under the prefix. */
  static void writeSceneOccludersToPrefix(Properties target, String prefix, List<SceneOccluder> occluders) {
    clearPrefix(target, prefix);
    target.setProperty(prefix + "count", Integer.toString(occluders.size()));
    for (int i = 0; i < occluders.size(); i++) {
      SceneOccluder occluder = occluders.get(i);
      String key = prefix + i + ".";
      target.setProperty(key + "name", occluder.name);
      target.setProperty(key + "opacity", LightingValues.formatNormalized(occluder.opacity / 100));
      target.setProperty(key + "softness", LightingValues.formatNormalized(occluder.softness / 100));
      target.setProperty(key + "enabled", Boolean.toString(occluder.enabled));
      target.setProperty(key + "shape", occluder.shape.name());
      target.setProperty(key + "contactY", LightingValues.formatNormalized(occluder.contactY));
      target.setProperty(key + "heightScale", LightingValues.formatNormalized(occluder.heightScale));
      target.setProperty(key + "footprintDepth", LightingValues.formatNormalized(occluder.footprintDepth));
      target.setProperty(key + "roundFootprint", Boolean.toString(occluder.roundFootprint));
      target.setProperty(key + "shadowFade", LightingValues.formatNormalized(occluder.shadowFade));
      if (occluder.shadowFraming != null) target.setProperty(key + "shadowFraming", LightingValues.framingString(occluder.shadowFraming, 1));
      if (!occluder.floorContacts.isEmpty()) target.setProperty(key + "floorContacts", LightingValues.floorContactsString(occluder.floorContacts, 1));
      if (occluder.surfaceTone != null) {
        target.setProperty(key + "surfaceExposure", LightingValues.formatNormalized(occluder.surfaceTone.exposure()));
        target.setProperty(key + "surfaceContrast", LightingValues.formatNormalized(occluder.surfaceTone.contrast()));
      }
      if (occluder.bounds != null) target.setProperty(key + "bounds", LightingValues.boundsString(occluder.bounds, 1));
      target.setProperty(key + "polygon", occluder.polygon.stream()
          .map(point -> LightingValues.formatNormalized(point[0]) + "," + LightingValues.formatNormalized(point[1]))
          .collect(java.util.stream.Collectors.joining(";")));
    }
  }

  /** Replaces the lights stored under the prefix. */
  static void writeSceneLightsToPrefix(Properties target, String prefix, List<SceneLight> lights) {
    clearPrefix(target, prefix);
    target.setProperty(prefix + "count", Integer.toString(lights.size()));
    for (int i = 0; i < lights.size(); i++) {
      SceneLight light = lights.get(i);
      String lightPrefix = prefix + i + ".";
      target.setProperty(lightPrefix + "name", light.name == null ? "" : light.name);
      target.setProperty(lightPrefix + "sceneX", LightingValues.formatDouble(light.sceneX));
      target.setProperty(lightPrefix + "sceneY", LightingValues.formatDouble(light.sceneY));
      target.setProperty(lightPrefix + "sourceX", LightingValues.formatDouble(light.sourceX));
      target.setProperty(lightPrefix + "sourceY", LightingValues.formatDouble(light.sourceY));
      target.setProperty(lightPrefix + "color", LightingValues.colorToHex(light.color));
      target.setProperty(lightPrefix + "intensity", LightingValues.formatDouble(light.intensity));
      target.setProperty(lightPrefix + "radius", LightingValues.formatDouble(light.radius));
      target.setProperty(lightPrefix + "softness", LightingValues.formatDouble(light.softness));
      target.setProperty(lightPrefix + "silhouette", LightingValues.formatDouble(light.silhouette));
      target.setProperty(lightPrefix + "shape", (light.shape == null ? SceneLightShape.RADIAL : light.shape).persistedValue());
      target.setProperty(lightPrefix + "layer", (light.layer == null ? SceneLightLayer.CHARACTER : light.layer).persistedValue());
      target.setProperty(lightPrefix + "blend", light.blend.persisted());
      target.setProperty(lightPrefix + "falloff", light.falloff.persisted());
      target.setProperty(lightPrefix + "castsShadows", Boolean.toString(light.castsShadows));
      target.setProperty(lightPrefix + "shadowQuality", light.shadowQuality.persisted());
      target.setProperty(lightPrefix + "beamAngle", LightingValues.formatNormalized(light.beamAngle));
      target.setProperty(lightPrefix + "areaAspect", LightingValues.formatNormalized(light.areaAspect));
      if (light.groundProjection != null) {
        target.setProperty(lightPrefix + "ground", LightingValues.groundProjectionString(light.groundProjection, 1));
        target.setProperty(lightPrefix + "floorLight", LightingValues.formatNormalized(light.groundProjection.floorLight()));
        target.setProperty(lightPrefix + "floorExposure", LightingValues.formatNormalized(light.groundProjection.floorExposure()));
      }
      target.setProperty(lightPrefix + "muted", Boolean.toString(light.muted));
      target.setProperty(lightPrefix + "locked", Boolean.toString(light.locked));
      target.setProperty(lightPrefix + "solo", Boolean.toString(light.solo));
      target.setProperty(lightPrefix + "group", Objects.toString(light.group, ""));
      if (light.isPolygon()) {
        StringBuilder poly = new StringBuilder();
        for (int p = 0; p < light.polygon.size(); p++) {
          if (p > 0) poly.append(';');
          poly.append(LightingValues.formatDouble(light.polygon.get(p)[0])).append(',').append(LightingValues.formatDouble(light.polygon.get(p)[1]));
        }
        target.setProperty(lightPrefix + "polygon", poly.toString());
      }
    }
  }

  /**
   * Reads one light from the state file. {@code prefix} includes its number, and {@code index} only serves to name it.
   * Missing or invalid values get defaults.
   */
  static SceneLight loadLightFromPrefix(Properties props, String prefix, int index) {
    double sceneX = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "sceneX"), 0.5), 0.0, 1.0);
    double sceneY = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "sceneY"), 0.35), 0.0, 1.0);
    String name = props.getProperty(prefix + "name", "Light " + (index + 1));
    SceneLight light = new SceneLight(name, sceneX, sceneY);
    light.sourceX = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "sourceX"), SceneLight.defaultLightSourceX(sceneX)), 0.0, 1.0);
    light.sourceY = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "sourceY"), SceneLight.defaultLightSourceY(sceneY)), 0.0, 1.0);
    light.color = LightingValues.parseColor(props.getProperty(prefix + "color"), Color.web("#ffd7a8"));
    light.intensity = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "intensity"), 42.0), 0.0, 100.0);
    light.radius = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "radius"), SceneLight.DEFAULT_LIGHT_RADIUS), 0.05, 0.80);
    light.softness = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "softness"), 55.0), 0.0, 100.0);
    light.silhouette = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "silhouette"), SceneLight.DEFAULT_LIGHT_SILHOUETTE), 0.0, 100.0);
    light.shape = SceneLightShape.fromPersisted(props.getProperty(prefix + "shape"));
    light.layer = SceneLightLayer.fromPersisted(props.getProperty(prefix + "layer"));
    light.blend = LightBlend.from(props.getProperty(prefix + "blend"));
    light.falloff = LightFalloff.from(props.getProperty(prefix + "falloff"));
    light.castsShadows = TextValues.parseBoolean(props.getProperty(prefix + "castsShadows"), true);
    light.shadowQuality = ShadowQuality.from(props.getProperty(prefix + "shadowQuality"));
    light.beamAngle = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "beamAngle"), 0), 0, 175);
    light.areaAspect = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "areaAspect"), 0), 0, 1);
    light.groundProjection = VnStagePresetLoader.loadGroundProjection(props, prefix);
    light.muted = TextValues.parseBoolean(props.getProperty(prefix + "muted"), false);
    light.locked = TextValues.parseBoolean(props.getProperty(prefix + "locked"), false);
    light.solo = TextValues.parseBoolean(props.getProperty(prefix + "solo"), false);
    light.group = props.getProperty(prefix + "group", "");
    String polygonRaw = props.getProperty(prefix + "polygon", "");
    if (!polygonRaw.isBlank()) {
      List<double[]> pts = new ArrayList<>();
      for (String pair : polygonRaw.split(";")) {
        String[] xy = pair.split(",");
        if (xy.length == 2) {
          pts.add(new double[]{
              Scalars.clampPreferMin(TextValues.parseFiniteDouble(xy[0].trim(), 0.5), 0.0, 1.0),
              Scalars.clampPreferMin(TextValues.parseFiniteDouble(xy[1].trim(), 0.5), 0.0, 1.0)
          });
        }
      }
      if (pts.size() >= 3) {
        light.polygon = pts;
        light.shape = SceneLightShape.POLYGON;
      }
    }
    return light;
  }

  /** Replaces the tint zones stored under the prefix. */
  static void writeZonesToPrefix(Properties target, String prefix, List<TintZone> zones) {
    clearPrefix(target, prefix);
    target.setProperty(prefix + "count", Integer.toString(zones.size()));
    for (int i = 0; i < zones.size(); i++) {
      TintZone z = zones.get(i);
      String zonePrefix = prefix + i + ".";
      target.setProperty(zonePrefix + "name", z.name == null ? "" : z.name);
      target.setProperty(zonePrefix + "boundsX", LightingValues.formatDouble(z.boundsX));
      target.setProperty(zonePrefix + "boundsY", LightingValues.formatDouble(z.boundsY));
      target.setProperty(zonePrefix + "boundsW", LightingValues.formatDouble(z.boundsW));
      target.setProperty(zonePrefix + "boundsH", LightingValues.formatDouble(z.boundsH));
      target.setProperty(zonePrefix + "color", LightingValues.colorToHex(z.color));
      target.setProperty(zonePrefix + "strength", LightingValues.formatDouble(z.strength));
      target.setProperty(zonePrefix + "saturation", LightingValues.formatDouble(z.saturation));
      target.setProperty(zonePrefix + "contrast", LightingValues.formatDouble(z.contrast));
      target.setProperty(zonePrefix + "feather", LightingValues.formatDouble(z.feather));
      target.setProperty(zonePrefix + "rotation", LightingValues.formatDouble(z.rotation));
      target.setProperty(zonePrefix + "blendMode", LightingValues.canonicalBlendMode(z.blendMode, "Normal"));
      target.setProperty(zonePrefix + "overlayVisible", Boolean.toString(z.overlayVisible));
      target.setProperty(zonePrefix + "surface", z.surfaceClass.persistedValue());
      target.setProperty(zonePrefix + "depthBias", LightingValues.formatDouble(z.depthBias));
      target.setProperty(zonePrefix + "responseScale", LightingValues.formatDouble(z.responseScale));
      if (z.isPolygon()) {
        StringBuilder polyStr = new StringBuilder();
        for (int p = 0; p < z.polygon.size(); p++) {
          if (p > 0) polyStr.append(";");
          polyStr.append(LightingValues.formatDouble(z.polygon.get(p)[0])).append(",").append(LightingValues.formatDouble(z.polygon.get(p)[1]));
        }
        target.setProperty(zonePrefix + "polygon", polyStr.toString());
      }
    }
  }

  /** Shared helper: parse a single TintZone from a Properties source with the given prefix. */
  static TintZone loadZoneFromPrefix(Properties props, String prefix, int index) {
    double bx = TextValues.parseFiniteDouble(props.getProperty(prefix + "boundsX"), 0.25);
    double by = TextValues.parseFiniteDouble(props.getProperty(prefix + "boundsY"), 0.25);
    double bw = TextValues.parseFiniteDouble(props.getProperty(prefix + "boundsW"), 0.5);
    double bh = TextValues.parseFiniteDouble(props.getProperty(prefix + "boundsH"), 0.5);
    String name = props.getProperty(prefix + "name", "Zone " + (index + 1));
    TintZone z = new TintZone(name, bx, by, bw, bh);
    z.color = LightingValues.parseColor(props.getProperty(prefix + "color"), Color.web("#ff8844"));
    z.strength = TextValues.parseFiniteDouble(props.getProperty(prefix + "strength"), 50);
    z.saturation = TextValues.parseFiniteDouble(props.getProperty(prefix + "saturation"), 0);
    z.contrast = TextValues.parseFiniteDouble(props.getProperty(prefix + "contrast"), 0);
    z.feather = TextValues.parseFiniteDouble(props.getProperty(prefix + "feather"), 15);
    z.rotation = TextValues.parseFiniteDouble(props.getProperty(prefix + "rotation"), 0);
    String bm = props.getProperty(prefix + "blendMode", "Normal");
    z.blendMode = LightingValues.canonicalBlendMode(bm, "Normal");
    z.surfaceClass = SubjectSurfaceClass.fromPersisted(props.getProperty(prefix + "surface"));
    z.depthBias = TextValues.parseFiniteDouble(props.getProperty(prefix + "depthBias"), 0);
    z.responseScale = TextValues.parseFiniteDouble(props.getProperty(prefix + "responseScale"), 100);
    z.overlayVisible = TextValues.parseBoolean(props.getProperty(prefix + "overlayVisible"), true);
    String polyRaw = props.getProperty(prefix + "polygon", "");
    if (polyRaw != null && !polyRaw.isBlank()) {
      List<double[]> pts = new ArrayList<>();
      for (String pair : polyRaw.split(";")) {
        String[] xy = pair.split(",");
        if (xy.length == 2) {
          try {
            pts.add(new double[]{Double.parseDouble(xy[0].trim()), Double.parseDouble(xy[1].trim())});
          } catch (NumberFormatException ignored) { // reason: malformed numeric text input; caller uses fallback value
        }
        }
      }
      if (pts.size() >= 3) z.polygon = pts;
    }
    return z;
  }

  /**
   * Reads how many entries a list has. Throws {@link IllegalArgumentException} if the number is invalid or larger than
   * the file allows.
   */
  static int entryCount(Properties props, String key) {
    int count = Integer.parseInt(props.getProperty(key, "0").strip());
    if (count < 0 || count > props.size()) throw new IllegalArgumentException("Invalid " + key + " count");
    return count;
  }

  /** Parse zone from normalized export format (strength/sat/contrast/feather as 0.0–1.0). */
  static TintZone loadZoneFromNormalized(Properties props, String prefix, int index) {
    String boundsRaw = props.getProperty(prefix + "bounds", "");
    double bx = 0.25, by = 0.25, bw = 0.5, bh = 0.5;
    if (!boundsRaw.isBlank()) {
      String[] parts = boundsRaw.split(",");
      if (parts.length == 4) {
        bx = Double.parseDouble(parts[0].trim());
        by = Double.parseDouble(parts[1].trim());
        bw = Double.parseDouble(parts[2].trim());
        bh = Double.parseDouble(parts[3].trim());
      }
    }
    String name = props.getProperty(prefix + "name", "Zone " + (index + 1));
    TintZone z = new TintZone(name, bx, by, bw, bh);
    z.color = LightingValues.parseColor(props.getProperty(prefix + "color"), Color.web("#ff8844"));
    // D: Denormalize from 0.0–1.0 to slider ranges.
    z.strength = TextValues.parseFiniteDouble(props.getProperty(prefix + "strength"), 0.5) * 100.0;
    z.saturation = TextValues.parseFiniteDouble(props.getProperty(prefix + "saturation"), 0) * 100.0;
    z.contrast = TextValues.parseFiniteDouble(props.getProperty(prefix + "contrast"), 0) * 100.0;
    z.feather = TextValues.parseFiniteDouble(props.getProperty(prefix + "feather"), 0.15) * 100.0;
    z.rotation = TextValues.parseFiniteDouble(props.getProperty(prefix + "rotation"), 0);
    String bm = props.getProperty(prefix + "blend", "Normal");
    z.blendMode = LightingValues.canonicalBlendMode(bm, "Normal");
    z.surfaceClass = SubjectSurfaceClass.fromPersisted(props.getProperty(prefix + "surface"));
    z.depthBias = LightingValues.setupPercentage(props.getProperty(prefix + "depthBias"), 0);
    z.responseScale = TextValues.parseFiniteDouble(props.getProperty(prefix + "responseScale"), 1.0) * 100.0;
    z.overlayVisible = TextValues.parseBoolean(
        props.getProperty(prefix + "overlayVisible", props.getProperty(prefix + "visible")),
        true
    );
    String polyRaw = props.getProperty(prefix + "polygon", "");
    if (polyRaw != null && !polyRaw.isBlank()) {
      List<double[]> pts = new ArrayList<>();
      for (String pair : polyRaw.split(";")) {
        String[] xy = pair.split(",");
        if (xy.length == 2) {
          try {
            pts.add(new double[]{Double.parseDouble(xy[0].trim()), Double.parseDouble(xy[1].trim())});
          } catch (NumberFormatException ignored) { // reason: malformed numeric text input; caller uses fallback value
        }
        }
      }
      if (pts.size() >= 3) z.polygon = pts;
    }
    return z;
  }

  /** Reads one light from an exported file. Older files that hold slider values are converted too. */
  static SceneLight loadLightFromNormalized(Properties props, String prefix, int index) {
    String positionRaw = props.getProperty(prefix + "position", "");
    double sceneX = 0.5;
    double sceneY = 0.35;
    if (!positionRaw.isBlank()) {
      String[] parts = positionRaw.split(",");
      if (parts.length == 2) {
        sceneX = Scalars.clampPreferMin(TextValues.parseFiniteDouble(parts[0].trim(), sceneX), 0.0, 1.0);
        sceneY = Scalars.clampPreferMin(TextValues.parseFiniteDouble(parts[1].trim(), sceneY), 0.0, 1.0);
      }
    }
    String name = props.getProperty(prefix + "name", "Light " + (index + 1));
    SceneLight light = new SceneLight(name, sceneX, sceneY);
    String sourceRaw = props.getProperty(prefix + "source", "");
    if (!sourceRaw.isBlank()) {
      String[] parts = sourceRaw.split(",");
      if (parts.length == 2) {
        light.sourceX = Scalars.clampPreferMin(TextValues.parseFiniteDouble(parts[0].trim(), light.sourceX), 0.0, 1.0);
        light.sourceY = Scalars.clampPreferMin(TextValues.parseFiniteDouble(parts[1].trim(), light.sourceY), 0.0, 1.0);
      }
    }
    light.color = LightingValues.parseColor(props.getProperty(prefix + "color"), Color.web("#ffd7a8"));
    double intensity = TextValues.parseFiniteDouble(props.getProperty(prefix + "intensity"), 0.42);
    if (intensity <= 1.0) intensity *= 100.0;
    light.intensity = Scalars.clampPreferMin(intensity, 0.0, 100.0);
    double radius = TextValues.parseFiniteDouble(props.getProperty(prefix + "radius"), SceneLight.DEFAULT_LIGHT_RADIUS);
    if (radius > 1.0) radius /= 100.0;
    light.radius = Scalars.clampPreferMin(radius, 0.05, 0.80);
    double softness = TextValues.parseFiniteDouble(props.getProperty(prefix + "softness"), 0.55);
    if (softness <= 1.0) softness *= 100.0;
    light.softness = Scalars.clampPreferMin(softness, 0.0, 100.0);
    double silhouette = TextValues.parseFiniteDouble(props.getProperty(prefix + "silhouette"), SceneLight.DEFAULT_LIGHT_SILHOUETTE / 100.0);
    if (silhouette <= 1.0) silhouette *= 100.0;
    light.silhouette = Scalars.clampPreferMin(silhouette, 0.0, 100.0);
    light.shape = SceneLightShape.fromPersisted(props.getProperty(prefix + "shape"));
    light.layer = SceneLightLayer.fromPersisted(props.getProperty(prefix + "layer"));
    light.blend = LightBlend.from(props.getProperty(prefix + "blend"));
    light.falloff = LightFalloff.from(props.getProperty(prefix + "falloff"));
    light.castsShadows = TextValues.parseBoolean(props.getProperty(prefix + "castsShadows"), true);
    light.shadowQuality = ShadowQuality.from(props.getProperty(prefix + "shadowQuality"));
    light.beamAngle = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "beamAngle"), 0), 0, 175);
    light.areaAspect = Scalars.clampPreferMin(TextValues.parseFiniteDouble(props.getProperty(prefix + "areaAspect"), 0), 0, 1);
    light.groundProjection = VnStagePresetLoader.loadGroundProjection(props, prefix);
    light.muted = TextValues.parseBoolean(props.getProperty(prefix + "muted"), false);
    light.locked = TextValues.parseBoolean(props.getProperty(prefix + "locked"), false);
    light.solo = TextValues.parseBoolean(props.getProperty(prefix + "solo"), false);
    light.group = props.getProperty(prefix + "group", "");
    String polygonRaw = props.getProperty(prefix + "polygon", "");
    if (!polygonRaw.isBlank()) {
      List<double[]> pts = new ArrayList<>();
      for (String pair : polygonRaw.split(";")) {
        String[] xy = pair.split(",");
        if (xy.length == 2) {
          pts.add(new double[]{
              Scalars.clampPreferMin(TextValues.parseFiniteDouble(xy[0].trim(), 0.5), 0.0, 1.0),
              Scalars.clampPreferMin(TextValues.parseFiniteDouble(xy[1].trim(), 0.5), 0.0, 1.0)
          });
        }
      }
      if (pts.size() >= 3) {
        light.polygon = pts;
        light.shape = SceneLightShape.POLYGON;
      }
    }
    return light;
  }

  /** Adds the lights in the format of exported files. Adds nothing if there are none. */
  static void appendLights(StringBuilder out, List<SceneLight> lights) {
    if (lights.isEmpty()) return;
    out.append("lights=").append(lights.size()).append('\n');
    for (int i = 0; i < lights.size(); i++) {
      SceneLight light = lights.get(i);
      String p = "light." + i + ".";
      out.append(p).append("name=").append(LightingValues.escapeSetupValue(light.name)).append('\n');
      out.append(p).append("position=").append(LightingValues.formatNormalized(light.sceneX)).append(",")
          .append(LightingValues.formatNormalized(light.sceneY)).append('\n');
      out.append(p).append("source=").append(LightingValues.formatNormalized(light.sourceX)).append(",")
          .append(LightingValues.formatNormalized(light.sourceY)).append('\n');
      out.append(p).append("color=").append(LightingValues.colorToHex(light.color)).append('\n');
      out.append(p).append("intensity=").append(LightingValues.formatNormalized(light.intensity / 100.0)).append('\n');
      out.append(p).append("radius=").append(LightingValues.formatNormalized(light.radius)).append('\n');
      out.append(p).append("softness=").append(LightingValues.formatNormalized(light.softness / 100.0)).append('\n');
      out.append(p).append("silhouette=").append(LightingValues.formatNormalized(light.silhouette / 100.0)).append('\n');
      out.append(p).append("shape=").append((light.shape == null ? SceneLightShape.RADIAL : light.shape).persistedValue()).append('\n');
      out.append(p).append("layer=").append((light.layer == null ? SceneLightLayer.CHARACTER : light.layer).persistedValue()).append('\n');
      out.append(p).append("blend=").append(light.blend.persisted()).append('\n');
      out.append(p).append("falloff=").append(light.falloff.persisted()).append('\n');
      out.append(p).append("castsShadows=").append(light.castsShadows).append('\n');
      out.append(p).append("shadowQuality=").append(light.shadowQuality.persisted()).append('\n');
      out.append(p).append("beamAngle=").append(LightingValues.formatNormalized(light.beamAngle)).append('\n');
      out.append(p).append("areaAspect=").append(LightingValues.formatNormalized(light.areaAspect)).append('\n');
      if (light.groundProjection != null) {
        out.append(p).append("ground=").append(LightingValues.groundProjectionString(light.groundProjection, 1)).append('\n');
        out.append(p).append("floorLight=").append(LightingValues.formatNormalized(light.groundProjection.floorLight())).append('\n');
        out.append(p).append("floorExposure=").append(LightingValues.formatNormalized(light.groundProjection.floorExposure())).append('\n');
      }
      out.append(p).append("muted=").append(light.muted).append('\n');
      out.append(p).append("locked=").append(light.locked).append('\n');
      out.append(p).append("solo=").append(light.solo).append('\n');
      out.append(p).append("group=").append(LightingValues.escapeSetupValue(light.group)).append('\n');
      if (light.isPolygon()) {
        StringBuilder polyStr = new StringBuilder();
        for (int pi = 0; pi < light.polygon.size(); pi++) {
          if (pi > 0) polyStr.append(";");
          polyStr.append(LightingValues.formatNormalized(light.polygon.get(pi)[0])).append(",")
              .append(LightingValues.formatNormalized(light.polygon.get(pi)[1]));
        }
        out.append(p).append("polygon=").append(polyStr).append('\n');
      }
    }
  }

  /** Adds the tint zones in the format of exported files. Adds nothing if there are none. */
  static void appendZones(StringBuilder out, List<TintZone> zones) {
    if (zones.isEmpty()) return;
    out.append("zones=").append(zones.size()).append('\n');
    for (int i = 0; i < zones.size(); i++) {
      TintZone tz = zones.get(i);
      String p = "zone." + i + ".";
      out.append(p).append("name=").append(LightingValues.escapeSetupValue(tz.name)).append('\n');
      out.append(p).append("bounds=").append(LightingValues.formatNormalized(tz.boundsX)).append(",")
          .append(LightingValues.formatNormalized(tz.boundsY)).append(",")
          .append(LightingValues.formatNormalized(tz.boundsW)).append(",")
          .append(LightingValues.formatNormalized(tz.boundsH)).append('\n');
      out.append(p).append("color=").append(LightingValues.colorToHex(tz.color)).append('\n');
      out.append(p).append("strength=").append(LightingValues.formatNormalized(tz.strength / 100.0)).append('\n');
      out.append(p).append("saturation=").append(LightingValues.formatNormalized(tz.saturation / 100.0)).append('\n');
      out.append(p).append("contrast=").append(LightingValues.formatNormalized(tz.contrast / 100.0)).append('\n');
      out.append(p).append("feather=").append(LightingValues.formatNormalized(tz.feather / 100.0)).append('\n');
      out.append(p).append("rotation=").append(LightingValues.formatNormalized(tz.rotation)).append('\n');
      out.append(p).append("blend=").append(LightingValues.canonicalBlendMode(tz.blendMode, "Normal")).append('\n');
      out.append(p).append("visible=").append(tz.overlayVisible).append('\n');
      out.append(p).append("surface=").append((tz.surfaceClass == null ? SubjectSurfaceClass.DEFAULT : tz.surfaceClass).persistedValue()).append('\n');
      out.append(p).append("depthBias=").append(LightingValues.formatNormalized(tz.depthBias / 100.0)).append('\n');
      out.append(p).append("responseScale=").append(LightingValues.formatNormalized(tz.responseScale / 100.0)).append('\n');
      if (tz.isPolygon()) {
        StringBuilder polyStr = new StringBuilder();
        for (int pi = 0; pi < tz.polygon.size(); pi++) {
          if (pi > 0) polyStr.append(";");
          polyStr.append(LightingValues.formatNormalized(tz.polygon.get(pi)[0])).append(",")
              .append(LightingValues.formatNormalized(tz.polygon.get(pi)[1]));
        }
        out.append(p).append("polygon=").append(polyStr).append('\n');
      }
    }
  }

  /** Adds the shadow casters in the format of exported files. Adds nothing if there are none. */
  static void appendOccluders(StringBuilder out, List<SceneOccluder> occluders) {
    if (occluders.isEmpty()) return;
    out.append("occluders=").append(occluders.size()).append('\n');
    for (int i = 0; i < occluders.size(); i++) {
      SceneOccluder occ = occluders.get(i);
      String p = "occluder." + i + ".";
      out.append(p).append("name=").append(LightingValues.escapeSetupValue(occ.name)).append('\n');
      out.append(p).append("opacity=").append(LightingValues.formatNormalized(occ.opacity / 100.0)).append('\n');
      out.append(p).append("softness=").append(LightingValues.formatNormalized(occ.softness / 100.0)).append('\n');
      out.append(p).append("enabled=").append(occ.enabled).append('\n');
      out.append(p).append("shape=").append(occ.shape.name().toLowerCase(Locale.ROOT)).append('\n');
      out.append(p).append("contactY=").append(LightingValues.formatNormalized(occ.contactY)).append('\n');
      out.append(p).append("heightScale=").append(LightingValues.formatNormalized(occ.heightScale)).append('\n');
      out.append(p).append("footprintDepth=").append(LightingValues.formatNormalized(occ.footprintDepth)).append('\n');
      out.append(p).append("roundFootprint=").append(occ.roundFootprint).append('\n');
      out.append(p).append("shadowFade=").append(LightingValues.formatNormalized(occ.shadowFade)).append('\n');
      if (occ.shadowFraming != null) out.append(p).append("shadowFraming=").append(LightingValues.framingString(occ.shadowFraming, 1)).append('\n');
      if (!occ.floorContacts.isEmpty()) out.append(p).append("floorContacts=")
          .append(LightingValues.floorContactsString(occ.floorContacts, 1)).append('\n');
      if (occ.surfaceTone != null) {
        out.append(p).append("surfaceExposure=").append(LightingValues.formatNormalized(occ.surfaceTone.exposure())).append('\n');
        out.append(p).append("surfaceContrast=").append(LightingValues.formatNormalized(occ.surfaceTone.contrast())).append('\n');
      }
      if (occ.bounds != null) out.append(p).append("bounds=").append(LightingValues.boundsString(occ.bounds, 1)).append('\n');
      if (occ.isPolygon()) {
        StringBuilder polyStr = new StringBuilder();
        for (int pi = 0; pi < occ.polygon.size(); pi++) {
          if (pi > 0) polyStr.append(";");
          polyStr.append(LightingValues.formatNormalized(occ.polygon.get(pi)[0])).append(",")
              .append(LightingValues.formatNormalized(occ.polygon.get(pi)[1]));
        }
        out.append(p).append("polygon=").append(polyStr).append('\n');
      }
    }
  }

  /** @throws IllegalArgumentException if the number of lights in the file is invalid */
  static List<SceneLight> readLights(Properties props) {
    List<SceneLight> lights = new ArrayList<>();
    for (int i = 0, count = entryCount(props, "lights"); i < count; i++) {
      lights.add(loadLightFromNormalized(props, "light." + i + ".", i));
    }
    return lights;
  }

  /** @throws IllegalArgumentException if the number of zones or the bounds of one are invalid */
  static List<TintZone> readZones(Properties props) {
    List<TintZone> zones = new ArrayList<>();
    for (int i = 0, count = entryCount(props, "zones"); i < count; i++) {
      zones.add(loadZoneFromNormalized(props, "zone." + i + ".", i));
    }
    return zones;
  }

  /** @throws IllegalArgumentException if the number of occluders in the file is invalid */
  static List<VnStagePreset.Occluder> readOccluders(Properties props) {
    entryCount(props, "occluders");
    return VnStagePresetLoader.loadOccluders(props);
  }
}
