package com.jvn.editor.ui;

import java.util.List;
import java.util.stream.Stream;

/** The shape of a {@link SceneLight}, with the name used in saved files. */
enum SceneLightShape {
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

  SceneLightShape(String label, String persisted) {
    this.label = label;
    this.persisted = persisted;
  }

  String persistedValue() {
    return persisted;
  }

  static SceneLightShape fromPersisted(String raw) {
    if (raw == null || raw.isBlank()) return RADIAL;
    for (SceneLightShape shape : values()) {
      if (shape.persisted.equalsIgnoreCase(raw.trim())
          || shape.label.equalsIgnoreCase(raw.trim())) {
        return shape;
      }
    }
    return RADIAL;
  }

  static List<String> labels() {
    return Stream.of(values()).map(SceneLightShape::toString).toList();
  }

  @Override public String toString() {
    return label;
  }
}
