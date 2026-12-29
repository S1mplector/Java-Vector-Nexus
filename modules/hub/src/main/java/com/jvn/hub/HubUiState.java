package com.jvn.hub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Properties;

/**
 * Reads the Hub's own interface preferences, such as its scale and hidden panels.
 *
 * <p>They are in {@code ~/.jvn/hub-ui.properties}, apart from the settings of the editor and the engine. This
 * class only reads; {@link JvnHub} writes the file. A file that is missing or damaged counts as empty, so the
 * Hub always starts, with defaults if necessary. Nothing is cached: each call of {@link #loadUiBoolean} reads
 * the file again.
 */
final class HubUiState {
  private HubUiState() {}

  /** Returns the preferences file in the user's home folder. */
  static Path uiStateFile() {
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "hub-ui.properties");
  }

  /** Reads one setting from the file. */
  static boolean loadUiBoolean(String key, boolean fallback) {
    return booleanPreference(loadUiState(), key, fallback);
  }

  /** Reads a yes or no in several spellings. Returns the fallback for anything else. */
  static boolean booleanPreference(Properties properties, String key, boolean fallback) {
    if (properties == null || key == null || key.isBlank()) return fallback;
    String value = properties.getProperty(key);
    if (value == null || value.isBlank()) return fallback;
    return switch (value.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "on", "enabled" -> true;
      case "false", "0", "no", "off", "disabled" -> false;
      default -> fallback;
    };
  }

  /** Reads all settings. The result is empty if the file is missing or can't be read. */
  static Properties loadUiState() {
    Properties properties = new Properties();
    Path file = uiStateFile();
    if (!Files.isRegularFile(file)) return properties;
    try (InputStream input = Files.newInputStream(file)) {
      properties.load(input);
    } catch (IOException | IllegalArgumentException ignored) {
      // Invalid or unreadable preferences fall back to defaults without blocking Hub startup.
    }
    return properties;
  }
}
