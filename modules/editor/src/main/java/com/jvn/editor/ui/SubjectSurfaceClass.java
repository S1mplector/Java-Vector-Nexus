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

  SubjectSurfaceClass(String label, String persisted) {
    this.label = label;
    this.persisted = persisted;
  }

  String persistedValue() {
    return persisted;
  }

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

  static List<String> labels() {
    return Stream.of(values()).map(SubjectSurfaceClass::toString).toList();
  }

  @Override public String toString() {
    return label;
  }
}
