package com.jvn.editor.ui;

import com.jvn.editor.ui.AssetAutoLabelService.AppliedDeclaration;
import com.jvn.editor.ui.AssetAutoLabelService.AssetKind;
import com.jvn.editor.ui.AssetAutoLabelService.AssetSuggestion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * Copies assets into the project and adds declarations for them to the scripts. New declarations go to a script
 * of their own, {@link AssetAutoLabelService#AUTO_DECLARATIONS_PATH}, which the start script includes. Assets
 * that are already declared aren't declared again.
 *
 * <p>Files are replaced in one step, so an interrupted save keeps the old contents.
 */
@SuppressWarnings("NullAway")
final class AssetDeclarationWriter {
  private final AssetDeclarationCatalog declarations;

  AssetDeclarationWriter(AssetDeclarationCatalog declarations) {
    this.declarations = declarations;
  }

  /**
   * Copies a file into the assets folder that fits its type. A file that already is in the project stays where
   * it is.
   *
   * @param root absolute folder of the project
   * @param source file to copy
   * @param kind type that decides the folder
   * @param owner character it belongs to, for which a folder is used, or an empty text
   * @return the file in the project, with a number added to its name if it was taken
   * @throws IOException if the file doesn't exist or can't be copied
   */
  Path importAsset(Path root, Path source, AssetKind kind, String owner) throws IOException {
    Path input = source == null ? null : source.toAbsolutePath().normalize();
    if (input == null || !Files.isRegularFile(input)) {
      throw new IOException("Dropped asset does not exist");
    }
    if (input.startsWith(root)) return input;
    Path directory = root.resolve("assets")
        .resolve(AssetPathHeuristics.recommendedDirectory(kind, owner)).normalize();
    if (!directory.startsWith(root)) throw new IOException("Unsafe asset destination");
    Files.createDirectories(directory);
    Path target = uniqueTarget(directory, input.getFileName().toString());
    Files.copy(input, target);
    return target;
  }

  AppliedDeclaration apply(Path root, AssetSuggestion suggestion) throws IOException {
    AssetDeclarationCatalog.Index existing = declarations.scan(root);
    validateBatch(root, List.of(suggestion), existing);
    String declaration = declarationFor(suggestion);
    if (declaration.isBlank()) return new AppliedDeclaration(null, "", false, false);
    AssetDeclarationCatalog.Declaration found = existing.byPath().get(suggestion.relativePath());
    if (found != null) {
      return new AppliedDeclaration(found.sourceFile(), found.sourceLineText(), false,
          found.sourceFile().equals(root.resolve(AssetAutoLabelService.AUTO_DECLARATIONS_PATH))
              && ensureEntryIncludesAutoDeclarations(root));
    }

    Path target = root.resolve(AssetAutoLabelService.AUTO_DECLARATIONS_PATH).normalize();
    if (!target.startsWith(root)) throw new IOException("Unsafe declaration target");
    Files.createDirectories(target.getParent());
    String current = Files.isRegularFile(target)
        ? Files.readString(target, StandardCharsets.UTF_8)
        : "# Auto-generated asset declarations. Review changes in the Auto-label dashboard.\n";
    StringBuilder addition = new StringBuilder();
    boolean characterAdded = false;
    String declarationOwner = declarationOwner(suggestion);
    if (suggestion.kind().usesCharacterDeclaration()
        && !declarationOwner.isBlank()
        && !existing.characterIds().contains(declarationOwner)
        && !declarations.containsCharacter(current, declarationOwner)) {
      addition.append("\n@character ").append(declarationOwner).append(" \"\"\n");
      characterAdded = true;
    }
    addition.append(declaration).append('\n');
    writeAtomically(target, ensureTrailingNewline(current) + addition);
    boolean includeAdded = ensureEntryIncludesAutoDeclarations(root);
    return new AppliedDeclaration(target, declaration, characterAdded, includeAdded);
  }

  /**
   * Adds the declarations of several assets with one change to the script. Characters that aren't declared yet
   * are declared before their first asset, with an empty name.
   *
   * @param root absolute folder of the project
   * @param suggestions reviewed assets; {@code null} counts as none
   * @return what was written
   * @throws IOException if a check of {@link #validateBatch} fails or a file can't be read or written
   */
  BatchWriteResult applyAll(Path root, List<AssetSuggestion> suggestions) throws IOException {
    if (suggestions == null || suggestions.isEmpty()) return new BatchWriteResult(null, 0, 0, false);
    AssetDeclarationCatalog.Index existing = declarations.scan(root);
    validateBatch(root, suggestions, existing);
    Path target = root.resolve(AssetAutoLabelService.AUTO_DECLARATIONS_PATH).normalize();
    if (!target.startsWith(root)) throw new IOException("Unsafe declaration target");
    String current = Files.isRegularFile(target)
        ? Files.readString(target, StandardCharsets.UTF_8)
        : "# Auto-generated asset declarations. Review changes in the Auto-label dashboard.\n";
    StringBuilder addition = new StringBuilder();
    Set<String> characterIds = new LinkedHashSet<>(existing.characterIds());
    Set<String> handledPaths = new LinkedHashSet<>();
    int generated = 0;
    int charactersAdded = 0;
    for (AssetSuggestion suggestion : suggestions) {
      if (suggestion == null || !handledPaths.add(suggestion.relativePath())
          || existing.byPath().containsKey(suggestion.relativePath())) continue;
      String declaration = declarationFor(suggestion);
      if (declaration.isBlank()) continue;
      String owner = declarationOwner(suggestion);
      if (suggestion.kind().usesCharacterDeclaration() && !owner.isBlank()
          && characterIds.add(owner) && !declarations.containsCharacter(current, owner)) {
        addition.append("\n@character ").append(owner).append(" \"\"\n");
        charactersAdded++;
      }
      addition.append(declaration).append('\n');
      generated++;
    }
    if (generated == 0) {
      boolean usesGenerated = suggestions.stream().anyMatch(suggestion -> {
        var found = existing.byPath().get(suggestion.relativePath());
        return found != null && found.sourceFile().equals(target);
      });
      return new BatchWriteResult(target, 0, 0,
          usesGenerated && ensureEntryIncludesAutoDeclarations(root));
    }
    Files.createDirectories(target.getParent());
    writeAtomically(target, ensureTrailingNewline(current) + addition);
    return new BatchWriteResult(
        target, generated, charactersAdded, ensureEntryIncludesAutoDeclarations(root));
  }

  /**
   * Checks reviewed assets before anything is written.
   *
   * @throws IOException if an asset is missing or outside the project, has no label or a path that can't be
   *     written in a script, or if its label or an existing declaration contradicts another one
   */
  private void validateBatch(Path root, List<AssetSuggestion> suggestions,
      AssetDeclarationCatalog.Index existing) throws IOException {
    java.util.Map<String, String> labels = new java.util.LinkedHashMap<>();
    existing.byScopedLabel().forEach((key, value) -> labels.put(key, value.relativePath()));
    java.util.Map<String, String> paths = new java.util.LinkedHashMap<>();
    for (AssetSuggestion suggestion : suggestions) {
      if (suggestion == null) throw new IOException("No asset selected");
      if (suggestion.relativePath().chars().anyMatch(Character::isISOControl)) {
        throw new IOException("Asset path contains unsupported control characters");
      }
      Path file = root.resolve(suggestion.relativePath()).normalize();
      if (!file.startsWith(root) || !Files.isRegularFile(file)
          || !file.toRealPath().startsWith(root.toRealPath())) {
        throw new IOException("Asset is missing or outside the project: " + suggestion.relativePath());
      }
      if (suggestion.label().isBlank()) throw new IOException("A label is required");
      if (declarationFor(suggestion).isBlank()) continue;
      String owner = suggestion.kind() == AssetKind.BACKGROUND ? "" : declarationOwner(suggestion);
      String key = AssetPathHeuristics.scopeKey(owner, suggestion.label());
      String prior = labels.putIfAbsent(key, suggestion.relativePath());
      if (prior != null && !prior.equals(suggestion.relativePath())) {
        throw new IOException("Label " + key + " already points to " + prior);
      }
      String priorKey = paths.putIfAbsent(suggestion.relativePath(), key);
      if (priorKey != null && !priorKey.equals(key)) {
        throw new IOException("Review only one label per asset in a batch: " + suggestion.relativePath());
      }
      AssetDeclarationCatalog.Declaration declared = existing.byPath().get(suggestion.relativePath());
      if (declared != null && (existing.conflictingPaths().contains(suggestion.relativePath())
          || !existing.byScopedLabel().containsKey(key)
          || declarationType(existing.byScopedLabel().get(key).kind()) != declarationType(suggestion.kind()))) {
        throw new IOException("Edit the existing VNS declaration for " + suggestion.relativePath());
      }
    }
  }

  /**
   * Returns a number for the kind of declaration: 0 for {@code @background}, 1 for {@code @charimg}, 2 for
   * {@code @charlayer}.
   */
  private int declarationType(AssetKind kind) {
    if (kind == AssetKind.BACKGROUND) return 0;
    return kind == AssetKind.CHARACTER_SPRITE ? 1 : 2;
  }

  /**
   * Returns the script line that declares an asset, or an empty text if its type can't be declared or it has no
   * label. Without an owner, a character picture uses its label, and a layer a name made from its path.
   */
  String declarationFor(AssetSuggestion suggestion) {
    if (suggestion == null || suggestion.label().isBlank()) return "";
    String path = AssetBrowserView.vnsTokenForPath(suggestion.relativePath());
    return switch (suggestion.kind()) {
      case BACKGROUND -> "@background " + suggestion.label() + " " + path;
      case CHARACTER_SPRITE -> {
        String owner = suggestion.owner().isBlank() ? suggestion.label() : suggestion.owner();
        yield "@charimg " + owner + " " + suggestion.label() + " " + path;
      }
      case CHARACTER_LAYER, PROP, PANEL, UI, EFFECT -> {
        String owner = suggestion.owner().isBlank()
            ? AssetPathHeuristics.inferEntityId(suggestion.relativePath(), suggestion.kind())
            : suggestion.owner();
        yield "@charlayer " + owner + " " + suggestion.label() + " " + path;
      }
      case AUDIO, MUSIC, SOUND_EFFECT, VOICE, PROJECT_ICON, VIDEO, FONT, DATA, UNKNOWN -> "";
    };
  }

  /** Returns the character under which an asset is declared, by the same rule as {@link #declarationFor}. */
  private String declarationOwner(AssetSuggestion suggestion) {
    if (!suggestion.owner().isBlank()) return suggestion.owner();
    if (suggestion.kind() == AssetKind.CHARACTER_SPRITE) return suggestion.label();
    return AssetPathHeuristics.inferEntityId(suggestion.relativePath(), suggestion.kind());
  }

  /**
   * Makes sure that the start script of the project includes the script with the new declarations. The line is
   * added after the comments, scenario and other includes at the beginning.
   *
   * @return whether the line was added. It isn't if it already exists, or if the project has no manifest or
   *     start script.
   */
  private boolean ensureEntryIncludesAutoDeclarations(Path root) throws IOException {
    Path manifest = root.resolve("jvn.project");
    if (!Files.isRegularFile(manifest)) return false;
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(manifest)) {
      properties.load(input);
    }
    String configured = properties.getProperty("entryVns", "scripts/main.vns").trim();
    if (configured.isBlank()) configured = "scripts/main.vns";
    Path entry = root.resolve(configured).normalize();
    if (!entry.startsWith(root) || !Files.isRegularFile(entry)
        || entry.equals(root.resolve(AssetAutoLabelService.AUTO_DECLARATIONS_PATH))) return false;
    String include = "@include /definitions/auto_labels.vns";
    String source = Files.readString(entry, StandardCharsets.UTF_8);
    String newline = source.contains("\r\n") ? "\r\n" : "\n";
    List<String> lines = new ArrayList<>(source.lines().toList());
    if (lines.stream().map(String::strip).anyMatch(include::equalsIgnoreCase)) return false;
    int insertion = 0;
    while (insertion < lines.size()) {
      String trimmed = lines.get(insertion).strip();
      if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("@scenario")
          || trimmed.startsWith("@include")) {
        insertion++;
      } else {
        break;
      }
    }
    lines.add(insertion, include);
    writeAtomically(entry, String.join(newline, lines) + newline);
    return true;
  }

  /**
   * Returns a path in the folder that isn't taken, adding {@code _2}, {@code _3} and so on to the name if
   * necessary.
   */
  private Path uniqueTarget(Path directory, String fileName) {
    String safeName = fileName == null || fileName.isBlank() ? "asset" : fileName;
    Path target = directory.resolve(safeName);
    if (!Files.exists(target)) return target;
    int dot = safeName.lastIndexOf('.');
    String base = dot > 0 ? safeName.substring(0, dot) : safeName;
    String extension = dot > 0 ? safeName.substring(dot) : "";
    for (int i = 2; i < 100_000; i++) {
      target = directory.resolve(base + "_" + i + extension);
      if (!Files.exists(target)) return target;
    }
    return directory.resolve(base + "_" + System.nanoTime() + extension);
  }

  /** Returns the text with a line break at the end, unless it is empty. */
  private String ensureTrailingNewline(String value) {
    if (value == null || value.isEmpty()) return "";
    return value.endsWith("\n") ? value : value + "\n";
  }

  /** Writes a temporary file and then puts it in place of the target. */
  private void writeAtomically(Path target, String content) throws IOException {
    Files.createDirectories(target.getParent());
    Path temporary = Files.createTempFile(target.getParent(), "auto-labels-", ".tmp");
    try {
      Files.writeString(temporary, content, StandardCharsets.UTF_8);
      moveAtomically(temporary, target);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  /** Replaces a file with another one in a single step. If the file system can't do that, it is a normal move. */
  static void moveAtomically(Path source, Path target) throws IOException {
    try {
      Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException ignored) {
      Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
    }
  }

  /**
   * What was written for several assets.
   *
   * @param declarationFile script for new declarations, or {@code null} if there were no assets
   * @param declarationsGenerated number of new declarations
   * @param charactersAdded number of characters that had to be declared for them
   * @param entryIncludeAdded whether a line that includes the script with the declarations was added to the
   *     start script; {@code false} if it was already there
   */
  record BatchWriteResult(
      Path declarationFile, int declarationsGenerated, int charactersAdded,
      boolean entryIncludeAdded) {}
}
