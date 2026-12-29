package com.jvn.core.vn;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.io.PropertiesFiles;
import com.jvn.core.text.TextValues;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads and saves the {@link VnEyeFocusProfile}s of a project. Puppeteer writes them to the project folder, and
 * the game reads them from its assets.
 *
 * <p>They are kept in one properties file. {@code profile.count} tells how many there are, and each has keys
 * such as {@code profile.0.character}, {@code profile.0.expression}, {@code profile.0.sourceX} and
 * {@code profile.0.layer.7}. If the count is missing, the highest number in the keys is used.
 */
public final class VnEyeFocusProfileStore {
  private static final Logger log = LoggerFactory.getLogger(VnEyeFocusProfileStore.class);
  /** Path of the file within the project folder. */
  public static final String CONFIG_PATH = "config/puppeteer/eye-focus.properties";
  /** Path of the file within the game's config assets. */
  public static final String ASSET_CONFIG_PATH = "puppeteer/eye-focus.properties";

  private VnEyeFocusProfileStore() {}

  /**
   * Loads the profiles of a project folder. If the file exists but can't be read, a copy of it is kept, because
   * Puppeteer will save over it.
   *
   * @param projectRoot project folder; {@code null} gives no profiles
   * @return the profiles, unmodifiable; empty if there are none or the file can't be read
   */
  public static List<VnEyeFocusProfile> load(File projectRoot) {
    if (projectRoot == null) return List.of();
    Path file = projectRoot.toPath().resolve(CONFIG_PATH);
    if (!Files.isRegularFile(file)) return List.of();
    try {
      return parse(PropertiesFiles.load(file));
    } catch (IOException e) {
      log.warn("Could not read eye focus profiles: {}", e.toString());
      // Closing Puppeteer saves over this file.
      PropertiesFiles.keepUnreadableCopy(file);
      return List.of();
    }
  }

  /**
   * Saves the profiles to a project folder, replacing all earlier ones. A failure is only logged. Nothing
   * happens if either argument is {@code null}.
   */
  public static void save(File projectRoot, Iterable<VnEyeFocusProfile> profiles) {
    if (projectRoot == null || profiles == null) return;
    Path file = projectRoot.toPath().resolve(CONFIG_PATH);
    Properties props = write(profiles);
    try {
      PropertiesFiles.store(file, props, "JVN Puppeteer eye focus profiles");
    } catch (IOException e) {
      log.warn("Could not save eye focus profiles: {}", e.toString());
    }
  }

  /**
   * Loads the profiles of the running game. The file is looked for at both paths, among the config assets and
   * then among the other ones, and the first that can be read is used.
   *
   * @param assets the game's assets; {@code null} gives no profiles
   * @return the profiles by {@linkplain VnEyeFocusProfile#key() key}, unmodifiable; empty if there are none
   */
  public static Map<String, VnEyeFocusProfile> loadFromAssets(AssetCatalog assets) {
    if (assets == null) return Map.of();
    List<String> candidates = List.of(
        ASSET_CONFIG_PATH,
        CONFIG_PATH
    );
    for (String candidate : candidates) {
      Properties props = loadAssetProperties(assets, AssetType.CONFIG, candidate);
      if (props == null) {
        props = loadAssetProperties(assets, AssetType.OTHER, candidate);
      }
      if (props == null) continue;
      return byKey(parse(props));
    }
    return Map.of();
  }

  /**
   * Converts profiles to properties that {@link #parse} reads. Profiles without a character are left out, and
   * numbers are written with a decimal point on every computer.
   */
  public static Properties write(Iterable<VnEyeFocusProfile> profiles) {
    Properties props = new Properties();
    int index = 0;
    for (VnEyeFocusProfile profile : profiles) {
      if (profile == null || profile.characterId().isBlank()) continue;
      String prefix = "profile." + index + ".";
      props.setProperty(prefix + "character", profile.characterId());
      props.setProperty(prefix + "expression", profile.expression());
      if (!profile.sourceAnchor().isBlank()) {
        props.setProperty(prefix + "sourceAnchor", profile.sourceAnchor());
      }
      props.setProperty(prefix + "sourceX", Double.toString(profile.sourceX()));
      props.setProperty(prefix + "sourceY", Double.toString(profile.sourceY()));
      props.setProperty(prefix + "deadZone", Double.toString(profile.deadZone()));
      props.setProperty(prefix + "maxNudge", Double.toString(profile.maxNudgePx()));
      props.setProperty(prefix + "strength", Double.toString(profile.strength()));
      for (int keypad = 1; keypad <= 9; keypad++) {
        String layer = profile.layerIdFor(keypad);
        if (layer != null && !layer.isBlank()) {
          props.setProperty(prefix + "layer." + keypad, layer);
        }
      }
      index++;
    }
    props.setProperty("profile.count", Integer.toString(index));
    return props;
  }

  /**
   * Reads profiles from properties. Entries without a character are left out, and numbers that can't be read
   * get their defaults.
   *
   * @param props the properties; {@code null} gives no profiles
   * @return the profiles in the order of their numbers, unmodifiable
   */
  public static List<VnEyeFocusProfile> parse(Properties props) {
    if (props == null) return List.of();
    int count = parseInt(props.getProperty("profile.count"), -1);
    if (count < 0) {
      count = inferCount(props);
    }
    List<VnEyeFocusProfile> profiles = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      VnEyeFocusProfile profile = parseProfile(props, "profile." + i + ".");
      if (profile != null) {
        profiles.add(profile);
      }
    }
    return List.copyOf(profiles);
  }

  /**
   * Returns the profiles by {@linkplain VnEyeFocusProfile#key() key}. If two have the same key, the last one
   * counts. Profiles without a character are left out.
   *
   * @param profiles the profiles; {@code null} counts as none
   * @return an unmodifiable map
   */
  public static Map<String, VnEyeFocusProfile> byKey(Iterable<VnEyeFocusProfile> profiles) {
    Map<String, VnEyeFocusProfile> map = new LinkedHashMap<>();
    if (profiles == null) return Map.of();
    for (VnEyeFocusProfile profile : profiles) {
      if (profile != null && !profile.characterId().isBlank()) {
        map.put(profile.key(), profile);
      }
    }
    return Map.copyOf(map);
  }

  /**
   * Reads one profile.
   *
   * @param prefix start of its keys, such as {@code profile.0.}
   * @return the profile, or {@code null} if it has no character
   */
  private static VnEyeFocusProfile parseProfile(Properties props, String prefix) {
    String character = clean(props.getProperty(prefix + "character"));
    if (character.isBlank()) return null;
    String expression = clean(props.getProperty(prefix + "expression"));
    String sourceAnchor = clean(props.getProperty(prefix + "sourceAnchor"));
    double sourceX = TextValues.parseFiniteDouble(props.getProperty(prefix + "sourceX"), 0.5);
    double sourceY = TextValues.parseFiniteDouble(props.getProperty(prefix + "sourceY"), 0.26);
    double deadZone = TextValues.parseFiniteDouble(props.getProperty(prefix + "deadZone"), 0.12);
    double maxNudge = TextValues.parseFiniteDouble(props.getProperty(prefix + "maxNudge"), 3.0);
    double strength = TextValues.parseFiniteDouble(props.getProperty(prefix + "strength"), 1.0);
    Map<Integer, String> layers = new LinkedHashMap<>();
    for (int keypad = 1; keypad <= 9; keypad++) {
      String layer = clean(props.getProperty(prefix + "layer." + keypad));
      if (!layer.isBlank()) {
        layers.put(keypad, layer);
      }
    }
    return new VnEyeFocusProfile(
        character,
        expression.isBlank() ? "neutral" : expression,
        sourceAnchor,
        sourceX,
        sourceY,
        deadZone,
        maxNudge,
        strength,
        layers);
  }

  /**
   * Reads a properties file from the game's assets.
   *
   * @return the properties, or {@code null} if the file is missing or, with a warning in the log, can't be read
   */
  private static Properties loadAssetProperties(AssetCatalog assets, AssetType type, String path) {
    if (!assets.exists(type, path)) return null;
    Properties props = new Properties();
    try (InputStream in = assets.open(type, path)) {
      props.load(in);
      return props;
    } catch (IOException | IllegalArgumentException e) {
      log.warn("Could not read eye focus profiles: {}", e.toString());
      return null;
    }
  }

  /**
   * Returns one more than the highest number in the keys, or 0 if there are no profiles. This is for files
   * without {@code profile.count}.
   */
  private static int inferCount(Properties props) {
    int max = -1;
    for (String key : props.stringPropertyNames()) {
      if (!key.startsWith("profile.")) continue;
      int start = "profile.".length();
      int dot = key.indexOf('.', start);
      if (dot <= start) continue;
      max = Math.max(max, parseInt(key.substring(start, dot), -1));
    }
    return max + 1;
  }

  /** Trims a text; {@code null} becomes empty. */
  private static String clean(String raw) {
    return raw == null ? "" : raw.trim();
  }

  /** Reads a whole number, or returns the fallback if the text is none. */
  private static int parseInt(String raw, int fallback) {
    try {
      return Integer.parseInt(clean(raw));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }
}
