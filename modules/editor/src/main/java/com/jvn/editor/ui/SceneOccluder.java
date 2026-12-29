package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.OccluderShape;

/**
 * A shadow caster being edited in the Scene Lighting Studio: a shape in the scene that blocks light and throws
 * a shadow on the floor. It is a plain, mutable object that the studio changes directly.
 *
 * <p>The outline is in fractions of the scene; opacity and softness are percentages. All other values already
 * have the units of the game, see {@link VnStagePreset.Occluder}.
 */
final class SceneOccluder {
  String name;
  double opacity;
  double softness;
  boolean enabled;
  /** Outline as x and y of each corner. For other shapes than a polygon, it is computed from {@link #bounds}. */
  List<double[]> polygon;
  OccluderShape shape = OccluderShape.POLYGON;
  /** Box of a shape that isn't a polygon, or {@code null}. */
  VnStagePreset.Bounds bounds;
  /** Height at which the caster touches the floor, or -1 to derive it from the outline. */
  double contactY = -1;
  /** Factor for the height of the caster when its shadow is computed. */
  double heightScale = 1;
  /** How deep the caster stands on the floor, 0 through 1. */
  double footprintDepth;
  /** Whether the base is round. */
  boolean roundFootprint;
  /** Brightness change to the object itself, or {@code null} for none. */
  VnStagePreset.SurfaceTone surfaceTone;
  /** Floor height for each corner of the outline. Empty to use {@link #contactY} for all. */
  List<Double> floorContacts = List.of();
  /** How much the shadow fades with distance, 0 through 1. */
  double shadowFade;
  /** Manual adjustment of the shadow's position, size and angle, or {@code null} for none. */
  VnStagePreset.ShadowFraming shadowFraming;

  /**
   * Creates an enabled shadow caster that blocks 85 percent of the light. It has no outline yet, so it has no
   * effect until corners are added or {@link #setOccluderBounds} is called.
   */
  SceneOccluder(String name) {
    this.name = name;
    this.opacity = 85.0;
    this.softness = 12.0;
    this.enabled = true;
    this.polygon = new ArrayList<>();
  }

  /**
   * Returns whether there is a usable outline, which takes at least three corners. Despite the name, this is
   * also true for boxes and ellipses, because their outline is computed.
   */
  boolean isPolygon() {
    return polygon != null && polygon.size() >= 3;
  }

  @Override public String toString() {
    return (name == null || name.isBlank() ? "Occluder" : name)
        + " · "
        + Math.round(opacity)
        + "% block"
        + (enabled ? "" : " · off");
  }

  /** Returns the same caster with the units used by the game. The outline is copied. */
  VnStagePreset.Occluder toPreset() {
    return new VnStagePreset.Occluder(
        name, opacity / 100, softness / 100, enabled,
        ScenePolygons.presetPoints(polygon), shape, bounds, contactY, heightScale, footprintDepth, roundFootprint,
        surfaceTone, floorContacts, shadowFade, shadowFraming);
  }

  /**
   * Creates an editable copy of a shadow caster loaded from a preset, with percentages for opacity and
   * softness.
   */
  static SceneOccluder fromPreset(VnStagePreset.Occluder stored) {
    SceneOccluder occluder = new SceneOccluder(stored.name());
    occluder.enabled = stored.enabled();
    occluder.opacity = stored.opacity() * 100;
    occluder.softness = stored.softness() * 100;
    occluder.shape = stored.shape();
    occluder.bounds = stored.bounds();
    occluder.contactY = stored.contactY();
    occluder.heightScale = stored.heightScale();
    occluder.footprintDepth = stored.footprintDepth();
    occluder.roundFootprint = stored.roundFootprint();
    occluder.surfaceTone = stored.surfaceTone();
    occluder.floorContacts = stored.floorContacts();
    occluder.shadowFade = stored.shadowFade();
    occluder.shadowFraming = stored.shadowFraming();
    for (VnStagePreset.Point point : stored.polygon()) {
      occluder.polygon.add(new double[]{point.x(), point.y()});
    }
    return occluder;
  }

  /**
   * Replaces the outline with a simple shape that fills the bounds. The floor heights of the single corners are
   * discarded, because they belong to the old corners.
   *
   * @param shape new shape; see {@link VnStagePreset.Bounds#outline} for the corners of each
   * @param bounds box in fractions of the scene
   */
  static void setOccluderBounds(SceneOccluder occluder, OccluderShape shape, VnStagePreset.Bounds bounds) {
    occluder.shape = shape;
    occluder.bounds = bounds;
    occluder.polygon.clear();
    occluder.floorContacts = List.of();
    for (VnStagePreset.Point point : bounds.outline(shape)) {
      occluder.polygon.add(new double[]{point.x(), point.y()});
    }
  }
}
