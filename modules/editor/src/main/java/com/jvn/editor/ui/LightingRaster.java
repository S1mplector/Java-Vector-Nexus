package com.jvn.editor.ui;

import java.util.List;

import com.jvn.core.math.Scalars;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import com.jvn.fx.vn.VnStageGradeBlend;
import com.jvn.fx.vn.VnStageLightField;
import com.jvn.fx.vn.VnStageLightingSupport;
import com.jvn.fx.vn.VnStageMaterial;
import com.jvn.fx.vn.VnStageShadow;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** Computes the lit and tinted character image of the Scene Lighting Studio, without any of its controls. */
final class LightingRaster {
  private LightingRaster() {}

  static final double INTERACTION_PREVIEW_SCALE = 0.62;
  static final int MAX_IDLE_PREVIEW_RASTER = 4096;
  static final int MAX_INTERACTION_PREVIEW_RASTER = 1152;

  static TintRasterSpec buildFullResolutionTintRasterSpec(Image source) {
    int sourceWidth = source == null ? 1 : Math.max(1, (int) Math.round(source.getWidth()));
    int sourceHeight = source == null ? 1 : Math.max(1, (int) Math.round(source.getHeight()));
    return new TintRasterSpec(sourceWidth, sourceHeight, false, false);
  }

  static int computePreviewRasterDimension(int sourceDimension, double drawDimension, boolean interactive) {
    int safeSource = Math.max(1, sourceDimension);
    int hardCap = interactive ? MAX_INTERACTION_PREVIEW_RASTER : MAX_IDLE_PREVIEW_RASTER;
    if (!interactive) {
      // Keep the settled preview sharp. Only the active drag/draw path should
      // fall back to a display-sized raster.
      return Math.max(1, Math.min(safeSource, hardCap));
    }
    double qualityScale = interactive ? INTERACTION_PREVIEW_SCALE : 1.0;
    int target = (int) Math.round(Math.max(1.0, drawDimension * qualityScale));
    return Math.max(1, Math.min(Math.min(safeSource, hardCap), target));
  }

  static int[] buildSourceIndexMap(int sourceSize, int targetSize) {
    int safeSource = Math.max(1, sourceSize);
    int safeTarget = Math.max(1, targetSize);
    int[] map = new int[safeTarget];
    for (int i = 0; i < safeTarget; i++) {
      map[i] = Math.min(safeSource - 1, (int) Math.floor(((i + 0.5) * safeSource) / safeTarget));
    }
    return map;
  }

  static double[] buildNormalizedMap(int size) {
    int safeSize = Math.max(1, size);
    double[] map = new double[safeSize];
    for (int i = 0; i < safeSize; i++) {
      map[i] = (i + 0.5) / safeSize;
    }
    return map;
  }

  static double[] buildSceneCoordinateMap(double start, double span, int size) {
    int safeSize = Math.max(1, size);
    double[] map = new double[safeSize];
    for (int i = 0; i < safeSize; i++) {
      map[i] = start + ((i + 0.5) / safeSize) * span;
    }
    return map;
  }

  static double zoneWeight(double nx, double ny, double zx, double zy, double zw, double zh, double feather, double rotRad, double imgAspect) {
    if (zw <= 0 || zh <= 0) return 0.0;
    // Rotate test point into the rectangle's local (un-rotated) coordinate frame.
    // We must rotate in pixel-equivalent space (aspect-corrected) so that the
    // tinting matches the overlay which rotates in pixel space via g.rotate().
    if (rotRad != 0.0) {
      double cx = zx + zw * 0.5, cy = zy + zh * 0.5;
      double cosR = Math.cos(-rotRad), sinR = Math.sin(-rotRad);
      double dx = nx - cx;
      double dy = (ny - cy) * imgAspect; // scale to pixel-proportional space
      nx = cx + dx * cosR - dy * sinR;
      ny = cy + (dx * sinR + dy * cosR) / imgAspect; // scale back
    }
    double x1 = zx, y1 = zy, x2 = zx + zw, y2 = zy + zh;
    if (nx < x1 || nx > x2 || ny < y1 || ny > y2) {
      if (feather <= 0.0) return 0.0;
      // Outside: compute distance-based falloff.
      double dx = nx < x1 ? x1 - nx : (nx > x2 ? nx - x2 : 0.0);
      double dy = ny < y1 ? y1 - ny : (ny > y2 ? ny - y2 : 0.0);
      double dist = Math.sqrt(dx * dx + dy * dy);
      if (dist >= feather) return 0.0;
      return 1.0 - dist / feather;
    }
    // Inside: always fully tinted. Feather applies outward from the boundary only.
    return 1.0;
  }

  static double polyZoneWeight(double px, double py, List<double[]> poly, double feather) {
    int n = poly.size();
    if (n < 3) return 0.0;
    // Ray-casting point-in-polygon test.
    boolean inside = false;
    for (int i = 0, j = n - 1; i < n; j = i++) {
      double yi = poly.get(i)[1], yj = poly.get(j)[1];
      double xi = poly.get(i)[0], xj = poly.get(j)[0];
      if ((yi > py) != (yj > py) &&
          px < (xj - xi) * (py - yi) / (yj - yi) + xi) {
        inside = !inside;
      }
    }
    if (inside) {
      // Inside: always fully tinted. Feather applies outward from the boundary only.
      return 1.0;
    } else {
      if (feather <= 0.0) return 0.0;
      // Outside: distance-based falloff from polygon edges.
      double minDist = Double.MAX_VALUE;
      for (int i = 0, j = n - 1; i < n; j = i++) {
        double d = pointToSegmentDist(px, py,
            poly.get(j)[0], poly.get(j)[1],
            poly.get(i)[0], poly.get(i)[1]);
        if (d < minDist) minDist = d;
      }
      if (minDist >= feather) return 0.0;
      return 1.0 - minDist / feather;
    }
  }

  static double pointToSegmentDist(double px, double py, double ax, double ay, double bx, double by) {
    double dx = bx - ax, dy = by - ay;
    double lenSq = dx * dx + dy * dy;
    if (lenSq < 1e-12) return Math.sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay));
    double t = Scalars.clampPreferMin(((px - ax) * dx + (py - ay) * dy) / lenSq, 0.0, 1.0);
    double cx = ax + t * dx, cy = ay + t * dy;
    return Math.sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy));
  }

  static double sceneLightWeightPx(double px, double py, double lightX, double lightY, double radiusPx, double softness) {
    return new VnStageLightField(VnStagePreset.LightType.RADIAL, lightX, lightY, lightX, lightY,
        radiusPx, softness, LightFalloff.CLASSIC, List.of()).weight(px, py);
  }

  static double scenePolygonLightWeightPx(double px, double py, List<double[]> polygon, double radiusPx, double softness) {
    return new VnStageLightField(VnStagePreset.LightType.POLYGON, px, py, px, py,
        radiusPx, softness, LightFalloff.CLASSIC, polygon).weight(px, py);
  }

  static int alphaAt(PixelReader reader, int x, int y, int width, int height) {
    if (reader == null || width <= 0 || height <= 0) return 0;
    int safeX = Math.max(0, Math.min(width - 1, x));
    int safeY = Math.max(0, Math.min(height - 1, y));
    return (reader.getArgb(safeX, safeY) >>> 24) & 0xFF;
  }

  static double alphaEdgeWeight(PixelReader reader, int x, int y, int width, int height) {
    if (reader == null || width <= 0 || height <= 0) return 0.0;
    int center = alphaAt(reader, x, y, width, height);
    if (center == 0) return 0.0;
    int left = alphaAt(reader, x - 1, y, width, height);
    int right = alphaAt(reader, x + 1, y, width, height);
    int up = alphaAt(reader, x, y - 1, width, height);
    int down = alphaAt(reader, x, y + 1, width, height);
    double diff = Math.max(
        Math.max(Math.abs(center - left), Math.abs(center - right)),
        Math.max(Math.abs(center - up), Math.abs(center - down))
    ) / 255.0;
    if (diff > 0.0) return Scalars.clampPreferMin(diff, 0.0, 1.0);
    double neighborOpacity = (left + right + up + down) / (4.0 * 255.0);
    return Scalars.clampPreferMin(1.0 - neighborOpacity, 0.0, 1.0);
  }

  static double linearLuminance(double r, double g, double b) {
    return Scalars.clampPreferMin(
        0.2126 * srgbToLinear(r) + 0.7152 * srgbToLinear(g) + 0.0722 * srgbToLinear(b),
        0.0,
        1.0
    );
  }

  static double applySceneLightChannel(double base, double light, double influence, double albedo, boolean rim) {
    double safeBase = Scalars.clampPreferMin(base, 0.0, 1.0);
    double safeLight = Scalars.clampPreferMin(light, 0.0, 1.0);
    double strength = Math.max(0.0, influence);
    if (strength <= 1e-6) return safeBase;
    double safeAlbedo = Scalars.clampPreferMin(albedo, 0.0, 1.0);
    double exposure = strength * (rim ? 1.85 : 1.35) * (0.55 + 0.45 * Math.sqrt(Math.max(0.02, safeAlbedo)));
    double litLinear = 1.0 - Math.exp(-(srgbToLinear(safeBase) + srgbToLinear(safeLight) * exposure));
    double lit = linearToSrgb(Scalars.clampPreferMin(litLinear, 0.0, 1.0));
    double blendWeight = Scalars.clampPreferMin(strength * (rim ? 0.92 : 0.78), 0.0, 1.0);
    return Scalars.clampPreferMin(safeBase * (1.0 - blendWeight) + lit * blendWeight, 0.0, 1.0);
  }

  static double applyBlend(double base, double tone, double weight, int mode) {
    return VnStageGradeBlend.composite(base, tone, weight, mode);
  }

  static int blendModeIndex(String mode) {
    return VnStageGradeBlend.index(LightingValues.canonicalBlendMode(mode, "Normal"));
  }

  static double srgbToLinear(double value) {
    double v = Scalars.clampPreferMin(value, 0.0, 1.0);
    if (v <= 0.04045) return v / 12.92;
    return Math.pow((v + 0.055) / 1.055, 2.4);
  }

  static double linearToSrgb(double value) {
    double v = Scalars.clampPreferMin(value, 0.0, 1.0);
    if (v <= 0.0031308) return v * 12.92;
    return 1.055 * Math.pow(v, 1.0 / 2.4) - 0.055;
  }

  /** Identifies a rendered image by everything that {@link #render} takes from the studio's controls. */
  static String tintKey(String tag, Image source, CharacterRenderContext context, TintRasterSpec rasterSpec,
      SubjectGrade grade, List<TintZone> zones, List<SceneLight> lights) {
    StringBuilder sb = new StringBuilder();
    sb.append(ImageToolSupport.trimPath(tag))
        .append("|").append(source.getWidth()).append("x").append(source.getHeight())
        .append("|raster:")
        .append(rasterSpec == null ? "full" : rasterSpec.cacheToken())
        .append(":")
        .append(rasterSpec == null ? (int) Math.round(source.getWidth()) : rasterSpec.outputWidth())
        .append("x")
        .append(rasterSpec == null ? (int) Math.round(source.getHeight()) : rasterSpec.outputHeight())
        .append("|").append(LightingValues.colorToHex(grade.color()))
        .append("|").append(LightingValues.formatDouble(grade.strength()))
        .append("|").append(LightingValues.formatDouble(grade.saturation()))
        .append("|").append(LightingValues.formatDouble(grade.contrast()));
    for (int i = 0; i < zones.size(); i++) {
      TintZone z = zones.get(i);
      sb.append("|z").append(i).append(":")
          .append(LightingValues.formatDouble(z.boundsX)).append(",").append(LightingValues.formatDouble(z.boundsY)).append(",")
          .append(LightingValues.formatDouble(z.boundsW)).append(",").append(LightingValues.formatDouble(z.boundsH)).append(",")
          .append(LightingValues.colorToHex(z.color)).append(",")
          .append(LightingValues.formatDouble(z.strength)).append(",").append(LightingValues.formatDouble(z.saturation)).append(",")
          .append(LightingValues.formatDouble(z.contrast)).append(",").append(LightingValues.formatDouble(z.feather)).append(",")
          .append(LightingValues.formatDouble(z.rotation)).append(",").append(LightingValues.canonicalBlendMode(z.blendMode, "Normal"));
      if (z.isPolygon()) {
        sb.append(",poly");
        for (double[] pt : z.polygon) {
          sb.append(";").append(LightingValues.formatDouble(pt[0])).append(",").append(LightingValues.formatDouble(pt[1]));
        }
      }
    }
    if (!lights.isEmpty()) {
      sb.append("|ctx:")
          .append(LightingValues.formatDouble(context.canvasWidth())).append(",")
          .append(LightingValues.formatDouble(context.canvasHeight())).append(",")
          .append(LightingValues.formatDouble(context.drawX())).append(",")
          .append(LightingValues.formatDouble(context.drawY())).append(",")
          .append(LightingValues.formatDouble(context.drawWidth())).append(",")
          .append(LightingValues.formatDouble(context.drawHeight()));
      for (int i = 0; i < lights.size(); i++) {
        SceneLight light = lights.get(i);
        sb.append("|l").append(i).append(":")
            .append(LightingValues.formatDouble(light.sceneX)).append(",")
            .append(LightingValues.formatDouble(light.sceneY)).append(",")
            .append(LightingValues.formatDouble(light.sourceX)).append(",")
            .append(LightingValues.formatDouble(light.sourceY)).append(",")
            .append(LightingValues.colorToHex(light.color)).append(",")
            .append(LightingValues.formatDouble(light.intensity)).append(",")
            .append(LightingValues.formatDouble(light.radius)).append(",")
            .append(LightingValues.formatDouble(light.softness)).append(",")
            .append(LightingValues.formatDouble(light.silhouette)).append(",")
            .append(light.shape == null ? SceneLightShape.RADIAL.persistedValue() : light.shape.persistedValue()).append(",")
            .append(light.layer == null ? SceneLightLayer.CHARACTER.persistedValue() : light.layer.persistedValue());
        if (light.isPolygon()) {
          sb.append(",poly");
          for (double[] pt : light.polygon) {
            sb.append(";").append(LightingValues.formatDouble(pt[0])).append(",").append(LightingValues.formatDouble(pt[1]));
          }
        }
      }
    }
    return sb.toString();
  }

  record CharacterRenderContext(
      double canvasWidth,
      double canvasHeight,
      double drawX,
      double drawY,
      double drawWidth,
      double drawHeight
  ) {
    boolean hasDrawableArea() {
      return canvasWidth > 1.0 && canvasHeight > 1.0 && drawWidth > 1.0 && drawHeight > 1.0;
    }
  }

  record TintRasterSpec(
      int outputWidth,
      int outputHeight,
      boolean preview,
      boolean interaction
  ) {
    String cacheToken() {
      return preview ? (interaction ? "preview-interaction" : "preview") : "full";
    }
  }

  /** The tint of the whole character, in the ranges of the studio's sliders. */
  record SubjectGrade(Color color, double strength, double saturation, double contrast) {}

  /**
   * Draws the character with its grade, then the zones in order, then the lights.
   *
   * @param source an image whose pixels can be read
   * @param rig the same lights as {@code lights}, in the same order, with the occluders that shade them
   */
  static Image render(Image source, CharacterRenderContext context, TintRasterSpec spec, SubjectGrade grade,
      List<TintZone> zones, List<SceneLight> lights, VnStagePreset rig, VnStageMaterial material) {
    int sourceWidth = (int) Math.max(1, Math.round(source.getWidth()));
    int sourceHeight = (int) Math.max(1, Math.round(source.getHeight()));
    int width = Math.max(1, Math.min(sourceWidth, spec.outputWidth()));
    int height = Math.max(1, Math.min(sourceHeight, spec.outputHeight()));
    WritableImage out = new WritableImage(width, height);
    PixelReader reader = source.getPixelReader();
    PixelWriter writer = out.getPixelWriter();
    int[] sourceXMap = buildSourceIndexMap(sourceWidth, width);
    int[] sourceYMap = buildSourceIndexMap(sourceHeight, height);
    double[] normalizedX = buildNormalizedMap(width);
    double[] normalizedY = buildNormalizedMap(height);
    double[] sceneXMap = buildSceneCoordinateMap(context.drawX(), context.drawWidth(), width);
    double[] sceneYMap = buildSceneCoordinateMap(context.drawY(), context.drawHeight(), height);

    double tintStrength = Scalars.clampPreferMin(grade.strength() / 100.0, 0.0, 1.0);
    double satAdjust = Scalars.clampPreferMin(grade.saturation() / 100.0, -1.0, 1.0);
    double conAdjust = Scalars.clampPreferMin(grade.contrast() / 100.0, -1.0, 1.0);
    Color tint = grade.color() == null ? Color.WHITE : grade.color();
    double tr = tint.getRed();
    double tg = tint.getGreen();
    double tb = tint.getBlue();

    // Pre-compute zone parameters for performance.
    int zoneCount = zones.size();
    double[] zx = new double[zoneCount], zy = new double[zoneCount];
    double[] zw = new double[zoneCount], zh = new double[zoneCount];
    double[] zStr = new double[zoneCount], zSat = new double[zoneCount], zCon = new double[zoneCount];
    double[] zFeath = new double[zoneCount];
    double[] zRot = new double[zoneCount]; // rotation in radians
    double[] zcr = new double[zoneCount], zcg = new double[zoneCount], zcb = new double[zoneCount];
    int[] zBlend = new int[zoneCount];
    @SuppressWarnings("unchecked")
    List<double[]>[] zPoly = new List[zoneCount]; // null = rectangle, non-null = polygon
    for (int i = 0; i < zoneCount; i++) {
      TintZone zone = zones.get(i);
      zx[i] = zone.boundsX;
      zy[i] = zone.boundsY;
      zw[i] = zone.boundsW;
      zh[i] = zone.boundsH;
      zStr[i] = Scalars.clampPreferMin(zone.strength / 100.0, 0.0, 1.0);
      zSat[i] = Scalars.clampPreferMin(zone.saturation / 100.0, -1.0, 1.0);
      zCon[i] = Scalars.clampPreferMin(zone.contrast / 100.0, -1.0, 1.0);
      zFeath[i] = Scalars.clampPreferMin(zone.feather / 100.0, 0.0, 1.0);
      zRot[i] = Math.toRadians(zone.rotation);
      zcr[i] = zone.color.getRed();
      zcg[i] = zone.color.getGreen();
      zcb[i] = zone.color.getBlue();
      zBlend[i] = blendModeIndex(zone.blendMode);
      zPoly[i] = zone.isPolygon() ? zone.polygon : null;
    }

    int lightCount = lights.size();
    double[] lightPx = new double[lightCount];
    double[] lightPy = new double[lightCount];
    double[] lightSourcePx = new double[lightCount];
    double[] lightSourcePy = new double[lightCount];
    double[] lightIntensity = new double[lightCount];
    double[] lightSilhouette = new double[lightCount];
    double[] lightR = new double[lightCount];
    double[] lightG = new double[lightCount];
    double[] lightB = new double[lightCount];
    SceneLightLayer[] lightLayer = new SceneLightLayer[lightCount];
    LightBlend[] lightBlend = new LightBlend[lightCount];
    VnStageLightField[] fields = new VnStageLightField[lightCount];
    VnStagePreset.Light[] activeLights = new VnStagePreset.Light[lightCount];
    List<VnStageShadow> shadows = VnStageShadow.prepare(rig.getOccluders(), context.canvasWidth(), context.canvasHeight());
    double lightHeight = Math.max(1, Math.min(context.canvasWidth(), context.canvasHeight()) * 0.20);
    for (int i = 0; i < lightCount; i++) {
      SceneLight light = lights.get(i);
      VnStagePreset.Light runtimeLight = rig.getLights().get(i);
      if (!rig.isActive(runtimeLight)) continue;
      fields[i] = VnStageLightField.forLight(runtimeLight, context.canvasWidth(), context.canvasHeight(), 1);
      activeLights[i] = runtimeLight;
      lightPx[i] = light.sceneX * context.canvasWidth();
      lightPy[i] = light.sceneY * context.canvasHeight();
      lightSourcePx[i] = light.sourceX * context.canvasWidth();
      lightSourcePy[i] = light.sourceY * context.canvasHeight();
      lightIntensity[i] = runtimeLight.intensity();
      lightBlend[i] = light.blend;
      lightSilhouette[i] = runtimeLight.silhouette();
      lightR[i] = light.color.getRed();
      lightG[i] = light.color.getGreen();
      lightB[i] = light.color.getBlue();
      lightLayer[i] = light.layer;
    }

    double imgAspect = (double) width / height; // for aspect-correct rotation

    for (int y = 0; y < height; y++) {
      int sourceY = sourceYMap[y];
      double ny = normalizedY[y];
      double sceneY = sceneYMap[y];
      for (int x = 0; x < width; x++) {
        int sourceX = sourceXMap[x];
        int argb = reader.getArgb(sourceX, sourceY);
        int a = (argb >>> 24) & 0xFF;
        if (a == 0) {
          writer.setArgb(x, y, argb);
          continue;
        }
        double r = ((argb >>> 16) & 0xFF) / 255.0;
        double g = ((argb >>> 8) & 0xFF) / 255.0;
        double b = (argb & 0xFF) / 255.0;

        // Global tint pass.
        double lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        r = lum + (r - lum) * (1.0 + satAdjust);
        g = lum + (g - lum) * (1.0 + satAdjust);
        b = lum + (b - lum) * (1.0 + satAdjust);
        r = (r - 0.5) * (1.0 + conAdjust) + 0.5;
        g = (g - 0.5) * (1.0 + conAdjust) + 0.5;
        b = (b - 0.5) * (1.0 + conAdjust) + 0.5;
        r = r * (1.0 - tintStrength) + tr * tintStrength;
        g = g * (1.0 - tintStrength) + tg * tintStrength;
        b = b * (1.0 - tintStrength) + tb * tintStrength;

        // Per-zone tint passes (applied in order, composited on top).
        double nx = normalizedX[x];
        for (int i = 0; i < zoneCount; i++) {
          double weight = zPoly[i] != null
              ? polyZoneWeight(nx, ny, zPoly[i], zFeath[i])
              : zoneWeight(nx, ny, zx[i], zy[i], zw[i], zh[i], zFeath[i], zRot[i], imgAspect);
          if (weight <= 0.0) continue;
          double effStr = zStr[i];

          // Compute zone-tinted pixel from the current (already globally-tinted) color.
          double zl = 0.2126 * r + 0.7152 * g + 0.0722 * b;
          double zr = zl + (r - zl) * (1.0 + zSat[i]);
          double zgg = zl + (g - zl) * (1.0 + zSat[i]);
          double zb = zl + (b - zl) * (1.0 + zSat[i]);
          zr = (zr - 0.5) * (1.0 + zCon[i]) + 0.5;
          zgg = (zgg - 0.5) * (1.0 + zCon[i]) + 0.5;
          zb = (zb - 0.5) * (1.0 + zCon[i]) + 0.5;
          zr = zr * (1.0 - effStr) + zcr[i] * effStr;
          zgg = zgg * (1.0 - effStr) + zcg[i] * effStr;
          zb = zb * (1.0 - effStr) + zcb[i] * effStr;

          // Apply blend mode.
          r = applyBlend(r, zr, weight, zBlend[i]);
          g = applyBlend(g, zgg, weight, zBlend[i]);
          b = applyBlend(b, zb, weight, zBlend[i]);
        }

        if (lightCount > 0 && context.hasDrawableArea()) {
          double sceneX = sceneXMap[x];
          int normal = material.sample(nx, ny);
          double edgeFactor = 0.0;
          double edgeNormalX = 0.0;
          double edgeNormalY = 0.0;
          boolean edgeSampled = false;
          for (int i = 0; i < lightCount; i++) {
            if (lightIntensity[i] == 0) continue;
            double weight = fields[i].weight(sceneX, sceneY);
            if (weight > 0 && activeLights[i].castsShadows() && activeLights[i].groundProjection() == null) {
              weight *= fields[i].transmission(shadows, sceneX, sceneY, activeLights[i].shadowQuality());
            }
            if (weight <= 0.0) continue;
            if (lightLayer[i] == SceneLightLayer.CHARACTER) {
              double influence = weight * lightIntensity[i]
                  * VnStageLightingSupport.sceneLightDirectionalBias(
                      sceneX,
                      sceneY,
                      lightPx[i],
                      lightPy[i],
                      lightSourcePx[i],
                      lightSourcePy[i])
                  * material.response(normal, lightSourcePx[i] - sceneX, lightSourcePy[i] - sceneY, lightHeight);
              if (lightBlend[i] != LightBlend.PHYSICAL) {
                r = lightBlend[i].composite(r, lightR[i], influence);
                g = lightBlend[i].composite(g, lightG[i], influence);
                b = lightBlend[i].composite(b, lightB[i], influence);
                continue;
              }
              double albedo = linearLuminance(r, g, b);
              r = applySceneLightChannel(r, lightR[i], influence, albedo, false);
              g = applySceneLightChannel(g, lightG[i], influence, albedo, false);
              b = applySceneLightChannel(b, lightB[i], influence, albedo, false);
              double tintWeight = Scalars.clampPreferMin(influence * (0.10 + 0.10 * (1.0 - albedo)), 0.0, 0.28);
              r = applyBlend(r, lightR[i], tintWeight, 4);
              g = applyBlend(g, lightG[i], tintWeight, 4);
              b = applyBlend(b, lightB[i], tintWeight, 4);
              continue;
            }
            if (lightSilhouette[i] <= 0.0) continue;
            if (!edgeSampled) {
              int left = alphaAt(reader, sourceX - 1, sourceY, sourceWidth, sourceHeight);
              int right = alphaAt(reader, sourceX + 1, sourceY, sourceWidth, sourceHeight);
              int up = alphaAt(reader, sourceX, sourceY - 1, sourceWidth, sourceHeight);
              int down = alphaAt(reader, sourceX, sourceY + 1, sourceWidth, sourceHeight);
              double diff = Math.max(
                  Math.max(Math.abs(a - left), Math.abs(a - right)),
                  Math.max(Math.abs(a - up), Math.abs(a - down))
              ) / 255.0;
              edgeFactor = diff > 0.0
                  ? Scalars.clampPreferMin(diff, 0.0, 1.0)
                  : Scalars.clampPreferMin(1.0 - ((left + right + up + down) / (4.0 * 255.0)), 0.0, 1.0);
              edgeNormalX = left - right;
              edgeNormalY = up - down;
              double normalLength = Math.hypot(edgeNormalX, edgeNormalY);
              if (normalLength > 1e-6) {
                edgeNormalX /= normalLength;
                edgeNormalY /= normalLength;
              } else {
                edgeNormalX = 0.0;
                edgeNormalY = 0.0;
              }
              edgeSampled = true;
            }
            if (edgeFactor <= 0.0) continue;
            double lightDirX = lightSourcePx[i] - sceneX;
            double lightDirY = lightSourcePy[i] - sceneY;
            double lightDirLength = Math.hypot(lightDirX, lightDirY);
            double facing = 1.0;
            if (lightDirLength > 1e-6 && (Math.abs(edgeNormalX) > 1e-6 || Math.abs(edgeNormalY) > 1e-6)) {
              facing = Scalars.clampPreferMin(
                  edgeNormalX * (lightDirX / lightDirLength) + edgeNormalY * (lightDirY / lightDirLength),
                  0.0,
                  1.0
              );
            }
            double directionalFactor = 0.28 + 0.72 * facing;
            double rimWeight = weight * lightIntensity[i] * lightSilhouette[i] * edgeFactor * directionalFactor;
            double rimBoost = lightLayer[i] == SceneLightLayer.BACKGROUND ? 1.35 : 1.08;
            double albedo = linearLuminance(r, g, b);
            if (lightBlend[i] == LightBlend.PHYSICAL) {
              r = applySceneLightChannel(r, lightR[i], rimWeight * rimBoost, albedo, true);
              g = applySceneLightChannel(g, lightG[i], rimWeight * rimBoost, albedo, true);
              b = applySceneLightChannel(b, lightB[i], rimWeight * rimBoost, albedo, true);
            } else {
              r = lightBlend[i].composite(r, lightR[i], rimWeight * rimBoost);
              g = lightBlend[i].composite(g, lightG[i], rimWeight * rimBoost);
              b = lightBlend[i].composite(b, lightB[i], rimWeight * rimBoost);
            }
            double rimTintWeight = Scalars.clampPreferMin(rimWeight * 0.20, 0.0, 0.34);
            r = applyBlend(r, lightR[i], rimTintWeight, 4);
            g = applyBlend(g, lightG[i], rimTintWeight, 4);
            b = applyBlend(b, lightB[i], rimTintWeight, 4);
          }
        }

        int rr = (int) Math.round(Scalars.clampPreferMin(r, 0.0, 1.0) * 255.0);
        int gg = (int) Math.round(Scalars.clampPreferMin(g, 0.0, 1.0) * 255.0);
        int bb = (int) Math.round(Scalars.clampPreferMin(b, 0.0, 1.0) * 255.0);
        writer.setArgb(x, y, (a << 24) | (rr << 16) | (gg << 8) | bb);
      }
    }
    return out;
  }
}
