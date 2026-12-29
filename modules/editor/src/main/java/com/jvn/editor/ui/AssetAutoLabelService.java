package com.jvn.editor.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds the assets of a project, suggests a type and label for each, and saves what the user has decided. This
 * is the entry point for the user interface; the work is divided among {@link AssetDeclarationCatalog} (labels
 * in scripts), {@link AssetLabelRegistry} (decisions of the user), {@link AssetLabelInference} (guesses) and
 * {@link AssetDeclarationWriter} (new declarations).
 *
 * <p>A declaration in a script counts more than a saved decision, and that counts more than a guess. Scripts
 * are only changed by {@link #applyDeclaration} and {@link #applyDeclarations}. All methods read files, so call
 * them from a background thread. Scanning and saving are synchronized within one object, not between several.
 */
@SuppressWarnings("NullAway")
public final class AssetAutoLabelService {
  /** File with the decisions of the user, relative to the project. */
  public static final String REGISTRY_PATH = ".jvn/asset-labels.properties";
  /** Script to which new declarations are added, relative to the project. */
  public static final String AUTO_DECLARATIONS_PATH = "scripts/definitions/auto_labels.vns";

  private final AssetDeclarationCatalog declarations = new AssetDeclarationCatalog();
  private final AssetLabelRegistry registry = new AssetLabelRegistry();
  private final AssetLabelInference inference = new AssetLabelInference();
  private final AssetDeclarationWriter writer = new AssetDeclarationWriter(declarations);

  /**
   * Scans the project and remembers which assets exist now. Assets that appear later are marked as new until
   * the user has reviewed them. In the first scan, nothing is new.
   *
   * @param projectRoot folder of the project
   * @throws IOException if there is no such folder, or a script or the saved labels can't be read or saved
   */
  public ScanResult scan(Path projectRoot) throws IOException {
    return scan(projectRoot, true);
  }

  /**
   * Scans the project without saving anything.
   *
   * @param projectRoot folder of the project
   * @throws IOException if there is no such folder, or a script or the saved labels can't be read
   */
  public ScanResult preview(Path projectRoot) throws IOException {
    return scan(projectRoot, false);
  }

  private synchronized ScanResult scan(Path projectRoot, boolean persistBaseline) throws IOException {
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    AssetLabelRegistry.Snapshot saved = registry.load(root);
    AssetDeclarationCatalog.Index catalog = declarations.scan(root);
    Set<Path> discovered = new LinkedHashSet<>(inference.collectAssets(root));
    for (String path : catalog.byPath().keySet()) {
      Path file = root.resolve(path).normalize();
      if (file.startsWith(root) && Files.isRegularFile(file)) discovered.add(file);
    }
    List<Path> files = discovered.stream().sorted().toList();
    Set<String> usedLabels = new LinkedHashSet<>();
    catalog.byScopedLabel().values().forEach(value ->
        usedLabels.add(AssetPathHeuristics.scopeKey(value.owner(), value.label())));
    saved.entries().values().stream().filter(entry -> entry.status() != LabelStatus.DECLARED)
        .filter(entry -> !entry.label().isBlank()).forEach(entry ->
        usedLabels.add(AssetPathHeuristics.scopeKey(entry.owner(), entry.label())));

    Map<String, Set<String>> labelPaths = new LinkedHashMap<>();
    catalog.byScopedLabel().forEach((key, declaration) ->
        labelPaths.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(declaration.relativePath()));
    saved.entries().forEach((path, entry) -> {
      if (entry.status() == LabelStatus.LABELED && !catalog.byPath().containsKey(path)) {
        labelPaths.computeIfAbsent(AssetPathHeuristics.scopeKey(entry.owner(), entry.label()),
            ignored -> new LinkedHashSet<>()).add(path);
      }
    });

    boolean hasBaseline = saved.initialized();
    List<AssetSuggestion> suggestions = new ArrayList<>();
    Set<String> seenNow = new LinkedHashSet<>();
    int scanIssues = 0;
    for (Path file : files) {
      try {
        String relativePath = AssetPathHeuristics.relative(root, file);
        seenNow.add(relativePath);
        boolean isNew = hasBaseline && (!saved.seenPaths().contains(relativePath) || saved.pendingNewPaths().contains(relativePath));
        AssetDeclarationCatalog.Declaration declared = catalog.byPath().get(relativePath);
        AssetLabelRegistry.Entry decision = saved.entries().get(relativePath);
        if (declared != null) {
          suggestions.add(inference.fromDeclaration(
              file, relativePath, declared, false,
              catalog.conflictingPaths().contains(relativePath),
              catalog.aliasCounts().getOrDefault(relativePath, 1)));
        } else if (decision != null && decision.status() != LabelStatus.SUGGESTED
            && decision.status() != LabelStatus.DECLARED) {
          AssetSuggestion reviewed = inference.fromRegistry(file, relativePath, decision, false);
          Set<String> claimedPaths = labelPaths.getOrDefault(
              AssetPathHeuristics.scopeKey(reviewed.owner(), reviewed.label()), Set.of());
          if (decision.status() == LabelStatus.LABELED && claimedPaths.size() > 1) {
            reviewed = new AssetSuggestion(file, relativePath, reviewed.kind(), reviewed.owner(),
                reviewed.label(), LabelStatus.CONFLICT, reviewed.confidence(),
                "Saved label also points to another asset; review the label before generating VNS",
                null, -1, false);
          }
          suggestions.add(reviewed);
        } else {
          suggestions.add(inference.infer(root, file, relativePath, catalog, usedLabels, isNew));
        }
      } catch (RuntimeException error) {
        scanIssues++;
      }
    }
    for (AssetDeclarationCatalog.Declaration declaration : catalog.byPath().values()) {
      if (seenNow.contains(declaration.relativePath())) continue;
      suggestions.add(inference.fromMissingDeclaration(
          root, declaration, catalog.conflictingPaths().contains(declaration.relativePath()),
          catalog.aliasCounts().getOrDefault(declaration.relativePath(), 1)));
    }
    for (Map.Entry<String, AssetLabelRegistry.Entry> item : saved.entries().entrySet()) {
      if (seenNow.contains(item.getKey()) || catalog.byPath().containsKey(item.getKey())) continue;
      AssetLabelRegistry.Entry entry = item.getValue();
      if (entry.status() != LabelStatus.LABELED) continue;
      Path missing = root.resolve(item.getKey()).normalize();
      if (!missing.startsWith(root) || Files.isRegularFile(missing)) continue;
      suggestions.add(new AssetSuggestion(missing, item.getKey(), entry.kind(), entry.owner(),
          entry.label(), LabelStatus.MISSING, entry.confidence(),
          "Saved editor label points to a missing asset", null, -1, false));
    }
    suggestions.sort(Comparator
        .comparing(AssetSuggestion::isNew).reversed()
        .thenComparing(suggestion -> suggestion.status().sortOrder())
        .thenComparing(AssetSuggestion::relativePath, String.CASE_INSENSITIVE_ORDER));
    Set<String> pending = new LinkedHashSet<>();
    suggestions.stream().filter(AssetSuggestion::isNew).forEach(asset -> pending.add(asset.relativePath()));
    AssetLabelRegistry.Snapshot nextBaseline = saved.withScanBaseline(seenNow, pending);
    if (persistBaseline && !nextBaseline.equals(saved)) registry.save(root, nextBaseline);
    return summarize(root, suggestions, catalog.characterIds(), scanIssues);
  }

  /**
   * Suggests type and label for one file that is about to be imported.
   *
   * @throws IOException if the file or the project doesn't exist
   * @see #suggestDroppedAssets
   */
  public AssetSuggestion suggestDroppedAsset(Path projectRoot, Path source) throws IOException {
    if (source == null) throw new IOException("Dropped asset does not exist");
    return suggestDroppedAssets(projectRoot, List.of(source)).getFirst();
  }

  /**
   * Suggests type and label for files that the user has dropped on the editor. Nothing is copied or saved.
   *
   * <p>The scripts are read once for all files, and each gets a label of its own. The path of a file from
   * outside the project is the one it would have after the import. For a file that already is in the project,
   * an existing declaration or decision is returned instead of a guess.
   *
   * @param projectRoot folder of the project
   * @param sources dropped files; {@code null} counts as none
   * @return one suggestion for each file, in the same order
   * @throws IOException if one of the files or the project doesn't exist
   */
  public List<AssetSuggestion> suggestDroppedAssets(Path projectRoot, List<Path> sources)
      throws IOException {
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    if (sources == null || sources.isEmpty()) return List.of();
    AssetDeclarationCatalog.Index catalog = declarations.scan(root);
    Set<String> used = new LinkedHashSet<>();
    catalog.byScopedLabel().values().forEach(value ->
        used.add(AssetPathHeuristics.scopeKey(value.owner(), value.label())));
    AssetLabelRegistry.Snapshot saved = registry.load(root);
    saved.entries().values().stream().filter(value -> value.status() != LabelStatus.DECLARED).forEach(value ->
        used.add(AssetPathHeuristics.scopeKey(value.owner(), value.label())));
    List<AssetSuggestion> result = new ArrayList<>();
    for (Path source : sources) {
      Path file = source == null ? null : source.toAbsolutePath().normalize();
      if (file == null || !Files.isRegularFile(file)) {
        throw new IOException("Dropped asset does not exist");
      }
      String relativePath = file.startsWith(root)
          ? AssetPathHeuristics.relative(root, file)
          : "assets/" + AssetPathHeuristics.recommendedDirectory(kindFromPath(file), AssetPathHeuristics.characterFolder(file.toString()))
              + "/" + file.getFileName();
      AssetDeclarationCatalog.Declaration declared = catalog.byPath().get(relativePath);
      AssetLabelRegistry.Entry decision = saved.entries().get(relativePath);
      if (file.startsWith(root) && declared != null) {
        result.add(inference.fromDeclaration(file, relativePath, declared, false,
            catalog.conflictingPaths().contains(relativePath), catalog.aliasCounts().getOrDefault(relativePath, 1)));
      } else if (file.startsWith(root) && decision != null
          && decision.status() != LabelStatus.SUGGESTED && decision.status() != LabelStatus.DECLARED) {
        result.add(inference.fromRegistry(file, relativePath, decision, false));
      } else {
        result.add(inference.infer(root, file, relativePath, catalog, used, true));
      }
    }
    return List.copyOf(result);
  }

  /**
   * Copies a file into the folder of the project that fits its type. A file that already is in the project
   * stays where it is.
   *
   * @param projectRoot folder of the project
   * @param source file to import
   * @param suggestion reviewed type and owner, or {@code null} to use the type guessed from the path
   * @return the file in the project. It has another name if one with its name already existed.
   * @throws IOException if the file doesn't exist or can't be copied
   */
  public Path importDroppedAsset(Path projectRoot, Path source, AssetSuggestion suggestion)
      throws IOException {
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    AssetKind kind = suggestion == null ? kindFromPath(source) : suggestion.kind();
    String owner = suggestion == null ? "" : suggestion.owner();
    return writer.importAsset(root, source, kind, owner);
  }

  /**
   * Saves what the user has decided about an asset, without changing any script. A {@code null} suggestion is
   * ignored.
   *
   * @param status the decision; {@code null} means {@link LabelStatus#LABELED}
   * @throws IOException if the saved labels can't be read or written
   */
  public synchronized void saveDecision(Path projectRoot, AssetSuggestion suggestion, LabelStatus status)
      throws IOException {
    if (suggestion == null) return;
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    AssetLabelRegistry.Snapshot saved = registry.load(root);
    Map<String, AssetLabelRegistry.Entry> entries = new LinkedHashMap<>(saved.entries());
    entries.put(suggestion.relativePath(), new AssetLabelRegistry.Entry(
        suggestion.kind(), suggestion.owner(), suggestion.label(),
        status == null ? LabelStatus.LABELED : status, suggestion.confidence(),
        suggestion.reason(), Instant.now().toString()));
    registry.save(root, saved.withEntries(entries));
  }

  /**
   * Adds the declaration for a reviewed asset to the scripts and saves the decision. Types that can't be
   * declared in a script, such as music, only get a saved label.
   *
   * @param projectRoot folder of the project
   * @param suggestion the reviewed asset
   * @return what was written
   * @throws IOException if the asset is missing, its label is already used, or a file can't be read or written
   */
  public synchronized AppliedDeclaration applyDeclaration(Path projectRoot, AssetSuggestion suggestion)
      throws IOException {
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    if (suggestion == null) throw new IOException("No asset selected");
    // Fail before editing scripts when the saved review state cannot be read.
    registry.load(root);
    AppliedDeclaration result = writer.apply(root, suggestion);
    saveDecision(root, suggestion, result.declaration().isBlank()
        ? LabelStatus.LABELED : LabelStatus.DECLARED);
    return result;
  }

  /**
   * Adds the declarations for several reviewed assets and saves the decisions. The scripts are read and written
   * only once. All assets are checked first, so a conflict changes nothing.
   *
   * @param projectRoot folder of the project
   * @param suggestions reviewed assets; {@code null} counts as none. An asset may be listed twice if both
   *     reviews agree.
   * @return what was written
   * @throws IOException if a review is missing or contradicts another, an asset is missing, a label is already
   *     used, or a file can't be read or written
   */
  public synchronized BatchAppliedDeclarations applyDeclarations(
      Path projectRoot, List<AssetSuggestion> suggestions) throws IOException {
    Path root = AssetPathHeuristics.requireProjectRoot(projectRoot);
    List<AssetSuggestion> batch = suggestions == null ? List.of() : new ArrayList<>(suggestions);
    if (batch.stream().anyMatch(java.util.Objects::isNull)) throw new IOException("No asset selected");
    Map<String, AssetSuggestion> unique = new LinkedHashMap<>();
    for (AssetSuggestion suggestion : batch) {
      AssetSuggestion prior = unique.putIfAbsent(suggestion.relativePath(), suggestion);
      if (prior != null && (prior.kind() != suggestion.kind()
          || !prior.owner().equals(suggestion.owner()) || !prior.label().equals(suggestion.label()))) {
        throw new IOException("Conflicting reviews for asset: " + suggestion.relativePath());
      }
    }
    batch = List.copyOf(unique.values());
    AssetLabelRegistry.Snapshot saved = registry.load(root);
    AssetDeclarationWriter.BatchWriteResult written = writer.applyAll(root, batch);
    Map<String, AssetLabelRegistry.Entry> entries = new LinkedHashMap<>(saved.entries());
    int labelsSaved = 0;
    for (AssetSuggestion suggestion : batch) {
      if (suggestion == null) continue;
      boolean declarable = !writer.declarationFor(suggestion).isBlank();
      if (!declarable) labelsSaved++;
      entries.put(suggestion.relativePath(), new AssetLabelRegistry.Entry(
          suggestion.kind(), suggestion.owner(), suggestion.label(),
          declarable ? LabelStatus.DECLARED : LabelStatus.LABELED,
          suggestion.confidence(), suggestion.reason(), Instant.now().toString()));
    }
    if (!batch.isEmpty()) {
      registry.save(root, saved.withEntries(entries));
    }
    return new BatchAppliedDeclarations(
        written.declarationFile(), written.declarationsGenerated(), labelsSaved,
        written.charactersAdded(), written.entryIncludeAdded());
  }

  /**
   * Returns the script line that would declare an asset, or an empty text if its type can't be declared or it
   * has no label.
   */
  public String declarationFor(AssetSuggestion suggestion) {
    return writer.declarationFor(suggestion);
  }

  /** Returns whether a file exists and has a file type that is known as an asset. */
  public static boolean isSupportedAsset(Path path) {
    return AssetPathHeuristics.isSupportedAsset(path);
  }

  /** Guesses the type of an asset from its path alone. See {@link AssetPathHeuristics#kindFromPath}. */
  public static AssetKind kindFromPath(Path path) {
    return AssetPathHeuristics.kindFromPath(path);
  }

  /** Turns a text into a valid ID. See {@link AssetPathHeuristics#sanitizeId}. */
  public static String sanitizeId(String value) {
    return AssetPathHeuristics.sanitizeId(value);
  }

  /**
   * Counts the assets by status and type and builds the result of a scan. A guess counts as certain from a
   * confidence of 0.8.
   */
  private ScanResult summarize(
      Path root, List<AssetSuggestion> suggestions, Set<String> characterIds, int scanIssues) {
    EnumMap<LabelStatus, Integer> byStatus = new EnumMap<>(LabelStatus.class);
    EnumMap<AssetKind, Integer> byKind = new EnumMap<>(AssetKind.class);
    int highConfidence = 0;
    int newAssets = 0;
    for (AssetSuggestion suggestion : suggestions) {
      byStatus.merge(suggestion.status(), 1, Integer::sum);
      byKind.merge(suggestion.kind(), 1, Integer::sum);
      if (suggestion.status() == LabelStatus.SUGGESTED && suggestion.confidence() >= 0.80) {
        highConfidence++;
      }
      if (suggestion.isNew()) newAssets++;
    }
    return new ScanResult(
        root, List.copyOf(suggestions), Map.copyOf(byStatus), Map.copyOf(byKind),
        Set.copyOf(characterIds), highConfidence, newAssets, scanIssues);
  }

  /**
   * What an asset is used for. This decides how it is declared in a script and in which folder an import puts
   * it.
   */
  public enum AssetKind {
    BACKGROUND("Background", true, false), CHARACTER_LAYER("Character layer", true, true),
    CHARACTER_SPRITE("Character sprite", true, true), PROP("Prop / scene object", true, true),
    PANEL("Comic panel", true, true), UI("UI art", true, true),
    EFFECT("Visual effect", true, true), PROJECT_ICON("Project icon", false, false),
    MUSIC("Music", false, false), SOUND_EFFECT("Sound effect", false, false), VOICE("Voice", false, false),
    AUDIO("Audio", false, false),
    VIDEO("Video", false, false), FONT("Font", false, false),
    DATA("Data", false, false), UNKNOWN("Unclassified", false, false);

    private final String displayName;
    /** Whether a script can declare the asset, which is the case for all pictures except project icons. */
    private final boolean vnsDeclarable;
    /**
     * Whether it is declared as a picture or layer of a character. Props, panels and effects are declared like
     * that too, under a name of their own.
     */
    private final boolean characterDeclaration;

    /**
     * Describes a type.
     *
     * @param displayName name shown to the user
     * @param vnsDeclarable whether a script can declare it
     * @param characterDeclaration whether it is declared as a picture or layer of a character
     */
    AssetKind(String displayName, boolean vnsDeclarable, boolean characterDeclaration) {
      this.displayName = displayName;
      this.vnsDeclarable = vnsDeclarable;
      this.characterDeclaration = characterDeclaration;
    }

    public String displayName() { return displayName; }
    /** Returns whether a script can declare assets of this type. */
    public boolean isVnsDeclarable() { return vnsDeclarable; }
    /** Returns whether the asset can belong to a character or another named thing. */
    public boolean acceptsOwner() { return characterDeclaration || this == VOICE; }
    /**
     * Returns whether it is declared with {@code @charimg} or {@code @charlayer}, which need the ID of a
     * character.
     */
    public boolean usesCharacterDeclaration() { return characterDeclaration; }

    /** Reads a type as saved by {@link #name}. Case is ignored, and anything unknown gives {@link #UNKNOWN}. */
    public static AssetKind parse(String value) {
      if (value == null || value.isBlank()) return UNKNOWN;
      try {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
        return UNKNOWN;
      }
    }
  }

  /** How far the label of an asset has been decided. */
  public enum LabelStatus {
    NEW("New", 0), MISSING("Missing file", 1), SUGGESTED("Needs review", 2),
    LABELED("Labeled", 3), DECLARED("Declared in VNS", 4), IGNORED("Ignored", 5),
    CONFLICT("Conflict", 6);

    private final String displayName;
    /** Place of the status in lists. Smaller numbers come first. */
    private final int sortOrder;

    LabelStatus(String displayName, int sortOrder) {
      this.displayName = displayName;
      this.sortOrder = sortOrder;
    }

    public String displayName() { return displayName; }
    /** Returns the place of the status in lists. Smaller numbers come first. */
    int sortOrder() { return sortOrder; }

    /**
     * Reads a status as saved by {@link #name}. Case is ignored, and anything unknown gives {@link #SUGGESTED},
     * so that the user reviews the asset again.
     */
    public static LabelStatus parse(String value) {
      if (value == null || value.isBlank()) return SUGGESTED;
      try {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
        return SUGGESTED;
      }
    }
  }

  /**
   * An asset with its type and label, whether declared, decided or only guessed. The values are cleaned when it
   * is created: IDs are made valid, and the owner is dropped if the type can't have one.
   *
   * @param file absolute path of the asset
   * @param relativePath path relative to the project, with forward slashes
   * @param kind what the asset is used for
   * @param owner ID of the character or thing it belongs to, or an empty text
   * @param label name of the asset within its owner
   * @param status how far the label has been decided
   * @param confidence how certain the guess is, 0 through 1
   * @param reason explanation for the user
   * @param declarationFile script that declares it, or {@code null}
   * @param declarationLine line in that script, counted from 1, or -1
   * @param isNew whether it was added since the last review
   */
  public record AssetSuggestion(
      Path file, String relativePath, AssetKind kind, String owner, String label,
      LabelStatus status, double confidence, String reason, Path declarationFile,
      int declarationLine, boolean isNew) {
    public AssetSuggestion {
      relativePath = AssetPathHeuristics.normalizeRelative(relativePath);
      kind = kind == null ? AssetKind.UNKNOWN : kind;
      owner = kind.acceptsOwner() ? sanitizeId(owner) : "";
      label = sanitizeId(label);
      status = status == null ? LabelStatus.SUGGESTED : status;
      confidence = Double.isFinite(confidence) ? Math.max(0.0, Math.min(1.0, confidence)) : 0.0;
      reason = reason == null ? "" : reason;
    }

    /** Returns a copy with the values that the user has confirmed. */
    public AssetSuggestion reviewed(AssetKind nextKind, String nextOwner, String nextLabel) {
      return new AssetSuggestion(
          file, relativePath, nextKind, nextOwner, nextLabel, LabelStatus.LABELED,
          1.0, "Reviewed in the Auto-label dashboard", declarationFile, declarationLine, isNew);
    }
  }

  /**
   * The result of a scan.
   *
   * @param projectRoot folder of the project
   * @param assets all assets, new ones first and the others by status. Declared or labeled files that no longer
   *     exist are included.
   * @param byStatus number of assets for each status; those without any are missing
   * @param byKind number of assets for each type; those without any are missing
   * @param characterIds characters that the scripts mention
   * @param highConfidenceSuggestions number of guesses with a confidence of at least 0.8
   * @param newAssets number of assets added since the last review
   * @param scanIssues number of assets that were left out because of an error
   */
  public record ScanResult(
      Path projectRoot, List<AssetSuggestion> assets, Map<LabelStatus, Integer> byStatus,
      Map<AssetKind, Integer> byKind, Set<String> characterIds, int highConfidenceSuggestions,
      int newAssets, int scanIssues) {
    public int declaredCount() { return byStatus.getOrDefault(LabelStatus.DECLARED, 0); }
    public int labeledCount() { return byStatus.getOrDefault(LabelStatus.LABELED, 0); }
    public int ignoredCount() { return byStatus.getOrDefault(LabelStatus.IGNORED, 0); }
    /** Returns how many assets need attention: those with a guess, a missing file or a conflict. */
    public int reviewCount() {
      return byStatus.getOrDefault(LabelStatus.SUGGESTED, 0)
          + byStatus.getOrDefault(LabelStatus.NEW, 0)
          + byStatus.getOrDefault(LabelStatus.MISSING, 0)
          + byStatus.getOrDefault(LabelStatus.CONFLICT, 0);
    }
    public int missingCount() { return byStatus.getOrDefault(LabelStatus.MISSING, 0); }
    /** Returns how many of the assets exist as files. This looks at the disk each time. */
    public int currentAssetCount() {
      return (int) assets.stream().filter(asset -> Files.isRegularFile(asset.file())).count();
    }
  }

  /**
   * What was written for one asset.
   *
   * @param declarationFile script with the declaration, or {@code null} if the type can't be declared
   * @param declaration the line in that script, or an empty text
   * @param characterAdded whether a character had to be declared for it
   * @param entryIncludeAdded whether a line that includes the script with the declarations was added to the
   *     start script; {@code false} if it was already there
   */
  public record AppliedDeclaration(
      Path declarationFile, String declaration, boolean characterAdded,
      boolean entryIncludeAdded) {}

  /**
   * What was written for several assets.
   *
   * @param declarationFile script for new declarations, or {@code null} if there were no assets
   * @param declarationsGenerated number of new declarations
   * @param labelsSaved number of assets whose type can't be declared and that only got a saved label
   * @param charactersAdded number of characters that had to be declared for them
   * @param entryIncludeAdded whether a line that includes the script with the declarations was added to the
   *     start script; {@code false} if it was already there
   */
  public record BatchAppliedDeclarations(
      Path declarationFile, int declarationsGenerated, int labelsSaved, int charactersAdded,
      boolean entryIncludeAdded) {}
}
