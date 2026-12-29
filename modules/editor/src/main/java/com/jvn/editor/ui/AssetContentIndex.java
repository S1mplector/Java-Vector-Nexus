package com.jvn.editor.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds declared pictures with exactly the same content as another file, even if the copy was renamed or moved.
 * Files are first compared by size, so only few have to be read.
 */
final class AssetContentIndex {
  private final Path root;
  /** Declarations by the size of their file in bytes. */
  private final Map<Long, List<AssetDeclarationCatalog.Declaration>> bySize = new HashMap<>();

  /**
   * Collects the sizes of all declared files.
   *
   * @param root absolute folder of the project
   * @param directories declarations, grouped in any way
   * @param conflicts paths whose label points to several files. They are left out, since nothing can be learned
   *     from them. Files below 32 bytes are left out too.
   */
  AssetContentIndex(Path root, Collection<List<AssetDeclarationCatalog.Declaration>> directories,
      Set<String> conflicts) {
    this.root = root;
    for (var declarations : directories) {
      for (var declaration : declarations) {
        String relative = declaration.relativePath();
        if (conflicts.contains(relative)) continue;
        Path file = root.resolve(relative).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) continue;
        long bytes = file.toFile().length();
        // Empty files and truncated headers carry no evidence about the artwork.
        if (bytes >= 32) bySize.computeIfAbsent(bytes, ignored -> new ArrayList<>()).add(declaration);
      }
    }
  }

  /**
   * Returns the declarations whose file is identical to the given one. This reads the files of equal size.
   * Files that can't be read are skipped.
   */
  List<AssetDeclarationCatalog.Declaration> copiesOf(Path file) {
    var candidates = bySize.get(file.toFile().length());
    if (candidates == null) return List.of();
    List<AssetDeclarationCatalog.Declaration> matches = new ArrayList<>();
    for (var candidate : candidates) {
      try {
        if (Files.mismatch(file, root.resolve(candidate.relativePath())) == -1) matches.add(candidate);
      } catch (IOException ignored) {
        // A file may be moved while the project is being scanned.
      }
    }
    return matches;
  }
}
