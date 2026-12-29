package com.jvn.core.vn;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Finds the script with which a game starts. These places are asked in this order, and the first that names a
 * script wins:
 * <ol>
 * <li>the script that the caller asks for</li>
 * <li>{@code entryVns} in the project's {@code jvn.project}</li>
 * <li>the system property {@code jvn.entryVns}, which the runtime sets for code that doesn't know the project
 * folder</li>
 * <li>the scripts in the project folder, preferring names such as {@code prologue} and {@code start}</li>
 * </ol>
 *
 * <p>Scripts are always named by their path relative to the scripts folder, see {@link #normalizeScriptKey}.
 */
public final class VnEntryScriptResolver {
  private static final String ENTRY_SCRIPT_PROPERTY = "jvn.entryVns";
  /** Paths that are taken as the start of the story if nothing else names it, the best one first. */
  private static final List<String> PREFERRED_SCRIPT_KEYS = List.of(
      "story/prologue.vns",
      "prologue.vns",
      "story/main.vns",
      "main.vns",
      "story/start.vns",
      "start.vns"
  );

  private VnEntryScriptResolver() {
  }

  /**
   * Finds the script a game starts with. The order is described at the
   * {@linkplain VnEntryScriptResolver class}. A script that is named explicitly, in the manifest or in the
   * system property isn't checked for existence.
   *
   * @param explicitScript script to use in any case, or blank
   * @param projectRoot project folder, or {@code null} to leave out the places that need it
   * @return path relative to the scripts folder, or {@code null} if there is no script
   */
  public static String resolveEntryScript(String explicitScript, File projectRoot) {
    String explicit = normalizeScriptKey(explicitScript);
    if (explicit != null) return explicit;

    String fromManifest = resolveFromManifest(projectRoot);
    if (fromManifest != null) return fromManifest;

    String fromProperty = resolveFromSystemProperty();
    if (fromProperty != null) return fromProperty;

    return discoverFromProject(projectRoot);
  }

  /**
   * Returns the entry script set in the project's {@code jvn.project}.
   *
   * @param projectRoot project folder; may be {@code null}
   * @return path relative to the scripts folder, or {@code null} if the file is missing, can't be read or names
   *     no script
   */
  public static String resolveFromManifest(File projectRoot) {
    if (projectRoot == null) return null;
    File manifest = new File(projectRoot, "jvn.project");
    if (!manifest.isFile()) return null;
    Properties props = new Properties();
    try (FileInputStream fis = new FileInputStream(manifest)) {
      props.load(fis);
    } catch (IOException e) {
      return null;
    }
    return normalizeScriptKey(props.getProperty("entryVns"));
  }

  /** Returns the entry script set with {@link #publishToSystemProperty}, or {@code null} if there is none. */
  public static String resolveFromSystemProperty() {
    return normalizeScriptKey(System.getProperty(ENTRY_SCRIPT_PROPERTY));
  }

  /** Sets the entry script for this process, for later calls without a project folder. A blank name removes it. */
  public static void publishToSystemProperty(String scriptName) {
    String normalized = normalizeScriptKey(scriptName);
    if (normalized == null) {
      System.clearProperty(ENTRY_SCRIPT_PROPERTY);
    } else {
      System.setProperty(ENTRY_SCRIPT_PROPERTY, normalized);
    }
  }

  /**
   * Returns a script path relative to the scripts folder. Backslashes become forward slashes, and a leading
   * {@code ./}, {@code /}, {@code game/scripts/} or {@code scripts/} is removed. Different ways to write the
   * same path thus become equal.
   *
   * @param raw path from a file or the user; may be {@code null}
   * @return the path, or {@code null} if nothing is left
   */
  public static String normalizeScriptKey(String raw) {
    if (raw == null) return null;
    String script = raw.trim().replace('\\', '/');
    if (script.isBlank()) return null;
    while (script.startsWith("./")) script = script.substring(2);
    while (script.startsWith("/")) script = script.substring(1);
    if (script.startsWith("game/scripts/")) script = script.substring("game/scripts/".length());
    if (script.startsWith("scripts/")) script = script.substring("scripts/".length());
    return script.isBlank() ? null : script;
  }

  /**
   * Searches a project for scripts, in {@code scripts} or, if there is no such folder, in {@code game/scripts},
   * and picks the most likely start of the story.
   *
   * @return path relative to the scripts folder, or {@code null} if there is no script or the folder can't be
   *     read
   */
  static String discoverFromProject(File projectRoot) {
    if (projectRoot == null) return null;
    Path root = projectRoot.toPath().toAbsolutePath().normalize();
    Path scriptsRootPath = root.resolve("scripts");
    if (!Files.isDirectory(scriptsRootPath)) {
      scriptsRootPath = root.resolve("game").resolve("scripts");
    }
    if (!Files.isDirectory(scriptsRootPath)) return null;
    final Path scriptsRoot = scriptsRootPath;

    List<String> scriptKeys = new ArrayList<>();
    try (var stream = Files.walk(scriptsRoot)) {
      stream.filter(Files::isRegularFile)
          .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".vns"))
          .forEach(path -> {
            String key = scriptsRoot.relativize(path).toString().replace('\\', '/');
            if (!key.isBlank()) scriptKeys.add(key);
          });
    } catch (IOException e) {
      return null;
    }
    return pickBestScript(scriptKeys);
  }

  /**
   * Picks the most likely start of the story. Scripts with an equal rating are taken in alphabetical order, so
   * the result doesn't depend on the order of the files.
   *
   * @param scriptKeys paths of the scripts; may be {@code null}
   * @return the best one, or {@code null} if there is none
   */
  static String pickBestScript(List<String> scriptKeys) {
    if (scriptKeys == null || scriptKeys.isEmpty()) return null;
    LinkedHashSet<String> normalized = new LinkedHashSet<>();
    for (String key : scriptKeys) {
      String cleaned = normalizeScriptKey(key);
      if (cleaned != null) normalized.add(cleaned);
    }
    if (normalized.isEmpty()) return null;

    List<String> ordered = new ArrayList<>(normalized);
    ordered.sort(Comparator
        .comparingInt(VnEntryScriptResolver::priorityScore)
        .thenComparing(s -> s.toLowerCase(Locale.ROOT)));
    return ordered.get(0);
  }

  /**
   * Rates how likely a script is the start of the story; lower is better. Paths in
   * {@link #PREFERRED_SCRIPT_KEYS} come first, then file names that contain {@code prologue}, {@code start} or
   * {@code main}, and then all others.
   */
  private static int priorityScore(String scriptKey) {
    if (scriptKey == null) return Integer.MAX_VALUE;
    String key = scriptKey.toLowerCase(Locale.ROOT);
    int preferredIndex = PREFERRED_SCRIPT_KEYS.indexOf(key);
    if (preferredIndex >= 0) return preferredIndex;

    String file = key.substring(key.lastIndexOf('/') + 1);
    if (file.contains("prologue")) return 100;
    if (file.contains("start")) return 110;
    if (file.contains("main")) return 120;
    return 1000;
  }
}
