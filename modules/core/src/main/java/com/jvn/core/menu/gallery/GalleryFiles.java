package com.jvn.core.menu.gallery;

import com.jvn.core.vn.VnPersistentStore;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reading and unlocking of entries, shared by the image gallery and the music room. */
final class GalleryFiles {
  private GalleryFiles() {}

  /** Builds something from an open file. */
  interface Reader<T> {
    /** Reads the stream and closes it. */
    T read(InputStream in) throws IOException;
  }

  /**
   * Reads a file or, if there is none, the class path resource with the same name.
   *
   * @param path path relative to the folder that the game runs in, or absolute
   * @param reader builds the result from the open file
   * @return the result; empty if neither exists or reading fails, which isn't reported
   */
  static <T> Optional<T> load(String path, Reader<T> reader) {
    Path file = Path.of(path);
    try (InputStream in = Files.exists(file)
        ? Files.newInputStream(file)
        : GalleryFiles.class.getClassLoader().getResourceAsStream(path)) {
      return in == null ? Optional.empty() : Optional.of(reader.read(in));
    } catch (IOException ignored) {
      // reason: these files are optional; the menu then has no entries
      return Optional.empty();
    }
  }

  /** Reads {@code key=value} lines from UTF-8 text in their order and closes the stream. Skips comments and other lines. */
  static Map<String, String> readProperties(InputStream in) throws IOException {
    Map<String, String> props = new LinkedHashMap<>();
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) {
        line = line.trim();
        if (line.isEmpty() || line.startsWith("#")) continue;
        int eq = line.indexOf('=');
        if (eq <= 0) continue;
        props.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
      }
    }
    return props;
  }

  /** Returns the ids listed in a property, which are separated by commas, semicolons or spaces. */
  static List<String> ids(Map<String, String> props, String key) {
    List<String> ids = new ArrayList<>();
    for (String id : props.getOrDefault(key, "").split("[,;\\s]+")) {
      if (!id.isBlank()) ids.add(id.trim());
    }
    return ids;
  }

  /** Returns a property as a whole number, or 0 if it is missing or isn't one. */
  static int order(Map<String, String> props, String key) {
    try {
      return Integer.parseInt(props.getOrDefault(key, "0").trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /** Returns whether a flag is set for the player. Any stored value counts, except false and texts other than "true". */
  static boolean isUnlocked(String flag, VnPersistentStore store) {
    Object value = store.get(flag);
    if (value instanceof Boolean b) return b;
    if (value instanceof String s) return "true".equalsIgnoreCase(s.trim());
    return value != null;
  }
}
