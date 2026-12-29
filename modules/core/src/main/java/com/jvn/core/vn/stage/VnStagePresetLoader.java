package com.jvn.core.vn.stage;

import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.math.Scalars;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Reads stage presets, the {@code .stagepreset} files that the Scene Lighting Studio exports for a game.
 *
 * <p>A preset is a properties file. Lights, occluders and zones are numbered lists: {@code lights} holds their
 * number, and {@code light.0.color} and similar keys their values. A number larger than the count of properties
 * in the file is reduced to it, so that a damaged file can't ask for endless entries. Values that can't be read
 * are replaced with defaults and reported once in the log.
 *
 * <p>The studio uses {@link #loadOccluders}, {@link #loadGroundProjection} and {@link #loadMaterial} for its
 * own files as well.
 */
public final class VnStagePresetLoader {
  private VnStagePresetLoader() {}

  /**
   * Reads a preset file in UTF-8 and closes the stream.
   *
   * @param id id for the preset, or blank to use the one in the file
   * @param sourcePath path for the preset, or blank to use the one in the file
   * @throws IOException if reading fails
   */
  public static VnStagePreset load(String id, String sourcePath, InputStream input) throws IOException {
    Properties props = new Properties();
    try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
      props.load(reader);
    }
    return load(id, sourcePath, props);
  }

  /**
   * Converts properties to a preset. Missing and unusable values are replaced with defaults or limited to
   * their ranges.
   *
   * @param id id for the preset, or blank to use the one in the properties
   * @param sourcePath path for the preset, or blank to use the one in the properties
   * @param props the properties; {@code null} gives a neutral preset
   */
  public static VnStagePreset load(String id, String sourcePath, Properties props) {
    if (props == null) props = new Properties();
    VnStagePreset.BackgroundGrade grade = new VnStagePreset.BackgroundGrade(
        props.getProperty("bgTintColor", "#FFFFFF"),
        unitValue(props.getProperty("bgTintStrength"), 0.0),
        signedUnitValue(props.getProperty("bgSaturation"), 0.0),
        signedUnitValue(props.getProperty("bgContrast"), 0.0),
        props.getProperty("bgOverlayColor", "#000000"),
        unitValue(props.getProperty("bgOverlayOpacity"), 0.0),
        props.getProperty("bgTintBlend", "Normal"),
        props.getProperty("bgOverlayBlend", "Soft Light"),
        Scalars.clamp(doubleValue(props.getProperty("bgExposure"), 0), -4, 4)
    );
    List<VnStagePreset.Light> lights = new ArrayList<>();
    int lightCount = Math.min(props.size(), intValue(props.getProperty("lights"), 0));
    for (int i = 0; i < lightCount; i++) {
      String prefix = "light." + i + ".";
      lights.add(new VnStagePreset.Light(
          props.getProperty(prefix + "name", "Light " + (i + 1)),
          VnStagePreset.LightType.from(props.getProperty(prefix + "shape")),
          VnStagePreset.LightLayer.from(props.getProperty(prefix + "layer")),
          unitValue(props.getProperty(prefix + "position"), 0.5, 0),
          unitValue(props.getProperty(prefix + "position"), 0.35, 1),
          unitValue(props.getProperty(prefix + "source"), 0.38, 0),
          unitValue(props.getProperty(prefix + "source"), 0.17, 1),
          props.getProperty(prefix + "color", "#FFD7A8"),
          unitValue(props.getProperty(prefix + "intensity"), 0.42),
          Scalars.clamp(unitValue(props.getProperty(prefix + "radius"), 0.22), 0.05, 0.80),
          unitValue(props.getProperty(prefix + "softness"), 0.55),
          unitValue(props.getProperty(prefix + "silhouette"), 0.28),
          boolValue(props.getProperty(prefix + "muted"), false),
          boolValue(props.getProperty(prefix + "locked"), false),
          boolValue(props.getProperty(prefix + "solo"), false),
          props.getProperty(prefix + "group", ""),
          parsePoints(props.getProperty(prefix + "polygon")),
          VnStagePreset.LightBlend.from(props.getProperty(prefix + "blend")),
          VnStagePreset.LightFalloff.from(props.getProperty(prefix + "falloff")),
          boolValue(props.getProperty(prefix + "castsShadows"),
              VnStagePreset.LightType.from(props.getProperty(prefix + "shape")) != VnStagePreset.LightType.AMBIENT),
          VnStagePreset.ShadowQuality.from(props.getProperty(prefix + "shadowQuality")),
          doubleValue(props.getProperty(prefix + "beamAngle"), 0),
          unitValue(props.getProperty(prefix + "areaAspect"), 0),
          loadGroundProjection(props, prefix)
      ));
    }

    List<VnStagePreset.ResponseZone> responseZones = new ArrayList<>();
    int zoneCount = Math.min(props.size(), intValue(props.getProperty("zones"), 0));
    for (int i = 0; i < zoneCount; i++) {
      String prefix = "zone." + i + ".";
      String boundsRaw = props.getProperty(prefix + "bounds", "");
      double[] bounds = parseBounds(boundsRaw, new double[]{0.25, 0.25, 0.50, 0.50});
      responseZones.add(new VnStagePreset.ResponseZone(
          props.getProperty(prefix + "name", "Zone " + (i + 1)),
          Scalars.clamp(bounds[0], 0.0, 1.0),
          Scalars.clamp(bounds[1], 0.0, 1.0),
          Scalars.clamp(bounds[2], 0.0, 1.0),
          Scalars.clamp(bounds[3], 0.0, 1.0),
          doubleValue(props.getProperty(prefix + "rotation"), 0.0),
          VnStagePreset.SurfaceClass.from(props.getProperty(prefix + "surface")),
          signedUnitValue(props.getProperty(prefix + "depthBias"), 0.0),
          Scalars.clamp(doubleValue(props.getProperty(prefix + "responseScale"), 1.0), 0.1, 2.5),
          parsePoints(props.getProperty(prefix + "polygon")),
          new VnStagePreset.ZoneGrade(props.getProperty(prefix + "color", "#FFFFFF"),
              unitValue(props.getProperty(prefix + "strength"), 0),
              signedUnitValue(props.getProperty(prefix + "saturation"), 0),
              signedUnitValue(props.getProperty(prefix + "contrast"), 0),
              unitValue(props.getProperty(prefix + "feather"), 0.15),
              props.getProperty(prefix + "blend", "Normal").trim())
      ));
    }

    String resolvedId = id == null || id.isBlank()
        ? props.getProperty("jvn.stagePreset.id", "")
        : id;
    String resolvedSourcePath = sourcePath == null || sourcePath.isBlank()
        ? props.getProperty("jvn.stagePreset.file", "")
        : sourcePath;
    return new VnStagePreset(
        resolvedId,
        resolvedSourcePath,
        boolValue(props.getProperty("jvn.stagePreset.useSceneBackground"), false)
            ? "" : props.getProperty("background", "").trim(),
        props.getProperty("character", "").trim(),
        grade,
        lights,
        loadOccluders(props),
        responseZones,
        loadMaterial(props),
        new VnStagePreset.SubjectGrade(props.getProperty("color", "#FFFFFF"),
            unitValue(props.getProperty("strength"), 0), signedUnitValue(props.getProperty("saturation"), 0),
            signedUnitValue(props.getProperty("contrast"), 0))
    );
  }

  /**
   * Reads how a light falls on the floor.
   *
   * @param prefix start of the light's keys, such as {@code light.0.}
   * @return the projection, or {@code null} if the light has none
   */
  public static VnStagePreset.GroundProjection loadGroundProjection(Properties props, String prefix) {
    String raw = props.getProperty(prefix + "ground", "");
    if (raw.isBlank()) return null;
    double[] values = parseBounds(raw, new double[]{0.5, 0.7, 0.25, 0.5});
    return new VnStagePreset.GroundProjection(values[0], values[1], values[2], values[3],
        unitValue(props.getProperty(prefix + "floorLight"), 0), doubleValue(props.getProperty(prefix + "floorExposure"), 0));
  }

  /**
   * Reads the shapes that cast shadows. Those with fewer than three corners are left out. A shape without a
   * kind is a box if it has bounds, and a polygon otherwise.
   */
  public static List<VnStagePreset.Occluder> loadOccluders(Properties props) {
    List<VnStagePreset.Occluder> occluders = new ArrayList<>();
    int occluderCount = Math.min(props.size(), intValue(props.getProperty("occluders"), 0));
    for (int i = 0; i < occluderCount; i++) {
      String prefix = "occluder." + i + ".";
      List<VnStagePreset.Point> polygon = parsePoints(props.getProperty(prefix + "polygon"));
      String boundsValue = props.getProperty(prefix + "bounds", "");
      double[] values = parseBounds(boundsValue, new double[4]);
      VnStagePreset.Bounds bounds = boundsValue.isBlank() ? null
          : new VnStagePreset.Bounds(values[0], values[1], values[2], values[3]);
      VnStagePreset.OccluderShape shape = VnStagePreset.OccluderShape.from(
          props.getProperty(prefix + "shape", bounds == null ? "polygon" : "box"));
      VnStagePreset.Occluder blocker = new VnStagePreset.Occluder(
          props.getProperty(prefix + "name", "Occluder " + (i + 1)),
          unitValue(props.getProperty(prefix + "opacity"), 0.85),
          unitValue(props.getProperty(prefix + "softness"), 0.12),
          boolValue(props.getProperty(prefix + "enabled"), true),
          polygon, shape, bounds,
          doubleValue(props.getProperty(prefix + "contactY"), -1),
          doubleValue(props.getProperty(prefix + "heightScale"), 1),
          doubleValue(props.getProperty(prefix + "footprintDepth"), 0),
          boolValue(props.getProperty(prefix + "roundFootprint"), false),
          loadSurfaceTone(props, prefix),
          parseFloorContacts(props.getProperty(prefix + "floorContacts")),
          unitValue(props.getProperty(prefix + "shadowFade"), 0),
          loadShadowFraming(props.getProperty(prefix + "shadowFraming"))
      );
      if (blocker.polygon().size() >= 3) occluders.add(blocker);
    }

    return occluders;
  }

  /**
   * Reads the five numbers of a shadow adjustment: horizontal and vertical offset, both scales and the angle.
   * Returns {@code null} if there aren't exactly five.
   */
  private static VnStagePreset.ShadowFraming loadShadowFraming(String raw) {
    if (raw == null || raw.isBlank()) return null;
    String[] pieces = raw.split(",");
    if (pieces.length != 5) return null;
    return new VnStagePreset.ShadowFraming(doubleValue(pieces[0], 0), doubleValue(pieces[1], 0),
        doubleValue(pieces[2], 1), doubleValue(pieces[3], 1), doubleValue(pieces[4], 0));
  }

  /**
   * Reads the floor heights of an outline's corners. Returns an empty list if any of them isn't a number from 0
   * through 1, because the others would then belong to the wrong corners.
   */
  private static List<Double> parseFloorContacts(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<Double> contacts = new ArrayList<>();
    for (String coordinate : raw.split(",")) {
      double value = doubleValue(coordinate, Double.NaN);
      if (!Double.isFinite(value) || value < 0 || value > 1) return List.of();
      contacts.add(value);
    }
    return contacts;
  }

  /** Reads the brightness change of an occluder's own picture. Returns {@code null} if it changes nothing. */
  private static VnStagePreset.SurfaceTone loadSurfaceTone(Properties props, String prefix) {
    double exposure = doubleValue(props.getProperty(prefix + "surfaceExposure"), 0);
    double contrast = doubleValue(props.getProperty(prefix + "surfaceContrast"), 0);
    return exposure == 0 && contrast == 0 ? null : new VnStagePreset.SurfaceTone(exposure, contrast);
  }

  /**
   * Reads the character's surface. Missing values are replaced with defaults, and blank layer names are left
   * out.
   */
  public static VnStagePreset.SubjectMaterial loadMaterial(Properties props) {
    List<String> subjectLayers = new ArrayList<>();
    int layerCount = Math.min(props.size(), intValue(props.getProperty("material.layers"), 0));
    for (int i = 0; i < layerCount; i++) {
      String layer = props.getProperty("material.layer." + i, "").strip();
      if (!layer.isEmpty()) subjectLayers.add(layer);
    }
    return new VnStagePreset.SubjectMaterial(
        props.getProperty("material.normalMap", ""), unitValue(props.getProperty("material.normalStrength"), 0.7),
        unitValue(props.getProperty("material.specular"), 0.2),
        Scalars.clamp(doubleValue(props.getProperty("material.gloss"), 32), 2, 128), subjectLayers);
  }

  /**
   * Reads points written as {@code x,y;x,y}. Pairs without two parts are skipped, and coordinates that can't be
   * read become 0.5. All coordinates are limited to 0 through 1.
   */
  private static List<VnStagePreset.Point> parsePoints(String raw) {
    List<VnStagePreset.Point> points = new ArrayList<>();
    if (raw == null || raw.isBlank()) return points;
    for (String pair : raw.split(";")) {
      String[] xy = pair.split(",");
      if (xy.length != 2) continue;
      points.add(new VnStagePreset.Point(
          Scalars.clamp(doubleValue(xy[0], 0.5), 0.0, 1.0),
          Scalars.clamp(doubleValue(xy[1], 0.5), 0.0, 1.0)
      ));
    }
    return points;
  }

  /**
   * Reads four numbers separated by commas. Returns the fallback itself if there aren't exactly four, and its
   * value for each number that can't be read.
   */
  private static double[] parseBounds(String raw, double[] fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String[] parts = raw.split(",");
    if (parts.length != 4) return fallback;
    return new double[]{
        doubleValue(parts[0], fallback[0]),
        doubleValue(parts[1], fallback[1]),
        doubleValue(parts[2], fallback[2]),
        doubleValue(parts[3], fallback[3])
    };
  }

  /**
   * Reads a whole number, or returns the fallback if it can't be read. Larger numbers than an {@code int} can
   * hold are limited.
   */
  private static int intValue(String raw, int fallback) {
    return Math.clamp(WarnOnce.wholeNumber(raw, fallback, "A whole number in a stage preset"),
        Integer.MIN_VALUE, Integer.MAX_VALUE);
  }

  /**
   * Reads {@code true}, {@code yes}, {@code on} or {@code 1} and their opposites. Case doesn't matter. Returns
   * the fallback for anything else.
   */
  private static boolean boolValue(String raw, boolean fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String value = raw.trim().toLowerCase(Locale.ROOT);
    return switch (value) {
      case "true", "yes", "on", "1" -> true;
      case "false", "no", "off", "0" -> false;
      default -> fallback;
    };
  }

  /** Reads a value from 0 through 1. A number above 1 is taken as a percentage, so {@code 42} means 0.42. */
  private static double unitValue(String raw, double fallback) {
    double value = doubleValue(raw, fallback);
    if (Math.abs(value) > 1.0) value /= 100.0;
    return Scalars.clamp(value, 0.0, 1.0);
  }

  /**
   * Reads a value from -1 through 1. A number outside that range is taken as a percentage, so {@code -20} means
   * -0.2.
   */
  private static double signedUnitValue(String raw, double fallback) {
    double value = doubleValue(raw, fallback);
    if (Math.abs(value) > 1.0) value /= 100.0;
    return Scalars.clamp(value, -1.0, 1.0);
  }

  /**
   * Reads one part of a list separated by commas, limited to 0 through 1. Unlike the other methods it doesn't
   * accept percentages.
   *
   * @param index which part, counted from 0; a missing one gives the fallback
   */
  private static double unitValue(String rawPair, double fallback, int index) {
    if (rawPair == null || rawPair.isBlank()) return fallback;
    String[] parts = rawPair.split(",");
    if (index < 0 || index >= parts.length) return fallback;
    return Scalars.clamp(doubleValue(parts[index], fallback), 0.0, 1.0);
  }

  /** Reads a number. Returns the fallback for text that isn't one and for infinite values. */
  private static double doubleValue(String raw, double fallback) {
    double value = WarnOnce.number(raw, fallback, "A number in a stage preset");
    return Double.isFinite(value) ? value : fallback;
  }
}
