package com.jvn.core.menu.config;

import static com.jvn.core.config.ConfigDiagnostics.closestKeyHint;

import com.jvn.core.text.TextValues;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Parses and serializes {@link MenuButtonLayoutSpec} from/to a properties
 * representation.
 *
 * <h2>Property format</h2>
 * <pre>
 * menuId=main
 * resolution=1920x1080
 * menuType=main
 *
 * button.ids=new_game,load,settings,quit
 *
 * button.new_game.label=New Game
 * button.new_game.boundsX=0.25
 * button.new_game.boundsY=0.30
 * button.new_game.boundsW=0.50
 * button.new_game.boundsH=0.08
 * button.new_game.tag=primary
 * button.new_game.asset=assets/ui/btn.png
 * button.new_game.hoverAsset=assets/ui/btn_hover.png
 * button.new_game.disabledAsset=assets/ui/btn_disabled.png
 * </pre>
 */
public final class MenuButtonLayoutLoader {

  /** Keys that describe the whole layout. */
  private static final Set<String> HEADER_KEYS = Set.of(
      "menuId", "resolution", "menuType", "button.ids"
  );

  /** Known keys of a button. Others are kept as extras. */
  private static final Set<String> BUTTON_KEYS = Set.of(
      "label", "tag", "boundsX", "boundsY", "boundsW", "boundsH",
      "asset", "hoverAsset", "disabledAsset"
  );

  private MenuButtonLayoutLoader() {}

  // ── Parsing ──────────────────────────────────────────────────

  /**
   * A parsed layout with the problems found in it.
   *
   * @param spec the layout; an empty default if it was {@code null}
   * @param diagnostics messages for authors; empty if there were no problems
   */
  public record ParseResult(MenuButtonLayoutSpec spec, List<String> diagnostics) {
    public ParseResult {
      spec = spec == null ? MenuButtonLayoutSpec.empty("default", "default", null) : spec;
      diagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
    }
  }

  /**
   * Reads a layout and discards the diagnostics.
   *
   * @param props the properties; {@code null} gives an empty layout
   */
  public static MenuButtonLayoutSpec parse(Properties props) {
    return parseWithDiagnostics(props).spec();
  }

  /**
   * Reads a layout. Problems never stop the reading: a button with incomplete or unusable bounds loses only its
   * bounds, and unknown keys are kept as extras.
   *
   * <p>If {@code button.ids} is missing, the ids are taken from the keys, and the order of the buttons is then
   * not defined. A repeated id is ignored.
   *
   * @param props the properties; {@code null} gives an empty layout and a diagnostic
   */
  public static ParseResult parseWithDiagnostics(Properties props) {
    List<String> diagnostics = new ArrayList<>();
    if (props == null) {
      diagnostics.add("Properties was null; returning empty button layout");
      return new ParseResult(MenuButtonLayoutSpec.empty("default", "default", null), diagnostics);
    }
    warnUnknownKeys(props, diagnostics);

    String menuId = TextValues.trimOr(props.getProperty("menuId"), "default");
    String resolution = TextValues.trimOr(props.getProperty("resolution"), "default");
    String menuType = TextValues.trimOr(props.getProperty("menuType"), null);

    List<String> ids = parseCsv(props.getProperty("button.ids"));
    if (ids.isEmpty()) {
      ids = discoverButtonIds(props);
    }

    List<MenuButtonLayoutSpec.ButtonBounds> buttons = new ArrayList<>();
    Set<String> seenIds = new LinkedHashSet<>();
    for (String rawId : ids) {
      String id = TextValues.trimOr(rawId, null);
      if (id == null) continue;
      if (!seenIds.add(id)) {
        diagnostics.add("Duplicate button id '" + id + "'; later declaration ignored");
        continue;
      }
      String prefix = "button." + id + ".";

      String label = TextValues.trimOr(props.getProperty(prefix + "label"), null);
      String tag = TextValues.trimOr(props.getProperty(prefix + "tag"), null);
      Double boundsX = parseOptionalDouble(props.getProperty(prefix + "boundsX"), diagnostics, prefix + "boundsX");
      Double boundsY = parseOptionalDouble(props.getProperty(prefix + "boundsY"), diagnostics, prefix + "boundsY");
      Double boundsW = parseOptionalDouble(props.getProperty(prefix + "boundsW"), diagnostics, prefix + "boundsW");
      Double boundsH = parseOptionalDouble(props.getProperty(prefix + "boundsH"), diagnostics, prefix + "boundsH");
      BoundsFields fields = sanitizeBounds(boundsX, boundsY, boundsW, boundsH, diagnostics, id);
      String asset = TextValues.trimOr(props.getProperty(prefix + "asset"), null);
      String hoverAsset = TextValues.trimOr(props.getProperty(prefix + "hoverAsset"), null);
      String disabledAsset = TextValues.trimOr(props.getProperty(prefix + "disabledAsset"), null);

      // Collect per-button extras
      Map<String, String> extras = new LinkedHashMap<>();
      for (String key : props.stringPropertyNames()) {
        if (key.startsWith(prefix)) {
          String suffix = key.substring(prefix.length());
          if (!BUTTON_KEYS.contains(suffix)) {
            extras.put(suffix, props.getProperty(key));
          }
        }
      }

      buttons.add(new MenuButtonLayoutSpec.ButtonBounds(
          id, label, tag, fields.x(), fields.y(), fields.w(), fields.h(),
          asset, hoverAsset, disabledAsset, extras
      ));
    }

    // Collect top-level extras
    Map<String, String> extras = new LinkedHashMap<>();
    for (String key : props.stringPropertyNames()) {
      if (HEADER_KEYS.contains(key)) continue;
      if (key.startsWith("button.")) continue;
      extras.put(key, props.getProperty(key));
    }

    return new ParseResult(
        new MenuButtonLayoutSpec(menuId, resolution, menuType, buttons, extras),
        diagnostics
    );
  }

  // ── Serialization ────────────────────────────────────────────

  /**
   * Serialize a button layout spec to properties text.
   */
  public static String serialize(MenuButtonLayoutSpec spec) {
    if (spec == null) return "";
    StringBuilder out = new StringBuilder();
    out.append("# Button layout").append(System.lineSeparator());
    out.append("# bounds values <= 1 are fractions; > 1 are pixels").append(System.lineSeparator());
    out.append(System.lineSeparator());

    out.append("menuId=").append(spec.menuId()).append(System.lineSeparator());
    out.append("resolution=").append(spec.resolution()).append(System.lineSeparator());
    if (spec.menuType() != null) {
      out.append("menuType=").append(spec.menuType()).append(System.lineSeparator());
    }

    if (!spec.extras().isEmpty()) {
      for (Map.Entry<String, String> e : spec.extras().entrySet()) {
        out.append(e.getKey()).append("=").append(e.getValue()).append(System.lineSeparator());
      }
    }

    if (spec.buttons().isEmpty()) return out.toString();

    List<String> ids = new ArrayList<>();
    for (MenuButtonLayoutSpec.ButtonBounds b : spec.buttons()) {
      ids.add(b.id());
    }
    out.append(System.lineSeparator());
    out.append("button.ids=").append(String.join(",", ids)).append(System.lineSeparator());

    for (MenuButtonLayoutSpec.ButtonBounds b : spec.buttons()) {
      out.append(System.lineSeparator());
      String prefix = "button." + b.id() + ".";
      if (b.label() != null) out.append(prefix).append("label=").append(b.label()).append(System.lineSeparator());
      if (b.tag() != null) out.append(prefix).append("tag=").append(b.tag()).append(System.lineSeparator());
      if (b.boundsX() != null) out.append(prefix).append("boundsX=").append(format(b.boundsX())).append(System.lineSeparator());
      if (b.boundsY() != null) out.append(prefix).append("boundsY=").append(format(b.boundsY())).append(System.lineSeparator());
      if (b.boundsW() != null) out.append(prefix).append("boundsW=").append(format(b.boundsW())).append(System.lineSeparator());
      if (b.boundsH() != null) out.append(prefix).append("boundsH=").append(format(b.boundsH())).append(System.lineSeparator());
      if (b.assetPath() != null) out.append(prefix).append("asset=").append(b.assetPath()).append(System.lineSeparator());
      if (b.hoverAssetPath() != null) out.append(prefix).append("hoverAsset=").append(b.hoverAssetPath()).append(System.lineSeparator());
      if (b.disabledAssetPath() != null) out.append(prefix).append("disabledAsset=").append(b.disabledAssetPath()).append(System.lineSeparator());
      for (Map.Entry<String, String> e : b.extras().entrySet()) {
        out.append(prefix).append(e.getKey()).append("=").append(e.getValue()).append(System.lineSeparator());
      }
    }

    return out.toString();
  }

  /**
   * Converts a layout to properties, the reverse of {@link #parse}. Values that aren't set are left out.
   *
   * @param spec the layout; {@code null} gives empty properties
   */
  public static Properties toProperties(MenuButtonLayoutSpec spec) {
    Properties p = new Properties();
    if (spec == null) return p;

    p.setProperty("menuId", spec.menuId());
    p.setProperty("resolution", spec.resolution());
    if (spec.menuType() != null) p.setProperty("menuType", spec.menuType());

    for (Map.Entry<String, String> e : spec.extras().entrySet()) {
      p.setProperty(e.getKey(), e.getValue());
    }

    if (spec.buttons().isEmpty()) return p;

    List<String> ids = new ArrayList<>();
    for (MenuButtonLayoutSpec.ButtonBounds b : spec.buttons()) {
      ids.add(b.id());
    }
    p.setProperty("button.ids", String.join(",", ids));

    for (MenuButtonLayoutSpec.ButtonBounds b : spec.buttons()) {
      String prefix = "button." + b.id() + ".";
      if (b.label() != null) p.setProperty(prefix + "label", b.label());
      if (b.tag() != null) p.setProperty(prefix + "tag", b.tag());
      if (b.boundsX() != null) p.setProperty(prefix + "boundsX", format(b.boundsX()));
      if (b.boundsY() != null) p.setProperty(prefix + "boundsY", format(b.boundsY()));
      if (b.boundsW() != null) p.setProperty(prefix + "boundsW", format(b.boundsW()));
      if (b.boundsH() != null) p.setProperty(prefix + "boundsH", format(b.boundsH()));
      if (b.assetPath() != null) p.setProperty(prefix + "asset", b.assetPath());
      if (b.hoverAssetPath() != null) p.setProperty(prefix + "hoverAsset", b.hoverAssetPath());
      if (b.disabledAssetPath() != null) p.setProperty(prefix + "disabledAsset", b.disabledAssetPath());
      for (Map.Entry<String, String> e : b.extras().entrySet()) {
        p.setProperty(prefix + e.getKey(), e.getValue());
      }
    }

    return p;
  }

  // ── Utilities ────────────────────────────────────────────────

  /** The four bounds of a button, either all set or all {@code null}. */
  private record BoundsFields(Double x, Double y, Double w, Double h) {}

  /**
   * Checks the bounds of a button. Negative positions become 0. If a part is missing or a size isn't positive,
   * all four are dropped, and the menu's layout places the button. Each change adds a diagnostic.
   */
  private static BoundsFields sanitizeBounds(
      Double x,
      Double y,
      Double w,
      Double h,
      List<String> diagnostics,
      String buttonId
  ) {
    Double outX = x;
    Double outY = y;
    Double outW = w;
    Double outH = h;
    int parts = 0;
    if (outX != null) parts++;
    if (outY != null) parts++;
    if (outW != null) parts++;
    if (outH != null) parts++;
    if (parts > 0 && parts < 4) {
      diagnostics.add("Button '" + buttonId + "' has partial bounds; boundsX/boundsY/boundsW/boundsH must be set together");
      return new BoundsFields(null, null, null, null);
    }
    if (outX != null && outX < 0.0) {
      diagnostics.add("Button '" + buttonId + "' has negative boundsX; using 0");
      outX = 0.0;
    }
    if (outY != null && outY < 0.0) {
      diagnostics.add("Button '" + buttonId + "' has negative boundsY; using 0");
      outY = 0.0;
    }
    if (outW != null && outW <= 0.0) {
      diagnostics.add("Button '" + buttonId + "' has non-positive boundsW; dropping explicit bounds");
      return new BoundsFields(null, null, null, null);
    }
    if (outH != null && outH <= 0.0) {
      diagnostics.add("Button '" + buttonId + "' has non-positive boundsH; dropping explicit bounds");
      return new BoundsFields(null, null, null, null);
    }
    return new BoundsFields(outX, outY, outW, outH);
  }

  /**
   * Adds a diagnostic for button keys that have no id or field, and for unknown fields that look like a
   * misspelled known one. Other unknown fields are accepted silently, because they may be extras.
   */
  private static void warnUnknownKeys(Properties props, List<String> diagnostics) {
    if (props == null || diagnostics == null) return;
    for (String key : props.stringPropertyNames()) {
      if (HEADER_KEYS.contains(key)) continue;
      if (!key.startsWith("button.")) continue;
      if ("button.ids".equals(key)) continue;
      String rest = key.substring("button.".length());
      int dot = rest.indexOf('.');
      if (dot <= 0 || dot >= rest.length() - 1) {
        diagnostics.add("Malformed button property key '" + key + "'; expected button.<id>.<field>");
        continue;
      }
      String field = rest.substring(dot + 1);
      if (BUTTON_KEYS.contains(field)) continue;
      String suggestion = closestKeyHint(field, BUTTON_KEYS);
      if (suggestion.isBlank()) continue;
      diagnostics.add("Unknown button property '" + field + "' in '" + key + "'" + suggestion);
    }
  }

  /** Collects the button ids from the keys. Their order isn't defined. */
  private static List<String> discoverButtonIds(Properties props) {
    Set<String> ids = new LinkedHashSet<>();
    for (String key : props.stringPropertyNames()) {
      if (!key.startsWith("button.")) continue;
      if (key.equals("button.ids")) continue;
      String rest = key.substring("button.".length());
      int dot = rest.indexOf('.');
      if (dot > 0) {
        String id = rest.substring(0, dot).trim();
        if (!id.isEmpty()) ids.add(id);
      }
    }
    return new ArrayList<>(ids);
  }

  /** Splits a text at its commas. Blank parts are left out. */
  private static List<String> parseCsv(String value) {
    List<String> list = new ArrayList<>();
    if (value == null || value.isBlank()) return list;
    for (String part : value.split(",")) {
      String trimmed = part.trim();
      if (!trimmed.isEmpty()) list.add(trimmed);
    }
    return list;
  }

  /**
   * Reads a number, or returns {@code null} if it is missing. An unusable one also gives {@code null} and adds
   * a diagnostic.
   */
  private static Double parseOptionalDouble(String raw, List<String> diagnostics, String key) {
    if (raw == null || raw.isBlank()) return null;
    try {
      double value = Double.parseDouble(raw.trim());
      if (!Double.isFinite(value)) throw new NumberFormatException("non-finite");
      return value;
    } catch (NumberFormatException e) {
      if (diagnostics != null) {
        diagnostics.add("Invalid double for '" + key + "': " + raw);
      }
      return null;
    }
  }

  /** Writes a number with at most four decimals and a decimal point, without zeros at the end. */
  private static String format(double value) {
    if (Math.rint(value) == value && Math.abs(value) < 1e12) {
      return Long.toString(Math.round(value));
    }
    return String.format(Locale.ROOT, "%.4f", value)
        .replaceAll("0+$", "")
        .replaceAll("\\.$", "");
  }
}
