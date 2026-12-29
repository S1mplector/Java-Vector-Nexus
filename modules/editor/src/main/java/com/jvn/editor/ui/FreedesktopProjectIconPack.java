package com.jvn.editor.ui;

import com.jvn.core.text.TextValues;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javafx.geometry.Pos;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Finds icons for files and folders in the icon theme of a Linux desktop. {@link ProjectFileIcons} asks it
 * first and uses the editor's own icons if there is no fitting one. Only PNG files are used, because JavaFX
 * can't read SVG files as images.
 *
 * <p>Settings and theme are read when the class is used for the first time, so a change has an effect after a
 * restart. Files and images that were found are kept until the editor is closed.
 */
final class FreedesktopProjectIconPack {
  /** A part of a path that gives the size of the icons in it, such as {@code 48x48} or {@code 24@2x}. */
  private static final Pattern SIZE_COMPONENT = Pattern.compile("^(\\d+)(?:x\\d+)?(?:@\\d+)?$");
  /** Files of each theme folder by their name without ending. */
  private static final Map<Path, Map<String, List<Path>>> THEME_INDEXES = new ConcurrentHashMap<>();
  private static final Map<IconRequest, Optional<Path>> PATH_CACHE = new ConcurrentHashMap<>();
  private static final Map<ImageRequest, Image> IMAGE_CACHE = new ConcurrentHashMap<>();
  private static final ProjectIconPreferences.Options OPTIONS = ProjectIconPreferences.load();
  private static final List<Path> ICON_ROOTS = iconRoots();
  private static final String ACTIVE_THEME = configuredTheme();
  /** Folders of the theme and those from which it takes missing icons, in the order in which they are searched. */
  private static final List<Path> ACTIVE_THEME_CHAIN = themeChain(
      ICON_ROOTS,
      ACTIVE_THEME,
      OPTIONS.inheritTheme());

  private FreedesktopProjectIconPack() {}

  /**
   * Returns an icon of the theme.
   *
   * @param semanticNames names of the icon in the order of preference
   * @param requestedSize width and height in pixels, at least 12. With 0 or less, the size from the settings is
   *     used.
   * @return the icon, or nothing on other systems, if the settings forbid it, or if there is none
   */
  static Optional<Region> icon(List<String> semanticNames, double requestedSize) {
    if (!useSystemIcons() || semanticNames == null || semanticNames.isEmpty()) return Optional.empty();
    int size = Math.max(12, (int) Math.round(requestedSize > 0 ? requestedSize : OPTIONS.size()));
    IconRequest request = new IconRequest(List.copyOf(semanticNames), size);
    Optional<Path> path = PATH_CACHE.computeIfAbsent(
        request,
        key -> resolveIconPathInThemes(ACTIVE_THEME_CHAIN, key.names(), key.size()));
    if (path.isEmpty()) return Optional.empty();

    ImageRequest imageRequest = new ImageRequest(path.get(), size);
    Image image = IMAGE_CACHE.computeIfAbsent(imageRequest, key -> new Image(
        key.path().toUri().toString(),
        key.size(),
        key.size(),
        true,
        true,
        false));
    if (image.isError()) return Optional.empty();

    ImageView view = new ImageView(image);
    view.setFitWidth(size);
    view.setFitHeight(size);
    view.setPreserveRatio(true);
    view.setSmooth(OPTIONS.smoothScaling());
    view.setMouseTransparent(true);

    StackPane holder = new StackPane(view);
    holder.setAlignment(Pos.CENTER);
    holder.setMinSize(size, size);
    holder.setPrefSize(size, size);
    holder.setMaxSize(size, size);
    holder.setMouseTransparent(true);
    holder.getStyleClass().add("project-system-icon");
    return Optional.of(holder);
  }

  /** Finds an icon, also in the themes from which the given one takes missing icons. */
  static Optional<Path> resolveIconPath(
      List<Path> iconRoots,
      String requestedTheme,
      List<String> semanticNames,
      int requestedSize
  ) {
    return resolveIconPath(iconRoots, requestedTheme, semanticNames, requestedSize, true);
  }

  /**
   * Finds an icon file.
   *
   * @param iconRoots folders that contain themes
   * @param requestedTheme name of the theme; a blank one means {@code Adwaita}
   * @param semanticNames names of the icon in the order of preference
   * @param requestedSize wanted size in pixels. The file with the nearest size is taken.
   * @param inheritTheme whether to search other themes too: those that the theme names, {@code Adwaita} and
   *     {@code hicolor}
   * @return the file, or nothing if there is none
   */
  static Optional<Path> resolveIconPath(
      List<Path> iconRoots,
      String requestedTheme,
      List<String> semanticNames,
      int requestedSize,
      boolean inheritTheme
  ) {
    if (iconRoots == null || semanticNames == null || semanticNames.isEmpty()) return Optional.empty();
    List<String> names = semanticNames.stream()
        .filter(name -> name != null && !name.isBlank())
        .map(name -> name.trim().toLowerCase(Locale.ROOT))
        .distinct()
        .toList();
    if (names.isEmpty()) return Optional.empty();

    return resolveIconPathInThemes(
        themeChain(iconRoots, requestedTheme, inheritTheme),
        names,
        requestedSize);
  }

  /**
   * Finds an icon file. The order of the themes is more important than that of the names. With equal sizes, a
   * file from the fitting folder of the theme is preferred.
   */
  private static Optional<Path> resolveIconPathInThemes(
      List<Path> themeDirectories,
      List<String> names,
      int requestedSize
  ) {
    for (Path themeDirectory : themeDirectories) {
      Map<String, List<Path>> index = THEME_INDEXES.computeIfAbsent(
          themeDirectory,
          FreedesktopProjectIconPack::indexTheme);
      for (String name : names) {
        List<Path> matches = index.getOrDefault(name, List.of());
        Optional<Path> closest = matches.stream()
            .min(Comparator
                .comparingInt((Path path) -> Math.abs(iconSize(path, requestedSize) - requestedSize))
                .thenComparingInt(path -> contextPenalty(path, name))
                .thenComparing(Path::toString));
        if (closest.isPresent()) return closest;
      }
    }
    return Optional.empty();
  }

  /** Returns the name of the icon theme from a settings file of GTK, or an empty text. */
  static String parseThemeSetting(String content) {
    if (content == null || content.isBlank()) return "";
    for (String line : content.split("\\R")) {
      String trimmed = line.trim();
      int separator = trimmed.indexOf('=');
      if (separator <= 0) continue;
      String key = trimmed.substring(0, separator).trim();
      if (!"gtk-icon-theme-name".equalsIgnoreCase(key)) continue;
      return unquote(trimmed.substring(separator + 1));
    }
    return "";
  }

  /** Returns the name of the theme that is used. */
  static String activeThemeName() {
    return ACTIVE_THEME;
  }

  /** Returns whether icons of the desktop are used. That is only the case on Linux. */
  static boolean useSystemIcons() {
    return isLinux() && OPTIONS.source() != ProjectIconPreferences.Source.BUNDLED;
  }

  /** Returns whether the editor's own icons are used where the theme has none. */
  static boolean useBundledFallback() {
    return OPTIONS.source() == ProjectIconPreferences.Source.BUNDLED || OPTIONS.bundledFallback();
  }

  /** Returns whether folders may have different icons. */
  static boolean folderVariantsEnabled() {
    return OPTIONS.folderVariants();
  }

  /** Returns whether files may have different icons. */
  static boolean fileTypeVariantsEnabled() {
    return OPTIONS.fileTypeVariants();
  }

  /** Returns the width and height of icons from the settings, in pixels. */
  static int configuredSize() {
    return OPTIONS.size();
  }

  /** Returns the folders of a theme and of those from which it takes missing icons. */
  private static List<Path> themeChain(
      List<Path> roots,
      String requestedTheme,
      boolean inherit
  ) {
    LinkedHashSet<Path> directories = new LinkedHashSet<>();
    LinkedHashSet<String> visited = new LinkedHashSet<>();
    collectTheme(roots, normalizeTheme(requestedTheme), inherit, directories, visited);
    if (inherit) {
      collectTheme(roots, "Adwaita", true, directories, visited);
      collectTheme(roots, "hicolor", true, directories, visited);
    }
    return List.copyOf(directories);
  }

  /**
   * Adds the folders of a theme and then those of the themes it names. Each theme is only visited once, so they
   * may name each other.
   */
  private static void collectTheme(
      List<Path> roots,
      String theme,
      boolean inherit,
      Set<Path> directories,
      Set<String> visited
  ) {
    if (theme.isBlank() || !visited.add(theme.toLowerCase(Locale.ROOT))) return;
    List<Path> matches = roots.stream()
        .map(root -> root.resolve(theme))
        .filter(Files::isDirectory)
        .toList();
    directories.addAll(matches);
    if (!inherit) return;
    for (Path directory : matches) {
      for (String inherited : inheritedThemes(directory.resolve("index.theme"))) {
        collectTheme(roots, inherited, true, directories, visited);
      }
    }
  }

  /** Returns the themes that a theme names in its description for missing icons. */
  private static List<String> inheritedThemes(Path indexFile) {
    if (!Files.isRegularFile(indexFile)) return List.of();
    try {
      for (String line : Files.readAllLines(indexFile, StandardCharsets.UTF_8)) {
        String trimmed = line.trim();
        if (!trimmed.regionMatches(true, 0, "Inherits=", 0, "Inherits=".length())) continue;
        return Arrays.stream(trimmed.substring("Inherits=".length()).split(","))
            .map(String::trim)
            .filter(value -> !value.isBlank())
            .toList();
      }
    } catch (IOException ignored) {
      // Unreadable system theme metadata simply falls through to known fallback themes.
    }
    return List.of();
  }

  /** Lists the PNG files of a theme by their name without ending. Files that can't be read are left out. */
  private static Map<String, List<Path>> indexTheme(Path themeDirectory) {
    Map<String, List<Path>> icons = new ConcurrentHashMap<>();
    if (!Files.isDirectory(themeDirectory)) return icons;
    try (var paths = Files.walk(themeDirectory, 5)) {
      // JavaFX Image decodes raster artwork directly; SVG-only entries use the JVN default icon pack.
      paths.filter(Files::isRegularFile)
          .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
          .forEach(path -> icons
              .computeIfAbsent(baseName(path), ignored -> new ArrayList<>())
              .add(path));
    } catch (IOException ignored) {
      // A partially unreadable theme is allowed; available inherited icons still work.
    }
    icons.replaceAll((ignored, values) -> List.copyOf(values));
    return icons;
  }

  /** Returns the size in the path of an icon, or the fallback if there is none. */
  private static int iconSize(Path path, int fallback) {
    for (Path part : path) {
      Matcher matcher = SIZE_COMPONENT.matcher(part.toString().toLowerCase(Locale.ROOT));
      if (matcher.matches()) {
        try {
          return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException ignored) {
          return fallback;
        }
      }
    }
    return fallback;
  }

  /** Returns 0 if an icon is in the theme's folder for its kind, and otherwise 1. */
  private static int contextPenalty(Path path, String name) {
    String normalized = path.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
    if (name.startsWith("folder") || name.startsWith("user-")) {
      return normalized.contains("/places/") ? 0 : 1;
    }
    return normalized.contains("/mimetypes/") || normalized.contains("/mimes/") ? 0 : 1;
  }

  /** Returns the name of a file in lower case without its ending. */
  private static String baseName(Path path) {
    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
    int dot = name.lastIndexOf('.');
    return dot > 0 ? name.substring(0, dot) : name;
  }

  /** Returns the existing folders in which themes are installed, those of the user first. */
  private static List<Path> iconRoots() {
    LinkedHashSet<Path> roots = new LinkedHashSet<>();
    Path home = Paths.get(System.getProperty("user.home", "."));
    roots.add(home.resolve(".icons"));
    String dataHome = System.getenv("XDG_DATA_HOME");
    roots.add((dataHome == null || dataHome.isBlank()
        ? home.resolve(".local/share")
        : Paths.get(dataHome)).resolve("icons"));
    if (java.io.File.separatorChar == '/') {
      String dataDirectories = System.getenv("XDG_DATA_DIRS");
      String resolved = dataDirectories == null || dataDirectories.isBlank()
          ? "/usr/local/share:/usr/share"
          : dataDirectories;
      for (String directory : resolved.split(Pattern.quote(java.io.File.pathSeparator))) {
        if (!directory.isBlank()) roots.add(Paths.get(directory).resolve("icons"));
      }
      roots.add(Paths.get("/usr/share/icons"));
    }
    return roots.stream().filter(Files::isDirectory).toList();
  }

  /**
   * Returns the theme that the desktop uses, from the settings of GTK or GNOME, or {@code Adwaita} if it isn't
   * known.
   */
  private static String detectActiveTheme() {
    String override = TextValues.firstNonBlankTrimmed(System.getProperty("jvn.icon.theme"), System.getenv("JVN_ICON_THEME"));
    if (!override.isBlank()) return override;

    Path home = Paths.get(System.getProperty("user.home", "."));
    for (Path settings : List.of(
        home.resolve(".config/gtk-4.0/settings.ini"),
        home.resolve(".config/gtk-3.0/settings.ini"))) {
      try {
        String theme = parseThemeSetting(Files.readString(settings, StandardCharsets.UTF_8));
        if (!theme.isBlank()) return theme;
      } catch (IOException ignored) {
        // Try the next standard source.
      }
    }

    String gsettingsTheme = readGsettingsTheme();
    if (!gsettingsTheme.isBlank()) return gsettingsTheme;
    return "Adwaita";
  }

  /**
   * Returns the theme to use: the one from the system property {@code jvn.icon.theme} or the environment
   * variable {@code JVN_ICON_THEME}, then the one from the editor's settings, then that of the desktop.
   */
  private static String configuredTheme() {
    String override = TextValues.firstNonBlankTrimmed(System.getProperty("jvn.icon.theme"), System.getenv("JVN_ICON_THEME"));
    if (!override.isBlank()) return unquote(override);
    if (OPTIONS.source() == ProjectIconPreferences.Source.THEME && !OPTIONS.theme().isBlank()) {
      return OPTIONS.theme();
    }
    return detectActiveTheme();
  }

  /** Asks GNOME for the icon theme and waits up to 0.6 seconds. Returns an empty text if there is no answer. */
  private static String readGsettingsTheme() {
    if (!isLinux()) return "";
    Process process = null;
    try {
      process = new ProcessBuilder(
          "gsettings", "get", "org.gnome.desktop.interface", "icon-theme")
          .redirectErrorStream(true)
          .start();
      if (!process.waitFor(600, TimeUnit.MILLISECONDS)) {
        process.destroy();
        return "";
      }
      try (BufferedReader reader = new BufferedReader(
          new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
        return unquote(reader.readLine());
      }
    } catch (IOException ignored) {
      return "";
    } catch (InterruptedException ignored) {
      Thread.currentThread().interrupt();
      return "";
    } finally {
      if (process != null && process.isAlive()) process.destroy();
    }
  }

  /** Returns the name of a theme without quotes, or {@code Adwaita} for a blank one. */
  private static String normalizeTheme(String theme) {
    String normalized = unquote(theme);
    return normalized.isBlank() ? "Adwaita" : normalized;
  }

  /** Removes spaces and one pair of quotes around a text. {@code null} becomes an empty text. */
  private static String unquote(String value) {
    if (value == null) return "";
    String normalized = value.trim();
    if (normalized.length() >= 2) {
      char first = normalized.charAt(0);
      char last = normalized.charAt(normalized.length() - 1);
      if ((first == '\'' && last == '\'') || (first == '"' && last == '"')) {
        normalized = normalized.substring(1, normalized.length() - 1).trim();
      }
    }
    return normalized;
  }

  private static boolean isLinux() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
  }

  /**
   * Key of a search.
   *
   * @param names names of the icon in the order of preference
   * @param size wanted size in pixels
   */
  private record IconRequest(List<String> names, int size) {}

  /**
   * Key of a loaded image.
   *
   * @param path the file
   * @param size width and height in pixels
   */
  private record ImageRequest(Path path, int size) {}
}
