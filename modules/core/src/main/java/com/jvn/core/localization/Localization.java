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
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Translates the texts of a game into the language of the player. The translations come from a
 * {@code .properties} file for each language; {@link #init} loads one, and it applies to the whole program.
 *
 * <p>Texts are looked up in two ways: by a key that the author chose, written {@code i18n:key} in game files,
 * or by a key made from the original text (see {@link #sourceKey}), which needs no changes to the game files.
 *
 * <p>A key that is missing in the file of the language is looked up in the other files, down to the English texts that
 * the engine brings along. A text looked up by its original stays as it is if the file of the language doesn't translate
 * it, because the original isn't always English.
 *
 * @see TranslationExtractor
 */
public final class Localization {
  private static final Logger log = LoggerFactory.getLogger(Localization.class);

  /** Folders that are searched for the files, best one first. */
  private static final String[] BASES = new String[] {
      "config/locales/",
      "game/strings/",
      "strings/"
  };

  /** Keys made by {@link #sourceKey}, in contrast to those chosen by an author. */
  private static final Pattern SOURCE_KEY = Pattern.compile("source\\.[0-9a-f]+");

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
   * {@code <locale>.properties} and then for {@code en.properties}, each in the default {@link AssetCatalog} first and
   * then in the class path. The first file counts. Later ones only add keys that it doesn't have, so a project can
   * replace a few of the engine's texts without repeating all of them. A file that can't be read is left out, after a
   * warning in the log.
   *
   * <p>Translations of original texts are only taken from the first file. Entries without a translation are ignored
   * there, as {@link TranslationCatalogWriter} can create them for translators to fill in. An empty text under a key that
   * an author chose is kept, because it hides the text.
   *
   * @param locale language code; blank means {@code en}
   * @param loader gives the class path with the engine's own texts; may be {@code null}
   */
  public static void init(String locale, ClassLoader loader) {
    if (locale == null || locale.isBlank()) locale = "en";
    currentLocale = locale;
    AssetCatalog assets = new AssetCatalog();
    Properties texts = new Properties();
    boolean first = true;
    for (String path : candidateLocalePaths(locale)) {
      for (Opener source : new Opener[] {() -> open(assets, path), () -> open(loader, path)}) {
        Properties file = read(path, source);
        if (file == null) continue;
        addMissing(texts, file, first);
        first = false;
      }
    }
    props = texts;
  }

  /** Opens a file, or returns {@code null} if it doesn't exist. */
  @FunctionalInterface
  private interface Opener {
    InputStream open() throws IOException;
  }

  /** Reads a whole file, or returns {@code null} if it doesn't exist or is damaged. */
  private static Properties read(String path, Opener source) {
    try (InputStream in = source.open()) {
      if (in == null) return null;
      Properties file = new Properties();
      file.load(new InputStreamReader(in, StandardCharsets.UTF_8));
      return file;
    } catch (IOException | IllegalArgumentException e) {
      // Properties reports an invalid Unicode escape with an IllegalArgumentException.
      log.warn("Language file {} can't be read and is left out: {}", path, e.toString());
      return null;
    }
  }

  /**
   * Adds the keys of a file that no earlier file had.
   *
   * @param withSourceTexts whether to add translations of original texts as well; those without text are left out
   */
  private static void addMissing(Properties texts, Properties file, boolean withSourceTexts) {
    for (String key : file.stringPropertyNames()) {
      String text = file.getProperty(key);
      if (SOURCE_KEY.matcher(key).matches() && (!withSourceTexts || text.isBlank())) continue;
      texts.putIfAbsent(key, text);
    }
  }

  /** Returns the requested language code, even if there was no file for it. */
  public static String locale() { return currentLocale; }

  /**
   * Returns the text for a key in the player's language, or else in English.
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
   * @return the translation, the same text if there is none or its entry was left empty, or an empty text for
   *     {@code null}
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
   * Opens a file through the asset catalog, as a script, config file or other file.
   *
   * @return the open file, or {@code null} if it isn't found
   */
  private static InputStream open(AssetCatalog assets, String path) {
    for (AssetType type : new AssetType[] {AssetType.SCRIPT, AssetType.CONFIG, AssetType.OTHER}) {
      try {
        if (assets.exists(type, path)) return assets.open(type, path);
      } catch (Exception ignored) {
        // reason: AssetCatalog.exists/open may throw on unknown asset types; the other types and files follow
      }
    }
    return null;
  }

  /** Opens a file from the class path, or returns {@code null} if it isn't found or there is no loader. */
  private static InputStream open(ClassLoader loader, String path) {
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
