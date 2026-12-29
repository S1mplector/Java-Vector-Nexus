 package com.jvn.core.vn.ui;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.text.TextValues;

/**
 * Loads optional runtime cursor configuration from VN settings files.
 *
 * <p>Supported locations (first match wins):
 * <ul>
 *   <li>configured by {@code settingsFile} in {@code jvn.project}</li>
 *   <li>{@code config/settings/vn.settings}</li>
 *   <li>{@code config/vn.settings}</li>
 *   <li>{@code vn.settings}</li>
 * </ul>
 *
 * <p>Supported keys:
 * <ul>
 *   <li>{@code cursorAsset} (preferred), {@code cursor.asset}, {@code cursorPath}, {@code cursor.path}</li>
 *   <li>{@code cursorHotspotX} / {@code cursorHotspotY}
 *       (aliases: {@code cursor.hotspotX}, {@code cursor.hotspotY})</li>
 * </ul>
 */
public final class VnCursorConfigLoader {
  /** Where the settings are looked for if {@code jvn.project} names no file, in this order. */
  private static final String[] DEFAULT_SETTINGS_PATHS = new String[] {
      "config/settings/vn.settings",
      "config/vn.settings",
      "vn.settings"
  };

  /**
   * A mouse cursor image.
   *
   * @param assetPath the image, or {@code null} for the system's cursor
   * @param hotspotX horizontal position of the pointing spot in the image, in pixels
   * @param hotspotY vertical position of the pointing spot in the image, in pixels
   */
  public record VnCursorConfig(String assetPath, double hotspotX, double hotspotY) {
    public VnCursorConfig {
      assetPath = TextValues.trimToNull(assetPath);
      hotspotX = finiteOrZero(hotspotX);
      hotspotY = finiteOrZero(hotspotY);
    }
  }

  /**
   * The cursor with the problems found while loading it.
   *
   * @param config the settings, or {@code null} if no cursor is configured
   * @param diagnostics messages for authors; empty if there were no problems
   */
  public record LoadResult(VnCursorConfig config, List<String> diagnostics) {
    public LoadResult {
      diagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
    }
  }

  private VnCursorConfigLoader() {}

  /**
   * Loads the running game's cursor and discards the diagnostics.
   *
   * @return the cursor, or {@code null} if none is configured
   */
  public static VnCursorConfig loadFromAssets() {
    return loadFromAssetsWithDiagnostics().config();
  }

  /**
   * Loads the cursor of a project folder and discards the diagnostics.
   *
   * @return the cursor, or {@code null} if none is configured
   */
  public static VnCursorConfig loadFromProjectRoot(File projectRoot) {
    return loadFromProjectRootWithDiagnostics(projectRoot).config();
  }

  /** Loads the running game's cursor. */
  public static LoadResult loadFromAssetsWithDiagnostics() {
    return loadFromAssetsWithDiagnostics(new AssetCatalog());
  }

  /** Loads the cursor from these assets. */
  public static LoadResult loadFromAssetsWithDiagnostics(AssetCatalog assets) {
    List<String> diagnostics = new ArrayList<>();
    Properties props = loadPropertiesFromAssetsInternal(assets, diagnostics);
    VnCursorConfig cfg = parseConfig(props, diagnostics);
    return new LoadResult(cfg, diagnostics);
  }

  /** Loads the cursor of a project folder. */
  public static LoadResult loadFromProjectRootWithDiagnostics(File projectRoot) {
    List<String> diagnostics = new ArrayList<>();
    Properties props = loadPropertiesFromProjectRootInternal(projectRoot, diagnostics);
    VnCursorConfig cfg = parseConfig(props, diagnostics);
    return new LoadResult(cfg, diagnostics);
  }

  /**
   * Reads the first settings file that can be opened. Files that are missing or damaged add a diagnostic, and
   * the next one is tried.
   *
   * @return the settings, or {@code null} if there are none
   */
  private static Properties loadPropertiesFromAssetsInternal(AssetCatalog assets, List<String> diagnostics) {
    if (assets == null) return null;
    for (String path : candidatePathsFromAssets(assets, diagnostics)) {
      try (InputStream in = assets.open(AssetType.SCRIPT, path)) {
        if (in == null) continue;
        Properties p = new Properties();
        p.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
        return p;
      } catch (Exception ex) {
        if (diagnostics != null) {
          diagnostics.add("Failed to parse settings at '" + path + "': " + simplify(ex));
        }
      }
    }
    return null;
  }

  /**
   * Reads the first settings file that exists in the project folder. A file that can't be read adds a
   * diagnostic, and the next one is tried. Missing files are skipped silently.
   *
   * @return the settings, or {@code null} if there are none
   */
  private static Properties loadPropertiesFromProjectRootInternal(File projectRoot, List<String> diagnostics) {
    if (projectRoot == null) return null;
    for (String rel : candidatePathsFromProjectRoot(projectRoot, diagnostics)) {
      File file = new File(projectRoot, rel);
      if (!file.exists() || !file.isFile()) continue;
      try (FileInputStream fis = new FileInputStream(file)) {
        Properties p = new Properties();
        p.load(new java.io.InputStreamReader(fis, StandardCharsets.UTF_8));
        return p;
      } catch (Exception ex) {
        if (diagnostics != null) {
          diagnostics.add("Failed to parse settings file '" + file.getPath() + "': " + simplify(ex));
        }
      }
    }
    return null;
  }

  /** Returns the paths to try: the one named in {@code jvn.project}, then the usual ones. */
  private static List<String> candidatePathsFromAssets(AssetCatalog assets, List<String> diagnostics) {
    Set<String> out = new LinkedHashSet<>();
    String configured = readManifestSettingsPath(assets, diagnostics);
    if (configured != null) out.add(configured);
    for (String path : DEFAULT_SETTINGS_PATHS) out.add(path);
    return new ArrayList<>(out);
  }

  /**
   * Returns the paths to try, relative to the project folder: the one named in {@code jvn.project}, then the
   * usual ones.
   */
  private static List<String> candidatePathsFromProjectRoot(File projectRoot, List<String> diagnostics) {
    Set<String> out = new LinkedHashSet<>();
    String configured = readManifestSettingsPath(projectRoot, diagnostics);
    if (configured != null) out.add(configured);
    for (String path : DEFAULT_SETTINGS_PATHS) out.add(path);
    return new ArrayList<>(out);
  }

  /**
   * Returns the value of {@code settingsFile} in the game's {@code jvn.project}. Returns {@code null} if there
   * is none, and adds a diagnostic if the file can't be read.
   */
  private static String readManifestSettingsPath(AssetCatalog assets, List<String> diagnostics) {
    if (assets == null) return null;
    try (InputStream in = assets.open(AssetType.SCRIPT, "jvn.project")) {
      if (in == null) return null;
      Properties p = new Properties();
      p.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
      return TextValues.trimToNull(p.getProperty("settingsFile"));
    } catch (Exception ex) {
      if (diagnostics != null) {
        diagnostics.add("Failed to read jvn.project from assets for settingsFile: " + simplify(ex));
      }
      return null;
    }
  }

  /**
   * Returns the value of {@code settingsFile} in the {@code jvn.project} of a folder. Returns {@code null} if
   * there is none, and adds a diagnostic if the file can't be read.
   */
  private static String readManifestSettingsPath(File projectRoot, List<String> diagnostics) {
    File manifest = new File(projectRoot, "jvn.project");
    if (!manifest.exists() || !manifest.isFile()) return null;
    try (FileInputStream fis = new FileInputStream(manifest)) {
      Properties p = new Properties();
      p.load(new java.io.InputStreamReader(fis, StandardCharsets.UTF_8));
      return TextValues.trimToNull(p.getProperty("settingsFile"));
    } catch (Exception ex) {
      if (diagnostics != null) {
        diagnostics.add("Failed to read jvn.project for settingsFile: " + simplify(ex));
      }
      return null;
    }
  }

  /** Takes the cursor from the settings. Returns {@code null} if they are {@code null} or name no image. */
  private static VnCursorConfig parseConfig(Properties props, List<String> diagnostics) {
    if (props == null) return null;

    String assetPath = firstNonBlank(
        props.getProperty("cursorAsset"),
        props.getProperty("cursor.asset"),
        props.getProperty("cursorPath"),
        props.getProperty("cursor.path"));
    if (assetPath == null) return null;

    double hotspotX = parseDouble(props, diagnostics, 0.0, "cursorHotspotX", "cursor.hotspotX");
    double hotspotY = parseDouble(props, diagnostics, 0.0, "cursorHotspotY", "cursor.hotspotY");

    return new VnCursorConfig(assetPath, hotspotX, hotspotY);
  }

  /**
   * Reads a number under one of two keys. Text that isn't a number adds a diagnostic and gives the fallback.
   *
   * @param alias second key, used if the first is missing or blank; may be {@code null}
   */
  private static double parseDouble(
      Properties props,
      List<String> diagnostics,
      double fallback,
      String key,
      String alias
  ) {
    String raw = firstNonBlank(
        props.getProperty(key),
        alias == null ? null : props.getProperty(alias));
    if (raw == null) return fallback;
    try {
      double parsed = Double.parseDouble(raw.trim());
      return Double.isFinite(parsed) ? parsed : fallback;
    } catch (Exception ex) {
      if (diagnostics != null) {
        diagnostics.add("Invalid number for '" + key + "': '" + raw + "'; using " + fallback);
      }
      return fallback;
    }
  }

  /** Returns the first value that isn't blank, trimmed, or {@code null}. */
  private static String firstNonBlank(String... values) {
    if (values == null) return null;
    for (String value : values) {
      String normalized = TextValues.trimToNull(value);
      if (normalized != null) return normalized;
    }
    return null;
  }

  /** Returns a value, or 0 if it is infinite or not a number. */
  private static double finiteOrZero(double value) {
    return Double.isFinite(value) ? value : 0.0;
  }

  /** Returns the message of an error, or its class name if it has none. */
  private static String simplify(Exception ex) {
    if (ex == null) return "unknown";
    String msg = ex.getMessage();
    return (msg == null || msg.isBlank()) ? ex.getClass().getSimpleName() : msg;
  }
}
