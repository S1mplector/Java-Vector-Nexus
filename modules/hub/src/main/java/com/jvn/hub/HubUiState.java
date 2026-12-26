package com.jvn.hub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Properties;

/** Reads the Hub's own interface preferences, such as its scale and hidden panels. */
final class HubUiState {
  private HubUiState() {}

  static Path uiStateFile() {
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "hub-ui.properties");
  }

  static boolean loadUiBoolean(String key, boolean fallback) {
    return booleanPreference(loadUiState(), key, fallback);
  }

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
