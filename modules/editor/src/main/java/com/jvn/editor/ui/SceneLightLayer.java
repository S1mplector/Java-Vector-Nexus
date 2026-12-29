package com.jvn.editor.ui;

import java.util.List;
import java.util.stream.Stream;

/** Whether a {@link SceneLight} falls behind, on or in front of the character. */
enum SceneLightLayer {
  BACKGROUND("Behind Character", "background"),
  CHARACTER("On Character", "character"),
  FOREGROUND("In Front", "foreground");

  private final String label;
  private final String persisted;

  /** Creates a layer with the name shown and the name saved. */
  SceneLightLayer(String label, String persisted) {
    this.label = label;
    this.persisted = persisted;
  }

  /** Returns the name used in saved files. */
  String persistedValue() {
    return persisted;
  }

  /** Reads a saved or shown name. Unknown names mean {@link #CHARACTER}. */
  static SceneLightLayer fromPersisted(String raw) {
    if (raw == null || raw.isBlank()) return CHARACTER;
    for (SceneLightLayer layer : values()) {
      if (layer.persisted.equalsIgnoreCase(raw.trim())
          || layer.label.equalsIgnoreCase(raw.trim())) {
        return layer;
      }
    }
    return CHARACTER;
  }

  /** Returns the names shown to the user, in order. */
  static List<String> labels() {
    return Stream.of(values()).map(SceneLightLayer::toString).toList();
  }

  @Override public String toString() {
    return label;
  }
}
