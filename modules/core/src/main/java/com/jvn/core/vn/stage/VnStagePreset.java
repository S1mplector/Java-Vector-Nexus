package com.jvn.core.vn.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The lighting of a stage: color changes for the background and the character, lights, shapes that cast
 * shadows, and zones that reflect light in their own way.
 *
 * <p>Presets are made in the Scene Lighting Studio, read by {@link VnStagePresetLoader} and drawn by the
 * {@code VnStage} classes of the {@code fx} module. This class only holds the values and answers which parts
 * have an effect. All positions are fractions of the stage, so a preset fits every resolution.
 *
 * <p>A preset can't be changed after it was created. Results of the lighting can therefore be cached with
 * {@link #getCacheToken} as their key.
 */
public final class VnStagePreset {
  private final String id;
  private final String sourcePath;
  private final String backgroundTag;
  private final String subjectTag;
  private final BackgroundGrade backgroundGrade;
  private final List<Light> lights;
  private final List<Occluder> occluders;
  private final List<ResponseZone> responseZones;
  /** Every value of the preset as one text, made once in the constructor. */
  private final String cacheToken;
  private final SubjectMaterial subjectMaterial;
  private final SubjectGrade subjectGrade;
  /** Whether at least one light is soloed that isn't muted or without strength. */
  private final boolean soloLights;
  private final boolean characterLighting;
  private final boolean backgroundLighting;

  /** Creates a preset with the default material and without color changes to the character. */
  public VnStagePreset(
      String id,
      String sourcePath,
      String backgroundTag,
      String subjectTag,
      BackgroundGrade backgroundGrade,
      List<Light> lights,
      List<Occluder> occluders,
      List<ResponseZone> responseZones
  ) {
    this(id, sourcePath, backgroundTag, subjectTag, backgroundGrade, lights, occluders, responseZones,
        SubjectMaterial.defaults(), SubjectGrade.defaults());
  }

  /**
   * Creates a preset. Missing texts become empty and missing settings neutral.
   *
   * @param id identifier of the preset
   * @param sourcePath file it was loaded from
   * @param backgroundTag background it was made for; empty for any
   * @param subjectTag character sprite it was made for; empty for any
   * @param backgroundGrade color changes to the background
   * @param lights the lights, first one lowest
   * @param occluders shapes that cast shadows
   * @param responseZones areas that reflect light in their own way
   * @param subjectMaterial surface of the character
   * @param subjectGrade color changes to the character
   */
  public VnStagePreset(String id, String sourcePath, String backgroundTag, String subjectTag,
      BackgroundGrade backgroundGrade, List<Light> lights, List<Occluder> occluders,
      List<ResponseZone> responseZones, SubjectMaterial subjectMaterial, SubjectGrade subjectGrade) {
    this.subjectGrade = subjectGrade == null ? SubjectGrade.defaults() : subjectGrade;
    this.subjectMaterial = subjectMaterial == null ? SubjectMaterial.defaults() : subjectMaterial;
    this.id = id == null ? "" : id.trim();
    this.sourcePath = sourcePath == null ? "" : sourcePath.trim();
    this.backgroundTag = backgroundTag == null ? "" : backgroundTag.trim();
    this.subjectTag = subjectTag == null ? "" : subjectTag.trim();
    this.backgroundGrade = backgroundGrade == null ? BackgroundGrade.defaults() : backgroundGrade;
    this.lights = lights == null ? List.of() : List.copyOf(new ArrayList<>(lights));
    this.occluders = occluders == null ? List.of() : List.copyOf(new ArrayList<>(occluders));
    this.responseZones = responseZones == null ? List.of() : List.copyOf(new ArrayList<>(responseZones));
    this.soloLights = this.lights.stream().anyMatch(light -> light.solo() && !light.muted() && light.intensity() > 0);
    this.characterLighting = this.subjectGrade.active()
        || this.responseZones.stream().anyMatch(zone -> zone.grade().active()) || this.lights.stream().anyMatch(light -> isActive(light)
        && (light.layer() == LightLayer.CHARACTER || light.silhouette() > 0));
    this.backgroundLighting = this.lights.stream().anyMatch(light -> isActive(light) && (light.layer() == LightLayer.BACKGROUND || light.groundProjection() != null))
        || this.backgroundGrade.tintStrength() != 0 || this.backgroundGrade.saturation() != 0
        || this.backgroundGrade.contrast() != 0 || this.backgroundGrade.overlayOpacity() != 0
        || this.backgroundGrade.exposure() != 0
        || this.occluders.stream().anyMatch(caster -> caster.surfaceTone() != null);
    this.cacheToken = buildCacheToken();
  }

  public String getId() { return id; }
  public String getSourcePath() { return sourcePath; }
  /** The background this preset was made for; empty for any. */
  public String getBackgroundTag() { return backgroundTag; }
  /** The character sprite this preset was made for; empty for any. */
  public String getSubjectTag() { return subjectTag; }
  public BackgroundGrade getBackgroundGrade() { return backgroundGrade; }
  public List<Light> getLights() { return lights; }
  public List<Occluder> getOccluders() { return occluders; }
  public List<ResponseZone> getResponseZones() { return responseZones; }
  /**
   * Returns a text that is equal for presets with equal settings. It serves as part of the keys for cached
   * pictures.
   */
  public String getCacheToken() { return cacheToken; }
  public SubjectMaterial getSubjectMaterial() { return subjectMaterial; }
  public SubjectGrade getSubjectGrade() { return subjectGrade; }

  /** Returns whether the preset applies to a character sprite. One without a subject applies to all. */
  public boolean matchesSubject(String sprite) {
    return subjectTag.isEmpty() || subjectTag.equals(sprite) || subjectMaterial.layers().contains(sprite);
  }

  /**
   * Returns whether a light is soloed, which switches off all others. Muted lights and those without strength
   * don't count.
   */
  public boolean hasSoloLights() { return soloLights; }

  /**
   * Returns whether characters look different with this preset, because of a color change, a zone or a light
   * that reaches them. A light behind or in front of the character reaches it if it has a rim light.
   */
  public boolean hasCharacterLighting() { return characterLighting; }

  /**
   * Returns whether the background looks different with this preset. Besides its own colors and lights, this
   * includes lights that fall on the floor and occluders with a brightness of their own.
   */
  public boolean hasBackgroundLighting() { return backgroundLighting; }

  /** Returns whether a light has any effect. If a light is soloed, only soloed ones do. */
  public boolean isActive(Light light) {
    return !light.muted() && light.intensity() > 0 && (!soloLights || light.solo());
  }

  /**
   * Joins all values for {@link #getCacheToken}. A new setting must be added here, or pictures with its old
   * value stay in the caches. Values that are records are included with their {@code toString}.
   */
  private String buildCacheToken() {
    StringBuilder sb = new StringBuilder();
    sb.append(id).append("|").append(sourcePath).append("|").append(backgroundTag).append("|").append(subjectTag);
    sb.append("|bg=").append(backgroundGrade.tintColor()).append(",")
        .append(backgroundGrade.tintStrength()).append(",")
        .append(backgroundGrade.saturation()).append(",")
        .append(backgroundGrade.contrast()).append(",")
        .append(backgroundGrade.overlayColor()).append(",")
        .append(backgroundGrade.overlayOpacity()).append(",")
        .append(backgroundGrade.tintBlend()).append(",").append(backgroundGrade.overlayBlend()).append(",")
        .append(backgroundGrade.exposure());
    for (int i = 0; i < lights.size(); i++) {
      Light light = lights.get(i);
      if (light == null) continue;
      sb.append("|l").append(i).append(":")
          .append(light.name()).append(",")
          .append(light.type().persisted()).append(",")
          .append(light.layer().persisted()).append(",")
          .append(light.sceneX()).append(",")
          .append(light.sceneY()).append(",")
          .append(light.sourceX()).append(",")
          .append(light.sourceY()).append(",")
          .append(light.color()).append(",")
          .append(light.intensity()).append(",")
          .append(light.radius()).append(",")
          .append(light.softness()).append(",")
          .append(light.silhouette()).append(",")
          .append(light.muted()).append(",")
          .append(light.locked()).append(",")
          .append(light.solo()).append(",")
          .append(light.group()).append(',').append(light.blend()).append(',')
          .append(light.falloff()).append(',').append(light.castsShadows()).append(',').append(light.shadowQuality()).append(',').append(light.beamAngle()).append(',').append(light.areaAspect()).append(',').append(light.groundProjection());
      if (light.polygon() != null && !light.polygon().isEmpty()) {
        for (Point point : light.polygon()) {
          sb.append(";").append(point.x()).append(",").append(point.y());
        }
      }
    }
    for (int i = 0; i < occluders.size(); i++) {
      Occluder occluder = occluders.get(i);
      if (occluder == null) continue;
      sb.append("|o").append(i).append(":")
          .append(occluder.name()).append(",")
          .append(occluder.opacity()).append(",")
          .append(occluder.softness()).append(",")
          .append(occluder.enabled()).append(',').append(occluder.contactY()).append(',').append(occluder.heightScale()).append(',').append(occluder.footprintDepth()).append(',').append(occluder.roundFootprint()).append(',').append(occluder.surfaceTone()).append(',').append(occluder.floorContacts()).append(',').append(occluder.shadowFade()).append(',').append(occluder.shadowFraming());
      if (occluder.polygon() != null && !occluder.polygon().isEmpty()) {
        for (Point point : occluder.polygon()) {
          sb.append(";").append(point.x()).append(",").append(point.y());
        }
      }
    }
    for (int i = 0; i < responseZones.size(); i++) {
      ResponseZone zone = responseZones.get(i);
      if (zone == null) continue;
      sb.append("|z").append(i).append(":")
          .append(zone.name()).append(",")
          .append(zone.surfaceClass().persisted()).append(",")
          .append(zone.depthBias()).append(",")
          .append(zone.responseScale()).append(",")
          .append(zone.boundsX()).append(",")
          .append(zone.boundsY()).append(",")
          .append(zone.boundsW()).append(",")
          .append(zone.boundsH()).append(",")
          .append(zone.rotationDeg()).append(",").append(zone.grade());
      if (zone.polygon() != null && !zone.polygon().isEmpty()) {
        for (Point point : zone.polygon()) {
          sb.append(";").append(point.x()).append(",").append(point.y());
        }
      }
    }
    return sb.append("|material:").append(subjectMaterial).append("|subjectGrade:").append(subjectGrade).toString();
  }

  /**
   * Color changes to the background. Strengths and opacities range from 0 through 1; saturation and contrast
   * from -1 through 1, with 0 as unchanged.
   *
   * @param tintColor color mixed into the background
   * @param tintStrength how much of it is mixed in
   * @param saturation change of the saturation
   * @param contrast change of the contrast
   * @param overlayColor color laid over the background
   * @param overlayOpacity opacity of that color
   * @param tintBlend blend mode of the tint
   * @param overlayBlend blend mode of the overlay
   * @param exposure brightness change in stops, -4 through 4
   */
  public record BackgroundGrade(
      String tintColor,
      double tintStrength,
      double saturation,
      double contrast,
      String overlayColor,
      double overlayOpacity,
      String tintBlend,
      String overlayBlend,
      double exposure
  ) {
    /** Creates settings with the normal tint, a soft light overlay and unchanged brightness. */
    public BackgroundGrade(String tintColor, double tintStrength, double saturation, double contrast,
        String overlayColor, double overlayOpacity) {
      this(tintColor, tintStrength, saturation, contrast, overlayColor, overlayOpacity, "Normal", "Soft Light", 0);
    }

    /** Returns settings that change nothing. */
    public static BackgroundGrade defaults() {
      return new BackgroundGrade("#FFFFFF", 0.0, 0.0, 0.0, "#000000", 0.0);
    }
  }

  /**
   * Color changes to the character. The ranges are those of {@link BackgroundGrade}.
   *
   * @param color color mixed into the character
   * @param strength how much of it is mixed in
   * @param saturation change of the saturation
   * @param contrast change of the contrast
   */
  public record SubjectGrade(String color, double strength, double saturation, double contrast) {
    /** Returns settings that change nothing. */
    public static SubjectGrade defaults() { return new SubjectGrade("#FFFFFF", 0, 0, 0); }

    /** Returns whether these settings change anything. */
    public boolean active() { return strength != 0 || saturation != 0 || contrast != 0; }
  }

  /**
   * How the character's surface reflects light.
   *
   * @param normalMap image with the direction of the surface at each point; empty for none
   * @param normalStrength how strongly it affects the light, 0 through 1
   * @param specular strength of highlights, 0 through 1
   * @param gloss sharpness of highlights, 2 through 128
   * @param layers layer images of the character that the preset also applies to
   */
  public record SubjectMaterial(String normalMap, double normalStrength, double specular, double gloss,
      List<String> layers) {
    public SubjectMaterial {
      normalMap = normalMap == null ? "" : normalMap.strip();
      layers = layers == null ? List.of() : List.copyOf(layers);
    }

    /** Returns the material of a character without a normal map. */
    public static SubjectMaterial defaults() { return new SubjectMaterial("", 0.7, 0.2, 32, List.of()); }
  }

  /** A point in fractional stage coordinates, with the origin in the upper-left. */
  public record Point(double x, double y) {}

  /**
   * A light on the stage. Positions are fractions of the stage size, with the origin in the upper-left.
   *
   * @param name name shown to the author
   * @param type shape of the light
   * @param layer what it falls on
   * @param sceneX horizontal position of the lit area
   * @param sceneY vertical position of the lit area
   * @param sourceX horizontal position of the light source
   * @param sourceY vertical position of the light source
   * @param color color as a hex code
   * @param intensity strength from 0 through 1
   * @param radius size as a fraction of the stage
   * @param softness how gradually the edge fades, 0 through 1
   * @param silhouette strength of the rim light around the character
   * @param muted whether the light is switched off
   * @param locked whether the editor protects it from changes
   * @param solo whether only this and other soloed lights shine
   * @param group group in the editor
   * @param polygon outline of a polygon light; empty for other shapes
   * @param blend how the light is combined with the picture
   * @param falloff how it weakens with distance
   * @param castsShadows whether occluders block it
   * @param shadowQuality how finely shadow edges are computed
   * @param beamAngle opening angle in degrees up to 175, or 0 to derive it from the radius
   * @param areaAspect proportions of an area light, 0 through 1
   * @param groundProjection how it falls on the floor, or {@code null} if it doesn't
   */
  public record Light(
      String name,
      LightType type,
      LightLayer layer,
      double sceneX,
      double sceneY,
      double sourceX,
      double sourceY,
      String color,
      double intensity,
      double radius,
      double softness,
      double silhouette,
      boolean muted,
      boolean locked,
      boolean solo,
      String group,
      List<Point> polygon,
      LightBlend blend,
      LightFalloff falloff,
      boolean castsShadows,
      ShadowQuality shadowQuality,
      double beamAngle,
      double areaAspect,
      GroundProjection groundProjection
  ) {
    /** Replaces missing options with their defaults and limits the angle and aspect to their ranges. */
    public Light {
      polygon = polygon == null ? List.of() : List.copyOf(polygon);
      blend = blend == null ? LightBlend.PHYSICAL : blend;
      falloff = falloff == null ? LightFalloff.CLASSIC : falloff;
      shadowQuality = shadowQuality == null ? ShadowQuality.SOFT : shadowQuality;
      beamAngle = Math.clamp(Double.isFinite(beamAngle) ? beamAngle : 0, 0, 175);
      areaAspect = Math.clamp(Double.isFinite(areaAspect) ? areaAspect : 0, 0, 1);
    }

    /**
     * Creates a light with the options that older presets don't have at their defaults: physical blending,
     * classic falloff, soft shadows, an automatic beam angle and no light on the floor.
     */
    public Light(String name, LightType type, LightLayer layer, double sceneX, double sceneY,
        double sourceX, double sourceY, String color, double intensity, double radius,
        double softness, double silhouette, boolean muted, boolean locked, boolean solo,
        String group, List<Point> polygon) {
      this(name, type, layer, sceneX, sceneY, sourceX, sourceY, color, intensity, radius,
          softness, silhouette, muted, locked, solo, group, polygon, LightBlend.PHYSICAL, LightFalloff.CLASSIC, true, ShadowQuality.SOFT, 0, 0, null);
    }
  }

  /**
   * How a light is combined with the picture below it. {@code PHYSICAL} and {@code NORMAL} are the same in
   * {@link #composite}.
   */
  public enum LightBlend {
    PHYSICAL("Physical"), NORMAL("Normal"), ADD("Add"), SCREEN("Screen"),
    MULTIPLY("Multiply"), OVERLAY("Overlay"), SOFT_LIGHT("Soft Light");

    private final String label;

    LightBlend(String label) {
      this.label = label;
    }

    @Override public String toString() { return label; }

    /** Returns the name used in preset files. */
    public String persisted() { return name().toLowerCase(Locale.ROOT); }

    /** Reads a mode by name or label. Case doesn't matter. Unknown names mean {@code PHYSICAL}. */
    public static LightBlend from(String raw) {
      if (raw == null) return PHYSICAL;
      String normalized = raw.strip();
      for (LightBlend mode : values()) {
        if (mode.name().equalsIgnoreCase(normalized) || mode.label.equalsIgnoreCase(normalized)) return mode;
      }
      return PHYSICAL;
    }

    /**
     * Combines one color channel with the light's.
     *
     * @param base channel of the picture, 0 through 1
     * @param light channel of the light, 0 through 1
     * @param weight how much the light counts, 0 through 1
     */
    public double composite(double base, double light, double weight) {
      double b = Math.clamp(base, 0.0, 1.0);
      double s = Math.clamp(light, 0.0, 1.0);
      double blended = switch (this) {
        case PHYSICAL, NORMAL -> s;
        case ADD -> Math.min(1.0, b + s);
        case SCREEN -> b + s - b * s;
        case MULTIPLY -> b * s;
        case OVERLAY -> b < 0.5 ? 2 * b * s : 1 - 2 * (1 - b) * (1 - s);
        case SOFT_LIGHT -> s <= 0.5
            ? b - (1 - 2 * s) * b * (1 - b)
            : b + (2 * s - 1) * (softLightCurve(b) - b);
      };
      return b + (blended - b) * Math.clamp(weight, 0.0, 1.0);
    }

    /** The curve that soft light uses for bright colors. It raises dark channels more strongly than light ones. */
    private static double softLightCurve(double base) {
      return base <= 0.25 ? ((16 * base - 12) * base + 4) * base : Math.sqrt(base);
    }
  }

  /** How a light weakens with distance from its center. */
  public enum LightFalloff {
    CLASSIC("Classic"), LINEAR("Linear"), SMOOTH("Smooth"), INVERSE_SQUARE("Inverse Square");

    private final String label;

    LightFalloff(String label) { this.label = label; }

    @Override public String toString() { return label; }

    /** Returns the name used in preset files. */
    public String persisted() { return name().toLowerCase(Locale.ROOT); }

    /** Reads a falloff by name or label. Case doesn't matter. Unknown names mean {@code CLASSIC}. */
    public static LightFalloff from(String raw) {
      if (raw == null) return CLASSIC;
      String normalized = raw.strip();
      for (LightFalloff mode : values()) {
        if (mode.name().equalsIgnoreCase(normalized) || mode.label.equalsIgnoreCase(normalized)) return mode;
      }
      return CLASSIC;
    }

    /**
     * Returns the strength of the light at a point, 0 through 1.
     *
     * @param proximity 1 at the center and 0 at the edge of the light
     * @param exponent steepness of {@code CLASSIC}; the others ignore it
     */
    public double weight(double proximity, double exponent) {
      double t = Math.clamp(proximity, 0.0, 1.0);
      return switch (this) {
        case CLASSIC -> Math.pow(t, exponent);
        case LINEAR -> t;
        case SMOOTH -> t * t * (3 - 2 * t);
        case INVERSE_SQUARE -> {
          // Finite at the emitter, with a smooth cutoff at the configured radius.
          double d = 1 - t;
          double range = 1 - d * d;
          yield range * range / (1 + 12 * d * d);
        }
      };
    }
  }

  /**
   * How a light falls on the floor. Positions are fractions of the stage, with the origin in the upper-left.
   *
   * @param groundX horizontal center of the lit spot
   * @param groundY vertical center of the lit spot, at least 0.02 below the horizon
   * @param horizon height at which the floor ends in the distance, 0 through 0.95
   * @param strength darkness of the shadows on the floor, 0 through 1
   * @param floorLight strength of the light on the floor, 0 through 1
   * @param floorExposure brightness change in stops, -4 through 4
   */
  public record GroundProjection(double groundX, double groundY, double horizon, double strength,
      double floorLight, double floorExposure) {
    /** Limits the values to their ranges. The lit spot always lies below the horizon. */
    public GroundProjection {
      horizon = Math.clamp(Double.isFinite(horizon) ? horizon : 0.25, 0, 0.95);
      groundX = Math.clamp(Double.isFinite(groundX) ? groundX : 0.5, 0, 1);
      groundY = Math.clamp(Double.isFinite(groundY) ? groundY : 0.7, horizon + 0.02, 1);
      strength = Math.clamp(Double.isFinite(strength) ? strength : 0.5, 0, 1);
      floorLight = Math.clamp(Double.isFinite(floorLight) ? floorLight : 0, 0, 1);
      floorExposure = Math.clamp(Double.isFinite(floorExposure) ? floorExposure : 0, -4, 4);
    }

    /** Creates a projection that only casts shadows and doesn't light the floor. */
    public GroundProjection(double groundX, double groundY, double horizon, double strength) {
      this(groundX, groundY, horizon, strength, 0, 0);
    }
  }

  /** How finely the edges of shadows are computed. */
  public enum ShadowQuality {
    HARD("Hard", 1), SOFT("Soft · 4 samples", 4), HIGH("Soft · 8 samples", 8);

    private final String label;
    private final int samples;

    ShadowQuality(String label, int samples) { this.label = label; this.samples = samples; }
    /** Returns how many rays are used for each point. More make the edge of a shadow smoother. */
    public int samples() { return samples; }
    /** Returns the name used in preset files. */
    public String persisted() { return name().toLowerCase(Locale.ROOT); }
    @Override public String toString() { return label; }

    /** Reads a quality by name. Case doesn't matter. Unknown names mean {@code SOFT}. */
    public static ShadowQuality from(String raw) {
      if (raw != null) for (ShadowQuality value : values()) {
        if (value.name().equalsIgnoreCase(raw.strip())) return value;
      }
      return SOFT;
    }
  }

  /** The shape of an {@link Occluder}. */
  public enum OccluderShape {
    POLYGON, BOX, ELLIPSE;

    /** Reads a shape by name. Case doesn't matter. Unknown names mean {@code POLYGON}. */
    public static OccluderShape from(String raw) {
      if (raw != null) for (OccluderShape shape : values()) {
        if (shape.name().equalsIgnoreCase(raw.strip())) return shape;
      }
      return POLYGON;
    }
  }

  /**
   * A box in fractional stage coordinates, with the origin in the upper-left.
   *
   * @param x left edge
   * @param y top edge
   * @param width width; 0 for a box without an area
   * @param height height; 0 for a box without an area
   */
  public record Bounds(double x, double y, double width, double height) {
    /** Limits the box to the stage. */
    public Bounds {
      x = Math.clamp(Double.isFinite(x) ? x : 0, 0, 1);
      y = Math.clamp(Double.isFinite(y) ? y : 0, 0, 1);
      width = Math.clamp(Double.isFinite(width) ? width : 0, 0, 1 - x);
      height = Math.clamp(Double.isFinite(height) ? height : 0, 0, 1 - y);
    }

    /**
     * Returns the corners of a rectangle or, for any other shape, an ellipse with 24 corners. Empty if the
     * box has no area.
     */
    public List<Point> outline(OccluderShape shape) {
      if (width <= 0 || height <= 0) return List.of();
      if (shape == OccluderShape.BOX) {
        return List.of(new Point(x, y), new Point(x + width, y),
            new Point(x + width, y + height), new Point(x, y + height));
      }
      var result = new ArrayList<Point>(24);
      for (int i = 0; i < 24; i++) {
        double angle = 2 * Math.PI * i / 24;
        result.add(new Point(x + (1 + Math.cos(angle)) * width / 2,
            y + (1 + Math.sin(angle)) * height / 2));
      }
      return List.copyOf(result);
    }
  }

  /**
   * A shape that blocks light and casts shadows. Positions are fractions of the stage size.
   *
   * @param name name shown to the author
   * @param opacity how much light it blocks, 0 through 1
   * @param softness how soft its shadow is, 0 through 1
   * @param enabled whether it is used
   * @param polygon outline; computed from the bounds for other shapes
   * @param shape shape of the outline
   * @param bounds box of a shape that isn't a polygon
   * @param contactY height at which it touches the floor, or -1 to derive it from the outline
   * @param heightScale factor for its height when casting shadows, 0 through 3
   * @param footprintDepth how deep it stands on the floor, 0 through 1
   * @param roundFootprint whether its base is round
   * @param surfaceTone brightness change to the object itself, or {@code null}
   * @param floorContacts floor height for each corner of the outline; empty to use {@code contactY}
   * @param shadowFade how much the shadow fades with distance, 0 through 1
   * @param shadowFraming manual adjustment of the shadow, or {@code null}
   */
  public record Occluder(String name, double opacity, double softness, boolean enabled,
      List<Point> polygon, OccluderShape shape, Bounds bounds, double contactY, double heightScale, double footprintDepth, boolean roundFootprint, SurfaceTone surfaceTone, List<Double> floorContacts, double shadowFade, ShadowFraming shadowFraming) {
    /**
     * Limits the values to their ranges. A shape without bounds becomes a polygon, and floor contacts are
     * dropped unless there is one for each corner.
     */
    public Occluder {
      shape = shape == null || bounds == null ? OccluderShape.POLYGON : shape;
      contactY = Double.isFinite(contactY) ? Math.clamp(contactY, -1, 1) : -1;
      heightScale = Math.clamp(Double.isFinite(heightScale) ? heightScale : 1, 0, 3);
      footprintDepth = Math.clamp(Double.isFinite(footprintDepth) ? footprintDepth : 0, 0, 1);
      shadowFade = Math.clamp(Double.isFinite(shadowFade) ? shadowFade : 0, 0, 1);
      polygon = shape == OccluderShape.POLYGON ? (polygon == null ? List.of() : List.copyOf(polygon)) : bounds.outline(shape);
      floorContacts = floorContacts != null && floorContacts.size() == polygon.size()
          ? List.copyOf(floorContacts) : List.of();
    }

    /** Creates a shape whose floor position is derived from its outline and whose shadow isn't adjusted. */
    public Occluder(String name, double opacity, double softness, boolean enabled, List<Point> polygon,
        OccluderShape shape, Bounds bounds) {
      this(name, opacity, softness, enabled, polygon, shape, bounds, -1, 1, 0, false, null, List.of(), 0, null);
    }

    /** Creates a polygon whose floor position is derived from its outline and whose shadow isn't adjusted. */
    public Occluder(String name, double opacity, double softness, boolean enabled, List<Point> polygon) {
      this(name, opacity, softness, enabled, polygon, OccluderShape.POLYGON, null, -1, 1, 0, false, null, List.of(), 0, null);
    }
  }

  /**
   * An adjustment by hand of the shadow on the floor, around the center of the shadow.
   *
   * @param offsetX horizontal shift as a fraction of the stage, -1 through 1
   * @param offsetY vertical shift as a fraction of the stage, -1 through 1
   * @param scaleX factor for the width, 0.1 through 4
   * @param scaleY factor for the height, 0.1 through 4
   * @param angle rotation in degrees, -180 through 180
   */
  public record ShadowFraming(double offsetX, double offsetY, double scaleX, double scaleY, double angle) {
    /** Limits the values to their ranges. By default, nothing is moved, scaled or rotated. */
    public ShadowFraming {
      offsetX = Math.clamp(Double.isFinite(offsetX) ? offsetX : 0, -1, 1);
      offsetY = Math.clamp(Double.isFinite(offsetY) ? offsetY : 0, -1, 1);
      scaleX = Math.clamp(Double.isFinite(scaleX) ? scaleX : 1, 0.1, 4);
      scaleY = Math.clamp(Double.isFinite(scaleY) ? scaleY : 1, 0.1, 4);
      angle = Math.clamp(Double.isFinite(angle) ? angle : 0, -180, 180);
    }
  }

  /**
   * A change of brightness for an object that is part of the background picture.
   *
   * @param exposure brightness change in stops, -4 through 4
   * @param contrast change of the contrast, -0.8 through 2
   */
  public record SurfaceTone(double exposure, double contrast) {
    /** Limits the exposure to -4 through 4 and the contrast to -0.8 through 2. */
    public SurfaceTone {
      exposure = Math.clamp(Double.isFinite(exposure) ? exposure : 0, -4, 4);
      contrast = Math.clamp(Double.isFinite(contrast) ? contrast : 0, -0.8, 2);
    }
  }

  /**
   * An area of the character that reflects light in its own way. Positions are fractions of the character's
   * picture.
   *
   * @param name name shown to the author
   * @param boundsX left edge
   * @param boundsY top edge
   * @param boundsW width
   * @param boundsH height
   * @param rotationDeg rotation in degrees
   * @param surfaceClass kind of surface
   * @param depthBias how far the zone is in front, -1 through 1; higher values make it a little brighter
   * @param responseScale factor for the light, 0.1 through 2.5
   * @param polygon outline, if it isn't a box
   * @param grade the zone's own color; {@code null} for none
   */
  public record ResponseZone(
      String name,
      double boundsX,
      double boundsY,
      double boundsW,
      double boundsH,
      double rotationDeg,
      SurfaceClass surfaceClass,
      double depthBias,
      double responseScale,
      List<Point> polygon,
      ZoneGrade grade
  ) {
    /** Replaces a missing color with one that changes nothing. The other values are kept as they are. */
    public ResponseZone {
      grade = grade == null ? ZoneGrade.none() : grade;
    }

    /** Returns whether the outline is used instead of the box, which takes at least three corners. */
    public boolean isPolygon() {
      return polygon != null && polygon.size() >= 3;
    }
  }

  /**
   * The color of a zone. The zone is graded like the whole character and then laid over it with the blend mode.
   *
   * @param color tint as hexadecimal text
   * @param strength how much the tint counts, 0 through 1
   * @param saturation change of the saturation, -1 through 1
   * @param contrast change of the contrast, -1 through 1
   * @param feather width of the soft edge outside the zone, as a fraction of the picture
   * @param blend name of the blend mode
   */
  public record ZoneGrade(String color, double strength, double saturation, double contrast, double feather,
      String blend) {
    /** Returns a grade that changes nothing. */
    public static ZoneGrade none() { return new ZoneGrade("#FFFFFF", 0, 0, 0, 0, "Normal"); }

    /** Returns whether the picture changes. Other modes than normal blending also change it without a tint. */
    public boolean active() {
      return strength != 0 || saturation != 0 || contrast != 0 || !"Normal".equalsIgnoreCase(blend);
    }
  }

  /** The shape of a light. */
  public enum LightType {
    RADIAL("Radial", "radial"),
    POLYGON("Polygon", "polygon"),
    CONE("Cone", "cone"),
    STRIP("Strip", "strip"),
    WINDOW("Window", "window"),
    BOUNCE("Bounce", "bounce"),
    AREA("Area", "area"),
    DIRECTIONAL("Directional", "directional"),
    AMBIENT("Ambient", "ambient");

    private final String label;
    private final String persisted;

    LightType(String label, String persisted) {
      this.label = label;
      this.persisted = persisted;
    }

    /** Returns the name used in preset files. */
    public String persisted() { return persisted; }

    /** Reads a type by name or label. Case doesn't matter. Unknown names mean {@code RADIAL}. */
    public static LightType from(String raw) {
      if (raw == null || raw.isBlank()) return RADIAL;
      String normalized = raw.trim().toLowerCase(Locale.ROOT);
      for (LightType value : values()) {
        if (value.persisted.equals(normalized) || value.label.toLowerCase(Locale.ROOT).equals(normalized)) {
          return value;
        }
      }
      return RADIAL;
    }
  }

  /** What a light falls on. */
  public enum LightLayer {
    BACKGROUND("Behind Character", "background"),
    CHARACTER("On Character", "character"),
    FOREGROUND("In Front", "foreground");

    private final String label;
    private final String persisted;

    LightLayer(String label, String persisted) {
      this.label = label;
      this.persisted = persisted;
    }

    /** Returns the name used in preset files. */
    public String persisted() { return persisted; }

    /** Reads a layer by name or label. Case doesn't matter. Unknown names mean {@code CHARACTER}. */
    public static LightLayer from(String raw) {
      if (raw == null || raw.isBlank()) return CHARACTER;
      String normalized = raw.trim().toLowerCase(Locale.ROOT);
      for (LightLayer value : values()) {
        if (value.persisted.equals(normalized) || value.label.toLowerCase(Locale.ROOT).equals(normalized)) {
          return value;
        }
      }
      return CHARACTER;
    }
  }

  /** A kind of surface, which decides how strongly light is reflected. */
  public enum SurfaceClass {
    DEFAULT("Default", "default"),
    SKIN("Skin", "skin"),
    HAIR("Hair", "hair"),
    FABRIC("Fabric", "fabric"),
    METAL("Metal", "metal"),
    GLASS("Glass", "glass");

    private final String label;
    private final String persisted;

    SurfaceClass(String label, String persisted) {
      this.label = label;
      this.persisted = persisted;
    }

    /** Returns the name used in preset files. */
    public String persisted() { return persisted; }

    /** Reads a kind by name or label. Case doesn't matter. Unknown names mean {@code DEFAULT}. */
    public static SurfaceClass from(String raw) {
      if (raw == null || raw.isBlank()) return DEFAULT;
      String normalized = raw.trim().toLowerCase(Locale.ROOT);
      for (SurfaceClass value : values()) {
        if (value.persisted.equals(normalized) || value.label.toLowerCase(Locale.ROOT).equals(normalized)) {
          return value;
        }
      }
      return DEFAULT;
    }
  }
}
