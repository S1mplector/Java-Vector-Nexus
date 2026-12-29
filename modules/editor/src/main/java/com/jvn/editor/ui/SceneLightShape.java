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

  /** Creates a shape with the name shown and the name saved. */
  SceneLightShape(String label, String persisted) {
    this.label = label;
    this.persisted = persisted;
  }

  /** Returns the name used in saved files. */
  String persistedValue() {
    return persisted;
  }

  /** Reads a saved or shown name. Unknown names mean {@link #RADIAL}. */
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

  /** Returns the names shown to the user, in order. */
  static List<String> labels() {
    return Stream.of(values()).map(SceneLightShape::toString).toList();
  }

  @Override public String toString() {
    return label;
  }
}
