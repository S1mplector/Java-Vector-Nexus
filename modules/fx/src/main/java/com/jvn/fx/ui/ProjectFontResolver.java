package com.jvn.fx.ui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Finds the fonts that a project uses, whether they are installed or files in the project.
 *
 * <p>A project writes either the name of a font or the path of a font file; a text that ends in {@code .ttf},
 * {@code .otf} or {@code .ttc} counts as a path. Loaded fonts are kept for the whole life of the program, or
 * until {@link #clearCache()}. A font file that changes is noticed by its time and size and loaded again. The
 * class can be used from several threads.
 */
public final class ProjectFontResolver {
  private static final Map<FontKey, Font> FONT_CACHE = new ConcurrentHashMap<>();

  private ProjectFontResolver() {}

  /**
   * Returns a font.
   *
   * @param projectRoot folder in which font files are searched, or {@code null}
   * @param fontSpec name of a font family or path of a font file
   * @param weight weight of the font
   * @param size size in points; 12 if it isn't positive and finite
   * @param fallbackFamily font to use if the wanted one can't be loaded; blank means {@code SansSerif}
   */
  public static Font resolve(File projectRoot, String fontSpec, FontWeight weight, double size, String fallbackFamily) {
    String normalizedFallback = normalizeFamily(fallbackFamily, "SansSerif");
    double resolvedSize = Double.isFinite(size) && size > 0.0 ? size : 12.0;
    String normalizedSpec = fontSpec == null ? "" : fontSpec.trim();
    File fontFile = resolveFontFile(projectRoot, normalizedSpec);
    FontKey key = createKey(fontFile, normalizedSpec, weight, resolvedSize, normalizedFallback);
    return FONT_CACHE.computeIfAbsent(
        key,
        ignored -> loadFont(fontFile, normalizedSpec, weight, resolvedSize, normalizedFallback)
    );
  }

  /** Drops all fonts, so that changed files are read again. */
  public static void clearCache() {
    FONT_CACHE.clear();
  }

  /**
   * Loads the font from its file. Without a file, or if it can't be read, a font with that name is looked up in
   * the system. JavaFX replaces unknown names with its default font.
   */
  private static Font loadFont(File fontFile, String normalizedSpec, FontWeight weight, double size, String fallbackFamily) {
    if (fontFile != null && fontFile.isFile()) {
      try (InputStream input = Files.newInputStream(fontFile.toPath())) {
        Font loaded = Font.loadFont(input, size);
        if (loaded != null) return loaded;
      } catch (IOException | RuntimeException ignored) {
        // Fall through to the configured system font when the project font cannot be read.
      }
    }
    return createSystemFont(normalizeFamily(normalizedSpec, fallbackFamily), weight, size);
  }

  /** Returns a font that is installed in the system. */
  private static Font createSystemFont(String family, FontWeight weight, double size) {
    return weight == null ? Font.font(family, size) : Font.font(family, weight, size);
  }

  /**
   * Returns the key under which a font is kept. For files it contains the time of change and the size, so a
   * changed file gets a new key.
   */
  private static FontKey createKey(
      File fontFile,
      String fontSpec,
      FontWeight weight,
      double size,
      String fallbackFamily
  ) {
    String normalizedWeight = weight == null ? "" : weight.name();
    if (fontFile != null && fontFile.isFile()) {
      return new FontKey(
          "file",
          normalizeFilePath(fontFile),
          normalizedWeight,
          size,
          fontFile.lastModified(),
          fontFile.length(),
          fallbackFamily
      );
    }
    return new FontKey(
        "system",
        normalizeFamily(fontSpec, fallbackFamily),
        normalizedWeight,
        size,
        0L,
        0L,
        ""
    );
  }

  /** Returns the trimmed name, or the fallback if it is blank. */
  private static String normalizeFamily(String family, String fallback) {
    if (family == null || family.isBlank()) return fallback;
    return family.trim();
  }

  /**
   * Returns the font file, or {@code null} if the text is the name of a font. The file doesn't have to exist. A
   * relative path starts at the project folder.
   */
  private static File resolveFontFile(File projectRoot, String fontSpec) {
    String normalized = fontSpec.trim();
    if (!looksLikeFontPath(normalized)) return null;
    File file = new File(normalized);
    File resolved = file.isAbsolute() ? file : (projectRoot != null ? new File(projectRoot, normalized) : file);
    return resolved.getAbsoluteFile();
  }

  /** Returns whether the text ends like the name of a font file. */
  private static boolean looksLikeFontPath(String fontSpec) {
    String lower = fontSpec.toLowerCase(Locale.ROOT);
    return lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".ttc");
  }

  /** Returns the complete path in a form that is the same for all spellings of it. */
  private static String normalizeFilePath(File file) {
    return file == null ? "" : file.toPath().toAbsolutePath().normalize().toString();
  }

  /**
   * What makes two fonts the same.
   *
   * @param sourceType {@code file} or {@code system}
   * @param sourceValue path of the file or name of the font
   * @param weight name of the weight, or empty for none
   * @param size size in points
   * @param lastModified time of the file's last change, or 0
   * @param length size of the file, or 0
   * @param fallbackFamily font that replaces an unreadable file, or empty
   */
  private record FontKey(
      String sourceType,
      String sourceValue,
      String weight,
      double size,
      long lastModified,
      long length,
      String fallbackFamily
  ) {
  }
}
