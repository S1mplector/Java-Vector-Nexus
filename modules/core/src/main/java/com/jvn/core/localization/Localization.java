package com.jvn.core.localization;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Translates the texts of a game into the language of the player. The translations come from a
 * {@code .properties} file for each language; {@link #init} loads one, and it applies to the whole program.
 *
 * <p>Texts are looked up in two ways: by a key that the author chose, written {@code i18n:key} in game files,
 * or by a key made from the original text (see {@link #sourceKey}), which needs no changes to the game files.
 *
 * <p>English is used only if there is no file for the language. A text that is missing in an existing file
 * isn't looked up in the English one.
 *
 * @see TranslationExtractor
 */
public final class Localization {

  /** Folders that are searched for the files, best one first. */
  private static final String[] BASES = new String[] {
      "config/locales/",
      "game/strings/",
      "strings/"
  };

  /** Currently loaded string properties. */
  private static Properties props = new Properties();

  /** The requested language, even if its file wasn't found. */
  private static String currentLocale = "en";

  /** Number of keys kept in {@link #SOURCE_KEYS}. */
  private static final int MAX_CACHED_KEYS = 512;
  /** Texts longer than this many characters aren't kept in {@link #SOURCE_KEYS}. */
  private static final int MAX_CACHED_KEY_LENGTH = 4096;

  /** Keys of recently used source texts. Synchronize on the map to use it. */
  private static final Map<String, String> SOURCE_KEYS = new LinkedHashMap<>(16, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
      return size() > MAX_CACHED_KEYS;
    }
  };

  /** Non-instantiable utility class. */
  private Localization() {}

  /**
   * Loads the translations of a language and replaces the previous ones.
   *
   * <p>The folders {@code config/locales/}, {@code game/strings/} and {@code strings/} are searched for
   * {@code <locale>.properties} and then for {@code en.properties}. The first file that can be read is used.
   * Without any, texts stay as they are.
   *
   * @param locale language code; blank means {@code en}
   * @param loader used for files that the default {@link AssetCatalog} doesn't have; may be {@code null}
   */
  public static void init(String locale, ClassLoader loader) {
    if (locale == null || locale.isBlank()) locale = "en";
    currentLocale = locale;
    props = new Properties();
    AssetCatalog assets = new AssetCatalog();
    for (String path : candidateLocalePaths(locale)) {
      try (InputStream in = open(loader, assets, path)) {
        if (in != null) {
          props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
          return;
        }
      } catch (IOException ignored) {
        // reason: trying next candidate (locale fallback); caller handles missing table gracefully
      }
    }
  }

  /** Returns the requested language code, even if there was no file for it. */
  public static String locale() { return currentLocale; }

  /**
   * Returns the translation for a key.
   *
   * @return the text, the key itself if there is none, or an empty text for {@code null}
   */
  public static String t(String key) {
    if (key == null) return "";
    return props.getProperty(key, key);
  }

  /**
   * Translates a text of the game itself, such as a line of dialogue. The game files don't have to mark it in
   * any way.
   *
   * @param sourceText the text as it is in the game files
   * @return the translation, the same text if there is none, or an empty text for {@code null}. An entry that
   *     was left empty in the file gives an empty text.
   */
  public static String tSource(String sourceText) {
    if (sourceText == null) return "";
    String key = sourceKey(sourceText);
    return props.getProperty(key, sourceText);
  }

  /**
   * Translates a text from a game file, which is either {@code i18n:} followed by a key or the original text.
   *
   * @return the translation, or an empty text for {@code null}. Without one, it is the key or the original
   *     text.
   */
  public static String translateText(String raw) {
    if (raw == null) return "";
    String value = raw.trim();
    if (value.startsWith("i18n:")) {
      String key = value.substring("i18n:".length()).trim();
      if (!key.isEmpty()) return t(key);
    }
    return tSource(raw);
  }

  /**
   * Returns the key under which the translation of a text is stored. It depends only on the text, without
   * spaces around it and with uniform line ends. The keys of recent texts are kept, because renderers look up
   * the visible texts on every frame. Safe to call from any thread.
   */
  public static String sourceKey(String sourceText) {
    if (sourceText == null || sourceText.length() > MAX_CACHED_KEY_LENGTH) return createSourceKey(sourceText);
    synchronized (SOURCE_KEYS) {
      return SOURCE_KEYS.computeIfAbsent(sourceText, Localization::createSourceKey);
    }
  }

  /** Calculates the key of a text: {@code source.} followed by 12 hexadecimal digits. */
  private static String createSourceKey(String sourceText) {
    return "source." + shortSha1(normalizeSourceText(sourceText));
  }

  /**
   * Opens a file through the asset catalog, as a script, config file or other file, or else from the class
   * path.
   *
   * @return the open file, or {@code null} if it isn't found
   */
  private static InputStream open(ClassLoader loader, AssetCatalog assets, String path) throws IOException {
    if (path == null || path.isBlank()) return null;
    if (assets != null) {
      for (AssetType type : new AssetType[] {AssetType.SCRIPT, AssetType.CONFIG, AssetType.OTHER}) {
        try {
          if (assets.exists(type, path)) {
            return assets.open(type, path);
          }
        } catch (Exception ignored) {
          // reason: AssetCatalog.exists/open may throw on unknown asset types; classpath fallback follows
        }
      }
    }
    return loader == null ? null : loader.getResourceAsStream(path);
  }

  /** Returns the paths to try for a language, followed by those for English. */
  private static String[] candidateLocalePaths(String locale) {
    String resolved = (locale == null || locale.isBlank()) ? "en" : locale.trim();
    java.util.LinkedHashSet<String> paths = new java.util.LinkedHashSet<>();
    for (String base : BASES) {
      paths.add(base + resolved + ".properties");
    }
    if (!"en".equalsIgnoreCase(resolved)) {
      for (String base : BASES) {
        paths.add(base + "en.properties");
      }
    }
    return paths.toArray(String[]::new);
  }

  /** Makes texts equal that differ only in their line ends or the spaces around them. */
  private static String normalizeSourceText(String sourceText) {
    if (sourceText == null) return "";
    return sourceText.replace("\r\n", "\n").replace('\r', '\n').trim();
  }

  /** Returns the first 6 bytes of the SHA-1 hash as hexadecimal digits. */
  private static String shortSha1(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-1");
      byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash, 0, 6);
    } catch (NoSuchAlgorithmException ex) {
      return Integer.toHexString(value.hashCode());
    }
  }
}
