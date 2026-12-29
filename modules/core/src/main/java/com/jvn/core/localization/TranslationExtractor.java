package com.jvn.core.localization;

import com.jvn.core.text.TextValues;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Collects the texts of a project that a player sees: dialogue, choices and names in story scripts, and labels
 * and titles in the config files of the user interface. {@link TranslationCatalogWriter} writes them to a file
 * for translators.
 *
 * <p>The scripts are read line by line without the real parser, so texts in unusual places may be missed.
 */
public final class TranslationExtractor {
  /** A line that declares a character, with the displayed name. */
  private static final Pattern CHARACTER = Pattern.compile(
      "^@character\\s+\\S+\\s+\"([^\"]*)\"(?:\\s+.+)?$",
      Pattern.CASE_INSENSITIVE);
  /** A line of dialogue written as {@code Name: text}. */
  private static final Pattern DIALOGUE_COLON = Pattern.compile("^([^:#@\\[][^:]{0,96}):\\s*(.+)$");
  /** A line of dialogue written as {@code name "text"}. */
  private static final Pattern DIALOGUE_QUOTED = Pattern.compile("^(\\S+)\\s+\"((?:[^\"\\\\]|\\\\.)*)\"\\s*$");
  /** A choice with a condition at its end. */
  private static final Pattern CHOICE_CONDITION = Pattern.compile("^(.*)\\[if\\s+.+]\\s*$", Pattern.CASE_INSENSITIVE);
  /** A line that consists of a command in brackets. */
  private static final Pattern COMMAND = Pattern.compile("^\\[(\\S+)(?:\\s+(.+))?]$");
  /** Blocks whose contents aren't story text. */
  private static final Set<String> SCRIPT_BLOCK_STARTS = Set.of("java", "timeline");
  private static final Set<String> SCRIPT_BLOCK_ENDS = Set.of("/java", "/timeline");

  private TranslationExtractor() {
  }

  /**
   * Collects the texts of all story scripts and user interface config files of a project. Equal texts are
   * combined into one entry.
   *
   * @param projectRoot the project folder; {@code null} means the working directory
   * @return the texts, in alphabetical order of the place where each was found first
   * @throws IOException if a file can't be read
   */
  public static List<TranslationEntry> extract(Path projectRoot) throws IOException {
    Path root = projectRoot == null ? Path.of(".").toAbsolutePath().normalize() : projectRoot.toAbsolutePath().normalize();
    Map<String, MutableEntry> entries = new LinkedHashMap<>();
    for (Path file : discoverFiles(root)) {
      String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
      if (name.endsWith(".vns")) {
        extractVns(root, file, entries);
      } else if (isUiConfigFile(name)) {
        extractProperties(root, file, entries);
      }
    }
    return entries.values().stream()
        .map(MutableEntry::freeze)
        .sorted(Comparator.comparing(e -> e.occurrences().isEmpty() ? "" : e.occurrences().get(0)))
        .toList();
  }

  /** Returns the files to read, up to 12 folders deep and sorted by path. Links to other folders are followed. */
  private static List<Path> discoverFiles(Path root) throws IOException {
    if (!Files.exists(root)) return List.of();
    try (Stream<Path> stream = Files.walk(root, 12, FileVisitOption.FOLLOW_LINKS)) {
      return stream
          .filter(Files::isRegularFile)
          .filter(path -> !isIgnored(root, path))
          .filter(path -> {
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.endsWith(".vns") || isUiConfigFile(name);
          })
          .sorted()
          .toList();
    }
  }

  /**
   * Returns whether a file belongs to version control, build output or an IDE, or its place can't be
   * determined.
   */
  private static boolean isIgnored(Path root, Path path) {
    Path rel;
    try {
      rel = root.relativize(path.toAbsolutePath().normalize());
    } catch (Exception ex) {
      return true;
    }
    for (Path part : rel) {
      String token = part.toString();
      if (token.equals(".git") || token.equals(".gradle") || token.equals(".idea") || token.equals("build")) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether a file is a config file of the user interface. All {@code .properties} files count.
   *
   * @param name file name in lower case
   */
  private static boolean isUiConfigFile(String name) {
    return name.endsWith(".menu")
        || name.endsWith(".layout")
        || name.endsWith(".buttonlayout")
        || name.endsWith(".style")
        || name.endsWith(".screen")
        || name.endsWith(".properties")
        || "dialogue.layout".equals(name)
        || "menu.registry".equals(name);
  }

  /** Collects the texts of a script. Comments and the contents of Java and timeline blocks are skipped. */
  private static void extractVns(Path root, Path file, Map<String, MutableEntry> entries) throws IOException {
    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    String rel = slash(root.relativize(file));
    boolean inSkippedBlock = false;
    for (int i = 0; i < lines.size(); i++) {
      String raw = lines.get(i);
      String trimmed = raw == null ? "" : raw.trim();
      if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) continue;

      Matcher command = COMMAND.matcher(trimmed);
      if (command.matches()) {
        String name = command.group(1).toLowerCase(Locale.ROOT);
        if (SCRIPT_BLOCK_STARTS.contains(name)) {
          inSkippedBlock = true;
          continue;
        }
        if (SCRIPT_BLOCK_ENDS.contains(name)) {
          inSkippedBlock = false;
          continue;
        }
        if (!inSkippedBlock) {
          extractVnsCommand(root, file, rel, i + 1, name, command.group(2), entries);
        }
        continue;
      }
      if (inSkippedBlock) continue;

      Matcher character = CHARACTER.matcher(trimmed);
      if (character.matches()) {
        add(entries, "character", character.group(1), rel + ":" + (i + 1) + " character");
        continue;
      }

      Matcher quoted = DIALOGUE_QUOTED.matcher(trimmed);
      if (quoted.matches()) {
        add(entries, "dialogue", TextValues.unescapeQuoted(quoted.group(2)), rel + ":" + (i + 1) + " dialogue speaker=" + quoted.group(1));
        continue;
      }

      Matcher dialogue = DIALOGUE_COLON.matcher(trimmed);
      if (dialogue.matches()) {
        String speaker = dialogue.group(1).trim();
        String text = dialogue.group(2).trim();
        if (!speaker.isEmpty() && !text.isEmpty()) {
          add(entries, "dialogue", stripInlineComment(text), rel + ":" + (i + 1) + " dialogue speaker=" + speaker);
        }
        continue;
      }

      if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
        String text = parseChoiceText(trimmed.substring(2));
        add(entries, "choice", text, rel + ":" + (i + 1) + " choice");
      }
    }
  }

  /**
   * Collects the texts in a command: choices, the text of a HUD message, and the titles and texts of a screen.
   * Other commands have none.
   *
   * @param rel path of the script within the project
   * @param line line number, counted from 1
   * @param commandName name of the command in lower case
   * @param payload what follows the name; may be {@code null}
   */
  private static void extractVnsCommand(
      Path root,
      Path file,
      String rel,
      int line,
      String commandName,
      String payload,
      Map<String, MutableEntry> entries
  ) {
    if (payload == null || payload.isBlank()) return;
    switch (commandName) {
      case "choice", "choices", "menu" -> {
        for (String part : payload.split("\\|")) {
          add(entries, "choice", parseChoiceText(part), rel + ":" + line + " choice");
        }
      }
      case "hud" -> add(entries, "hud", payload.trim(), rel + ":" + line + " hud");
      case "screen" -> extractScreenCommandOptions(entries, payload, rel + ":" + line);
      default -> {
      }
    }
  }

  /**
   * Collects the options of a screen command that hold a text. The options are split at spaces, so only the
   * first word of a longer text is found.
   */
  private static void extractScreenCommandOptions(Map<String, MutableEntry> entries, String payload, String occurrencePrefix) {
    for (String token : payload.split("\\s+")) {
      int eq = token.indexOf('=');
      if (eq <= 0 || eq >= token.length() - 1) continue;
      String key = token.substring(0, eq).toLowerCase(Locale.ROOT);
      String value = unquote(token.substring(eq + 1));
      if (key.equals("title") || key.equals("text") || key.equals("body") || key.equals("label")) {
        add(entries, "screen", value, occurrencePrefix + " screen." + key);
      }
    }
  }

  /** Collects the texts of a config file. Its keys decide what counts as a text. */
  private static void extractProperties(Path root, Path file, Map<String, MutableEntry> entries) throws IOException {
    Properties props = new Properties();
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      props.load(reader);
    }
    Map<String, Integer> lines = propertyLineNumbers(file);
    String rel = slash(root.relativize(file));
    for (String key : props.stringPropertyNames().stream().sorted().toList()) {
      if (!isTextProperty(key)) continue;
      String value = props.getProperty(key);
      if (!looksTranslatable(value)) continue;
      int line = lines.getOrDefault(key, 0);
      add(entries, propertyKind(key), value, rel + (line > 0 ? ":" + line : "") + " property " + key);
    }
  }

  /**
   * Finds the line on which each key of a config file is, counted from 1. Of a repeated key, the first line
   * counts.
   */
  private static Map<String, Integer> propertyLineNumbers(Path file) throws IOException {
    Map<String, Integer> out = new LinkedHashMap<>();
    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i).trim();
      if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) continue;
      int sep = separatorIndex(line);
      if (sep <= 0) continue;
      String key = line.substring(0, sep).trim();
      if (!key.isEmpty()) out.putIfAbsent(unescapeKey(key), i + 1);
    }
    return out;
  }

  /**
   * Returns the index of the character that ends the key of a line, or -1 if there is none. Characters after a
   * backslash don't count.
   */
  private static int separatorIndex(String line) {
    boolean escaped = false;
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (escaped) {
        escaped = false;
        continue;
      }
      if (c == '\\') {
        escaped = true;
        continue;
      }
      if (c == '=' || c == ':') return i;
      if (Character.isWhitespace(c)) return i;
    }
    return -1;
  }

  /** Returns the visible part of a choice, without its condition, target and comment. */
  private static String parseChoiceText(String raw) {
    if (raw == null) return "";
    String text = raw.trim();
    Matcher cond = CHOICE_CONDITION.matcher(text);
    if (cond.matches()) text = cond.group(1).trim();
    int arrow = text.indexOf("->");
    if (arrow >= 0) text = text.substring(0, arrow).trim();
    return stripInlineComment(text);
  }

  /** Removes a comment that starts with a space and {@code #}. */
  private static String stripInlineComment(String value) {
    if (value == null) return "";
    String text = value.trim();
    int hash = text.indexOf(" #");
    if (hash >= 0) text = text.substring(0, hash).trim();
    return text;
  }

  /** Adds a text, or another place to a text that is already known. Values that aren't text are ignored. */
  private static void add(Map<String, MutableEntry> entries, String kind, String sourceText, String occurrence) {
    if (!looksTranslatable(sourceText)) return;
    String text = sourceText.trim();
    String key = Localization.sourceKey(text);
    MutableEntry entry = entries.computeIfAbsent(key, ignored -> new MutableEntry(key, text, kind));
    entry.occurrences.add(occurrence);
  }

  /**
   * Returns whether a config key names a text, judged by how it ends. Keys of colors, fonts, files and the like
   * never do.
   */
  private static boolean isTextProperty(String key) {
    if (key == null || key.isBlank()) return false;
    String lower = key.toLowerCase(Locale.ROOT);
    if (lower.contains("color")
        || lower.contains("font")
        || lower.contains("asset")
        || lower.contains("path")
        || lower.endsWith(".action")
        || lower.endsWith(".target")
        || lower.endsWith(".style")
        || lower.endsWith(".enabled")) {
      return false;
    }
    return lower.endsWith("label")
        || lower.endsWith("title")
        || lower.endsWith("titletext")
        || lower.endsWith("subtitletext")
        || lower.endsWith("hint")
        || lower.endsWith("hintstext")
        || lower.endsWith("text")
        || lower.endsWith("body")
        || lower.endsWith("tooltip")
        || lower.endsWith("placeholder");
  }

  /** Returns what a config text is used for, judged by its key. */
  private static String propertyKind(String key) {
    String lower = key.toLowerCase(Locale.ROOT);
    if (lower.contains("label")) return "label";
    if (lower.contains("hint")) return "hint";
    if (lower.contains("title")) return "title";
    return "ui";
  }

  /**
   * Returns whether a value looks like text for players. Numbers, colors, switches, file names and references
   * to a translation key don't.
   */
  private static boolean looksTranslatable(String value) {
    if (value == null) return false;
    String text = value.trim();
    if (text.isEmpty()) return false;
    if (text.startsWith("i18n:")) return false;
    String lower = text.toLowerCase(Locale.ROOT);
    if (lower.equals("true") || lower.equals("false") || lower.equals("on") || lower.equals("off")) return false;
    if (text.matches("[-+]?\\d+(?:\\.\\d+)?")) return false;
    if (text.matches("#?[0-9a-fA-F]{6,8}")) return false;
    if (lower.matches(".*\\.(png|jpg|jpeg|webp|gif|ogg|mp3|wav|flac|vns|jes|json|xml|properties)$")) return false;
    return text.codePoints().anyMatch(cp -> Character.isLetter(cp) || Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN);
  }

  /** Removes matching quotes around a value and resolves the escapes inside. */
  private static String unquote(String value) {
    if (value == null) return "";
    String text = value.trim();
    if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\"")) || (text.startsWith("'") && text.endsWith("'")))) {
      return TextValues.unescapeQuoted(text.substring(1, text.length() - 1));
    }
    return text;
  }

  /** Resolves the escapes that a config key can contain. */
  private static String unescapeKey(String key) {
    return key.replace("\\:", ":").replace("\\=", "=").replace("\\ ", " ").replace("\\\\", "\\");
  }

  /** Returns a path with slashes. {@code null} gives an empty text. */
  private static String slash(Path path) {
    return path == null ? "" : path.toString().replace('\\', '/');
  }

  /** An entry whose places are still being collected. */
  private static final class MutableEntry {
    final String key;
    final String sourceText;
    final String kind;
    final Set<String> occurrences = new LinkedHashSet<>();

    /** Creates an entry without any places. */
    MutableEntry(String key, String sourceText, String kind) {
      this.key = key;
      this.sourceText = sourceText;
      this.kind = kind;
    }

    /** Returns the finished entry. */
    TranslationEntry freeze() {
      return new TranslationEntry(key, sourceText, kind, new ArrayList<>(occurrences));
    }
  }
}
