package com.jvn.editor.ui;

import java.util.List;
import java.util.stream.Stream;

/** The kind of surface that a {@link TintZone} covers, with the name used in saved files. */
enum SubjectSurfaceClass {
  DEFAULT("Default", "default"),
  SKIN("Skin", "skin"),
  HAIR("Hair", "hair"),
  FABRIC("Fabric", "fabric"),
  METAL("Metal", "metal"),
  GLASS("Glass", "glass");

  private final String label;
  private final String persisted;

  /** Creates a surface with the name shown and the name saved. */
  SubjectSurfaceClass(String label, String persisted) {
    this.label = label;
    this.persisted = persisted;
  }

  /** Returns the name used in saved files. */
  String persistedValue() {
    return persisted;
  }

  /** Reads a saved or shown name. Unknown names mean {@link #DEFAULT}. */
  static SubjectSurfaceClass fromPersisted(String raw) {
    if (raw == null || raw.isBlank()) return DEFAULT;
    for (SubjectSurfaceClass value : values()) {
      if (value.persisted.equalsIgnoreCase(raw.trim())
          || value.label.equalsIgnoreCase(raw.trim())) {
        return value;
      }
    }
    return DEFAULT;
  }

  /** Returns the names shown to the user, in order. */
  static List<String> labels() {
    return Stream.of(values()).map(SubjectSurfaceClass::toString).toList();
  }

  @Override public String toString() {
    return label;
  }
}
