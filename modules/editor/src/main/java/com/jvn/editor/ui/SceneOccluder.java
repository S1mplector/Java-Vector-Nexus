package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.OccluderShape;

/**
 * A shadow caster being edited in the Scene Lighting Studio. The polygon is in fractions of the scene;
 * opacity and softness are percentages.
 */
final class SceneOccluder {
  String name;
  double opacity;
  double softness;
  boolean enabled;
  List<double[]> polygon;
  OccluderShape shape = OccluderShape.POLYGON;
  VnStagePreset.Bounds bounds;
  double contactY = -1;
  double heightScale = 1;
  double footprintDepth;
  boolean roundFootprint;
  VnStagePreset.SurfaceTone surfaceTone;
  List<Double> floorContacts = List.of();
  double shadowFade;
  VnStagePreset.ShadowFraming shadowFraming;

  /** Creates an enabled shadow caster without an outline. */
  SceneOccluder(String name) {
    this.name = name;
    this.opacity = 85.0;
    this.softness = 12.0;
    this.enabled = true;
    this.polygon = new ArrayList<>();
  }

  /** Returns true if the outline has at least three points. */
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

  /** The same caster with the units used by the game. */
  VnStagePreset.Occluder toPreset() {
    return new VnStagePreset.Occluder(
        name, opacity / 100, softness / 100, enabled,
        ScenePolygons.presetPoints(polygon), shape, bounds, contactY, heightScale, footprintDepth, roundFootprint,
        surfaceTone, floorContacts, shadowFade, shadowFraming);
  }

  /** Creates an editable copy of a shadow caster loaded from a preset. */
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

  /** Replaces the outline with a simple shape that fills the bounds. */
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
