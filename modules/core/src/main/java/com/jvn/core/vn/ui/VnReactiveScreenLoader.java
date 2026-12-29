package com.jvn.core.vn.ui;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.text.TextValues;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * Loads the definitions of overlay screens from {@code .facet}, {@code .screen} and {@code .properties} files.
 *
 * <p>A screen is found by its id, first as {@code config/facets/id.facet}, then under {@code config/screens}
 * and {@code screens}, and last without a folder. All formats use the same keys: those of the screen itself,
 * {@code button.id.*} for its buttons and {@code node.id.*} for an interface tree. {@code buttons} and
 * {@code nodes} list the ids in their order. Without such a list they are taken from the keys, and their order
 * is then not defined.
 *
 * <p>Problems are reported as diagnostics and never thrown.
 */
public final class VnReactiveScreenLoader {
  /**
   * A screen with the problems found while loading it.
   *
   * @param screen the screen, or {@code null} if it doesn't exist
   * @param diagnostics messages for authors; empty if there were no problems
   */
  public record LoadResult(VnReactiveScreenSpec screen, List<String> diagnostics) {
    public LoadResult {
      diagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
    }
  }

  /**
   * The contents of a definition file.
   *
   * @param path path it was read from, used in diagnostics
   * @param properties its keys and values
   */
  private record LoadedProperties(String path, Properties properties) {
  }

  private VnReactiveScreenLoader() {
  }

  /** Loads a screen from the running game's assets. */
  public static LoadResult loadFromAssets(String id) {
    return load(new AssetCatalog(), id);
  }

  /**
   * Loads a screen from these assets.
   *
   * @param id name of the screen; a blank one gives a diagnostic
   * @return the screen, or {@code null} with it if there is no file for the id; a missing file adds no
   *     diagnostic
   */
  public static LoadResult load(AssetCatalog assets, String id) {
    List<String> diagnostics = new ArrayList<>();
    String screenId = TextValues.trimOr(id, null);
    if (screenId == null) {
      diagnostics.add("Reactive screen id is blank");
      return new LoadResult(null, diagnostics);
    }
    LoadedProperties loaded = loadFirstProperties(assets, diagnostics, screenPaths(screenId));
    if (loaded == null) {
      return new LoadResult(null, diagnostics);
    }
    return new LoadResult(parse(screenId, loaded.properties(), diagnostics, loaded.path()), diagnostics);
  }

  /**
   * Converts the properties to a screen. Some keys have a second name, such as {@code body} for {@code text}. A
   * screen that waits for a result is modal by default and isn't closed by advancing the story.
   *
   * @param fallbackId id for a file that doesn't contain one
   * @param sourcePath path of the file, for diagnostics
   */
  private static VnReactiveScreenSpec parse(String fallbackId, Properties p, List<String> diagnostics, String sourcePath) {
    String id = TextValues.trimOr(p.getProperty("id"), fallbackId);
    double x = parseDouble(p, "x", 0.18, diagnostics, sourcePath);
    double y = parseDouble(p, "y", 0.18, diagnostics, sourcePath);
    double width = parseDoubleAlias(p, "width", "w", 0.64, diagnostics, sourcePath);
    double height = parseDoubleAlias(p, "height", "h", 0.42, diagnostics, sourcePath);
    boolean callScreen = TextValues.parseBoolean(p.getProperty("call"), false);
    List<VnReactiveScreenSpec.Button> buttons = parseButtons(id, p, diagnostics, sourcePath);
    return new VnReactiveScreenSpec(
        id,
        text(p, "title", id),
        text(p, "text", text(p, "body", "")),
        text(p, "visibleIf", ""),
        x,
        y,
        width,
        height,
        TextValues.parseBoolean(p.getProperty("modal"), callScreen),
        TextValues.parseBoolean(p.getProperty("dim"), TextValues.parseBoolean(p.getProperty("dimBackground"), true)),
        TextValues.parseBoolean(p.getProperty("dismiss"), TextValues.parseBoolean(p.getProperty("dismissOnAdvance"), !callScreen)),
        callScreen,
        parseLong(p.getProperty("timer"), 0L, diagnostics, sourcePath, "timer"),
        text(p, "timerAction", callScreen ? "return" : "hide"),
        text(p, "timerTarget", ""),
        text(p, "returnKey", "screen.return." + id),
        buttons,
        parseFacet(p, diagnostics, sourcePath)
    );
  }

  /**
   * Reads the interface tree. An unknown type adds a diagnostic and becomes text.
   *
   * @return the tree, or {@code null} if the file has no nodes
   */
  private static VnFacetSpec parseFacet(Properties p, List<String> diagnostics, String sourcePath) {
    List<String> ids = parseCsv(p.getProperty("nodes"));
    if (ids.isEmpty()) {
      Set<String> found = new LinkedHashSet<>();
      for (String key : p.stringPropertyNames()) {
        if (!key.startsWith("node.")) continue;
        int dot = key.indexOf('.', "node.".length());
        if (dot > "node.".length()) found.add(key.substring("node.".length(), dot));
      }
      ids = new ArrayList<>(found);
    }
    if (ids.isEmpty()) return null;
    List<VnFacetSpec.Node> nodes = new ArrayList<>();
    for (String id : ids) {
      String prefix = "node." + id + ".";
      String typeRaw = text(p, prefix + "type", "text");
      VnFacetSpec.Type type = VnFacetSpec.Type.parse(typeRaw);
      if (!type.name().equalsIgnoreCase(typeRaw)) {
        diagnostics.add("Unknown facet node type '" + typeRaw + "' for " + id + " in " + sourcePath);
      }
      nodes.add(new VnFacetSpec.Node(
          id, type, text(p, prefix + "parent", "root"),
          text(p, prefix + "text", ""), text(p, prefix + "value", ""),
          text(p, prefix + "visibleIf", ""),
          parseDouble(p, prefix + "x", 0.0, diagnostics, sourcePath),
          parseDouble(p, prefix + "y", 0.0, diagnostics, sourcePath),
          parseDouble(p, prefix + "width", 1.0, diagnostics, sourcePath),
          parseDouble(p, prefix + "height", 0.1, diagnostics, sourcePath),
          text(p, prefix + "source", ""), text(p, prefix + "region", "")
      ));
    }
    return new VnFacetSpec(text(p, "root", "root"), nodes);
  }

  /**
   * Reads the buttons. Those without a position are placed in a centered row near the lower edge of the screen,
   * each 0.18 to 0.28 wide depending on their number.
   *
   * @param screenId id of the screen that they belong to
   */
  private static List<VnReactiveScreenSpec.Button> parseButtons(
      String screenId,
      Properties p,
      List<String> diagnostics,
      String sourcePath
  ) {
    List<String> ids = parseCsv(first(p.getProperty("buttons"), p.getProperty("items")));
    if (ids.isEmpty()) ids = collectButtonIds(p);
    List<VnReactiveScreenSpec.Button> buttons = new ArrayList<>();
    int index = 0;
    int count = Math.max(1, ids.size());
    double buttonWidth = Math.min(0.28, Math.max(0.18, 0.82 / count));
    double gap = 0.03;
    double totalWidth = count * buttonWidth + Math.max(0, count - 1) * gap;
    double startX = Math.max(0.06, (1.0 - totalWidth) * 0.5);
    for (String rawId : ids) {
      String id = TextValues.trimOr(rawId, null);
      if (id == null) continue;
      String prefix = "button." + id + ".";
      buttons.add(new VnReactiveScreenSpec.Button(
          id,
          text(p, prefix + "label", id),
          text(p, prefix + "action", "noop"),
          text(p, prefix + "target", ""),
          TextValues.parseBoolean(p.getProperty(prefix + "enabled"), true),
          text(p, prefix + "enabledIf", ""),
          text(p, prefix + "visibleIf", ""),
          parseDouble(p, prefix + "x", startX + index * (buttonWidth + gap), diagnostics, sourcePath),
          parseDouble(p, prefix + "y", 0.74, diagnostics, sourcePath),
          parseDouble(p, prefix + "width", buttonWidth, diagnostics, sourcePath),
          parseDouble(p, prefix + "height", 0.16, diagnostics, sourcePath),
          text(p, prefix + "space", text(p, prefix + "coordinateSpace", "screen"))
      ));
      index++;
    }
    return buttons;
  }

  /**
   * Reads the first file that exists. Each path is tried in the config, script and other assets. A file that
   * can't be read adds a diagnostic, and the search goes on.
   *
   * @return the contents, or {@code null} if there is no usable file
   */
  private static LoadedProperties loadFirstProperties(AssetCatalog assets, List<String> diagnostics, String... paths) {
    if (assets == null || paths == null) return null;
    for (String path : paths) {
      if (path == null || path.isBlank()) continue;
      for (AssetType type : new AssetType[] {AssetType.CONFIG, AssetType.SCRIPT, AssetType.OTHER}) {
        try {
          if (!assets.exists(type, path)) continue;
          try (InputStream in = assets.open(type, path)) {
            Properties props = new Properties();
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return new LoadedProperties(path, props);
          }
        } catch (Exception ex) {
          diagnostics.add("Failed to load reactive screen '" + path + "': " + ex.getMessage());
        }
      }
    }
    return null;
  }

  /** Returns the paths where a screen may be found, best one first. */
  private static String[] screenPaths(String id) {
    return new String[] {
        "config/facets/" + id + ".facet",
        "config/screens/" + id + ".screen",
        "config/screens/" + id + ".properties",
        "screens/" + id + ".screen",
        "screens/" + id + ".properties",
        id + ".screen",
        id + ".properties",
        id + ".facet"
    };
  }

  /** Collects the ids from keys such as {@code button.start.label}. Their order isn't defined. */
  private static List<String> collectButtonIds(Properties p) {
    Set<String> ids = new LinkedHashSet<>();
    for (String key : p.stringPropertyNames()) {
      if (!key.startsWith("button.")) continue;
      int dot = key.indexOf('.', "button.".length());
      if (dot <= "button.".length()) continue;
      String id = key.substring("button.".length(), dot).trim();
      if (!id.isEmpty()) ids.add(id);
    }
    return new ArrayList<>(ids);
  }

  /** Splits a text at its commas. Blank parts are left out. */
  private static List<String> parseCsv(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<String> out = new ArrayList<>();
    for (String part : raw.split(",")) {
      String value = TextValues.trimOr(part, null);
      if (value != null) out.add(value);
    }
    return out;
  }

  /** Returns the trimmed value of a key, or the fallback if the key is missing. A blank value counts as set. */
  private static String text(Properties p, String key, String fallback) {
    String value = p.getProperty(key);
    return value == null ? fallback : value.trim();
  }

  /** Returns the first text unless it is blank. */
  private static String first(String a, String b) {
    return a != null && !a.isBlank() ? a : b;
  }

  /** Reads a number. A missing one gives the fallback, and one that can't be read a diagnostic as well. */
  private static double parseDouble(Properties p, String key, double fallback, List<String> diagnostics, String sourcePath) {
    String raw = p.getProperty(key);
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Double.parseDouble(raw.trim());
    } catch (NumberFormatException ex) {
      diagnostics.add("Invalid number for '" + key + "' in " + sourcePath + ": " + raw);
      return fallback;
    }
  }

  /** Reads a number under its main key, or under the alias if the main key is missing. */
  private static double parseDoubleAlias(
      Properties p,
      String primary,
      String alias,
      double fallback,
      List<String> diagnostics,
      String sourcePath
  ) {
    if (p.getProperty(primary) != null) {
      return parseDouble(p, primary, fallback, diagnostics, sourcePath);
    }
    return parseDouble(p, alias, fallback, diagnostics, sourcePath);
  }

  /**
   * Reads a whole number. A missing one gives the fallback, and one that can't be read a diagnostic as well.
   *
   * @param key name of the setting, for the diagnostic
   */
  private static long parseLong(String raw, long fallback, List<String> diagnostics, String sourcePath, String key) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Long.parseLong(raw.trim());
    } catch (NumberFormatException ex) {
      diagnostics.add("Invalid integer for '" + key + "' in " + sourcePath + ": " + raw);
      return fallback;
    }
  }
}
