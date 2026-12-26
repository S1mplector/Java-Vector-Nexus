package com.jvn.editor.ui;

import java.util.List;
import java.util.Locale;

import javafx.scene.paint.Color;

/**
 * A part of the character image with its own tint in the Scene Lighting Studio. Bounds and polygon are
 * fractions of the image; strengths use the ranges of the studio's sliders.
 */
final class TintZone {
  String name;
  double boundsX, boundsY, boundsW, boundsH; // fractional 0..1 bounding rect
  Color color;
  double strength;   // 0..100
  double saturation; // -100..100
  double contrast;   // -100..100
  double feather;    // 0..100
  double rotation;   // degrees, -180..180 (only for rectangles)
  String blendMode;  // one of BLEND_MODES
  boolean overlayVisible; // preview overlay visibility only; tint effect remains active
  SubjectSurfaceClass surfaceClass;
  double depthBias; // -100..100 authoring guide
  double responseScale; // 10..250%
  List<double[]> polygon; // fractional image coords (x,y pairs); null or <3 = rectangle

  TintZone(String name, double bx, double by, double bw, double bh) {
    this.name = name;
    this.boundsX = bx;
    this.boundsY = by;
    this.boundsW = bw;
    this.boundsH = bh;
    this.color = Color.web("#ff8844");
    this.strength = 50;
    this.saturation = 0;
    this.contrast = 0;
    this.feather = 15;
    this.rotation = 0;
    this.blendMode = "Normal";
    this.overlayVisible = true;
    this.surfaceClass = SubjectSurfaceClass.DEFAULT;
    this.depthBias = 0.0;
    this.responseScale = 100.0;
    this.polygon = null;
  }

  boolean isPolygon() {
    return polygon != null && polygon.size() >= 3;
  }

  @Override public String toString() {
    String shape = isPolygon()
        ? " poly(" + polygon.size() + ")"
        : String.format(Locale.ROOT, " [%.0f%%,%.0f%% %.0f%%x%.0f%%]",
            boundsX * 100, boundsY * 100, boundsW * 100, boundsH * 100);
    String surface = surfaceClass == null ? SubjectSurfaceClass.DEFAULT.persistedValue() : surfaceClass.persistedValue();
    return (name == null || name.isBlank() ? "Zone" : name) + shape + " · " + surface;
  }
}
