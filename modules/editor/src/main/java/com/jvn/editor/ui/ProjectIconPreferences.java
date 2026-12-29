package com.jvn.editor.ui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Reads the settings for icons in the project tree. Engine Hub writes them, and the editor reads them once. */
final class ProjectIconPreferences {
  private static final int MIN_ICON_SIZE = 12;
  private static final int MAX_ICON_SIZE = 28;

  /** Where icons come from: the theme of the desktop, a theme chosen by the user, or the editor itself. */
  enum Source {
    DESKTOP,
    THEME,
    BUNDLED;

    /** Returns the source for a text from the file, in any case. Unknown texts mean {@code DESKTOP}. */
    static Source parse(String value) {
      if (value == null || value.isBlank()) return DESKTOP;
      return switch (value.trim().toLowerCase(Locale.ROOT)) {
        case "theme", "installed", "custom" -> THEME;
        case "jvn-defaults", "default", "defaults", "bundled", "material", "svg", "jvn" -> BUNDLED;
        default -> DESKTOP;
      };
    }
  }

  /**
   * The settings.
   *
   * @param source where icons come from
   * @param theme name of the chosen theme, or an empty text
   * @param size width and height in pixels, limited to 12 through 28
   * @param folderVariants whether folders may have different icons
   * @param fileTypeVariants whether files may have different icons
   * @param inheritTheme whether missing icons are taken from other themes
   * @param bundledFallback whether missing icons are taken from the editor
   * @param smoothScaling whether icons are smoothed when their size is changed
   */
  record Options(
      Source source,
      String theme,
      int size,
      boolean folderVariants,
      boolean fileTypeVariants,
      boolean inheritTheme,
      boolean bundledFallback,
      boolean smoothScaling) {

    Options {
      source = source == null ? Source.DESKTOP : source;
      theme = theme == null ? "" : theme.trim();
      size = Math.max(MIN_ICON_SIZE, Math.min(MAX_ICON_SIZE, size));
    }

    /** Returns the settings that apply without a file. */
    static Options defaults() {
      return new Options(Source.DESKTOP, "", 18, true, true, true, true, true);
    }
  }

  private ProjectIconPreferences() {}

  /** Returns the file with the settings in the user's folder. */
  static Path defaultFile() {
    return Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "project-icons.properties");
  }

  /** Reads the settings from the usual file. */
  static Options load() {
    return load(defaultFile());
  }

  /**
   * Reads the settings from a file. Missing or invalid values get their defaults, and a file that can't be read
   * counts as missing.
   */
  static Options load(Path file) {
    Options defaults = Options.defaults();
    if (file == null || !Files.isRegularFile(file)) return defaults;
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(file)) {
      properties.load(input);
      return new Options(
          Source.parse(properties.getProperty("icons.source")),
          properties.getProperty("icons.theme", ""),
          parseSize(properties.getProperty("icons.size"), defaults.size()),
          readBoolean(properties, "icons.folderVariants", defaults.folderVariants()),
          readBoolean(properties, "icons.fileTypeVariants", defaults.fileTypeVariants()),
          readBoolean(properties, "icons.inheritTheme", defaults.inheritTheme()),
          readBoolean(properties, "icons.bundledFallback", defaults.bundledFallback()),
          readBoolean(properties, "icons.smoothScaling", defaults.smoothScaling()));
    } catch (IOException | IllegalArgumentException ignored) {
      return defaults;
    }
  }

  /** Returns a size within the limits, or the fallback if the text isn't a whole number. */
  private static int parseSize(String value, int fallback) {
    try {
      return Math.max(MIN_ICON_SIZE, Math.min(MAX_ICON_SIZE, Integer.parseInt(value)));
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  /** Returns a value for yes or no, or the fallback if it is missing or unknown. */
  private static boolean readBoolean(Properties properties, String key, boolean fallback) {
    String value = properties.getProperty(key);
    if (value == null || value.isBlank()) return fallback;
    return switch (value.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "on", "enabled" -> true;
      case "false", "0", "no", "off", "disabled" -> false;
      default -> fallback;
    };
  }
}
