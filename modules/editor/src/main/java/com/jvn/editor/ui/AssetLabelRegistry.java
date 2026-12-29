package com.jvn.editor.ui;

import com.jvn.core.text.TextValues;
import com.jvn.editor.ui.AssetAutoLabelService.AssetKind;
import com.jvn.editor.ui.AssetAutoLabelService.LabelStatus;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * Loads and saves the labels that the user has reviewed, and which assets were there at the last scan. The file
 * is {@link AssetAutoLabelService#REGISTRY_PATH} in the project. Paths are encoded as Base64 in its keys,
 * because they can contain any character.
 */
final class AssetLabelRegistry {
  /**
   * Loads the saved labels. Entries with an invalid path are skipped.
   *
   * @param root folder of the project
   * @return the saved state, which is empty if there is no file
   * @throws IOException if the file can't be read or is damaged. The caller must not save then, or the old
   *     labels would be lost.
   */
  Snapshot load(Path root) throws IOException {
    Path file = root.resolve(AssetAutoLabelService.REGISTRY_PATH);
    if (!Files.isRegularFile(file)) return Snapshot.empty();
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(file)) {
      try {
        properties.load(input);
      } catch (IllegalArgumentException error) {
        throw new IOException("Asset label registry is malformed; repair it before saving labels", error);
      }
    }
    boolean initialized = Boolean.parseBoolean(
        properties.getProperty("registry.initialized", "false"));
    Map<String, Entry> entries = new LinkedHashMap<>();
    Set<String> seen = new LinkedHashSet<>();
    Set<String> pending = new LinkedHashSet<>();
    for (String key : properties.stringPropertyNames()) {
      if (key.startsWith("new.")) decodeKey(key.substring(4)).ifPresent(pending::add);
      if (key.startsWith("seen.")) decodeKey(key.substring("seen.".length())).ifPresent(seen::add);
    }
    for (String key : properties.stringPropertyNames()) {
      if (!key.startsWith("asset.") || !key.endsWith(".status")) continue;
      String encoded = key.substring("asset.".length(), key.length() - ".status".length());
      String path = decodeKey(encoded).orElse("");
      if (path.isBlank()) continue;
      String prefix = "asset." + encoded + ".";
      entries.put(path, new Entry(
          AssetKind.parse(properties.getProperty(prefix + "kind")),
          properties.getProperty(prefix + "owner", ""),
          properties.getProperty(prefix + "label", ""),
          LabelStatus.parse(properties.getProperty(prefix + "status")),
          TextValues.parseFiniteDouble(properties.getProperty(prefix + "confidence"), 1.0),
          properties.getProperty(prefix + "reason", ""),
          properties.getProperty(prefix + "updated", "")));
    }
    return new Snapshot(initialized, Map.copyOf(entries), Set.copyOf(seen), Set.copyOf(pending));
  }

  /**
   * Replaces the saved labels. An interrupted save keeps the old file.
   *
   * @param root folder of the project
   * @param registry the complete new state
   * @throws IOException if the file can't be written
   */
  void save(Path root, Snapshot registry) throws IOException {
    Path target = root.resolve(AssetAutoLabelService.REGISTRY_PATH);
    Files.createDirectories(target.getParent());
    Properties properties = new Properties();
    properties.setProperty("registry.initialized", Boolean.toString(registry.initialized()));
    properties.setProperty("registry.version", "1");
    for (String path : registry.pendingNewPaths()) properties.setProperty("new." + encodeKey(path), "true");
    for (String path : registry.seenPaths()) {
      properties.setProperty("seen." + encodeKey(path), "true");
    }
    for (Map.Entry<String, Entry> saved : registry.entries().entrySet()) {
      String prefix = "asset." + encodeKey(saved.getKey()) + ".";
      Entry entry = saved.getValue();
      properties.setProperty(prefix + "kind", entry.kind().name());
      properties.setProperty(prefix + "owner", entry.owner());
      properties.setProperty(prefix + "label", entry.label());
      properties.setProperty(prefix + "status", entry.status().name());
      properties.setProperty(
          prefix + "confidence", String.format(Locale.ROOT, "%.4f", entry.confidence()));
      properties.setProperty(prefix + "reason", entry.reason());
      properties.setProperty(prefix + "updated", entry.updated());
    }
    Path temporary = Files.createTempFile(target.getParent(), "asset-labels-", ".tmp");
    try {
      try (OutputStream output = Files.newOutputStream(temporary)) {
        properties.store(output, "JVN editor asset auto-label registry");
      }
      AssetDeclarationWriter.moveAtomically(temporary, target);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  /** Encodes a path for use in a key. */
  private static String encodeKey(String path) {
    return Base64.getUrlEncoder().withoutPadding()
        .encodeToString(path.getBytes(StandardCharsets.UTF_8));
  }

  /** Decodes a path from a key, or returns nothing if it is invalid. */
  private static Optional<String> decodeKey(String encoded) {
    try {
      return Optional.of(new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8));
    } catch (IllegalArgumentException ignored) {
      return Optional.empty();
    }
  }

  /**
   * A saved decision about an asset. Values are cleaned like those of an
   * {@link AssetAutoLabelService.AssetSuggestion}.
   *
   * @param kind what the asset is used for
   * @param owner ID of the character or thing it belongs to, or an empty text
   * @param label name of the asset
   * @param status what was decided
   * @param confidence how certain the label was, 0 through 1
   * @param reason explanation shown to the user
   * @param updated time of the decision in ISO format, or an empty text
   */
  record Entry(
      AssetKind kind, String owner, String label, LabelStatus status, double confidence,
      String reason, String updated) {
    Entry {
      kind = kind == null ? AssetKind.UNKNOWN : kind;
      owner = kind.acceptsOwner() ? AssetPathHeuristics.sanitizeId(owner) : "";
      label = AssetPathHeuristics.sanitizeId(label);
      status = status == null ? LabelStatus.SUGGESTED : status;
      reason = Objects.requireNonNullElse(reason, "");
      updated = Objects.requireNonNullElse(updated, "");
    }
  }

  /**
   * Contents of the file.
   *
   * @param initialized whether the project was scanned before. Until then, no asset counts as new.
   * @param entries decisions by the path of the asset
   * @param seenPaths assets that existed at the last scan
   * @param pendingNewPaths assets that are new and haven't been reviewed
   */
  record Snapshot(boolean initialized, Map<String, Entry> entries, Set<String> seenPaths,
                  Set<String> pendingNewPaths) {
    /** Creates a state without new assets. */
    Snapshot(boolean initialized, Map<String, Entry> entries, Set<String> seenPaths) {
      this(initialized, entries, seenPaths, Set.of());
    }

    /** Returns the state of a project that has never been scanned. */
    static Snapshot empty() {
      return new Snapshot(false, Map.of(), Set.of(), Set.of());
    }

    /**
     * Returns a copy after a scan.
     *
     * @param paths assets that exist now
     * @param pending those that are new
     */
    Snapshot withScanBaseline(Set<String> paths, Set<String> pending) {
      return new Snapshot(true, entries, Set.copyOf(paths), Set.copyOf(pending));
    }

    /** Returns a copy with other decisions. Assets that have been decided no longer count as new. */
    Snapshot withEntries(Map<String, Entry> updated) {
      Set<String> pending = new LinkedHashSet<>(pendingNewPaths);
      pending.removeIf(path -> updated.containsKey(path) && updated.get(path).status() != LabelStatus.SUGGESTED);
      return new Snapshot(true, Map.copyOf(updated), seenPaths, Set.copyOf(pending));
    }
  }
}
