package com.jvn.runtime;

import java.io.File;
import java.io.FileInputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import com.jvn.core.config.PackagedGame;
import com.jvn.core.vn.VnEntryScriptResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Launches packaged JVN games by resolving the bundled game directory relative
 * to the packaged application layout and forwarding the correct arguments to
 * {@link JvnApp}.
 */
public final class GamePackageLauncher {
  private static final Logger log = LoggerFactory.getLogger(GamePackageLauncher.class);
  /** How many folders are searched from a starting folder upwards, including that folder itself. */
  private static final int SEARCH_DEPTH = 6;

  private GamePackageLauncher() {
  }

  /**
   * Starts the packaged game, with the aids for developers turned off, see {@link PackagedGame}.
   *
   * @param args further options for {@link JvnApp}
   * @throws IllegalStateException if there is no game folder near the program
   */
  public static void main(String[] args) {
    File gameRoot = resolvePackagedGameRoot();
    if (gameRoot == null) {
      throw new IllegalStateException(
          "Could not locate bundled game directory. Expected a nearby game/jvn.project next to the packaged application.");
    }
    List<String> runtimeArgs = buildRuntimeArgs(gameRoot, args);
    PackagedGame.mark();
    JvnApp.main(runtimeArgs.toArray(String[]::new));
  }

  /**
   * Builds the options for {@link JvnApp}: the game folder, then what to start, then the options of the user.
   *
   * <p>What to start comes from the {@code type} and {@code entry} of the game's {@code jvn.project}: a JES
   * scene, by default {@code scripts/main.jes}, or a story. It is left out if the user already chose a script
   * or scene.
   *
   * @param userArgs options typed by the user; they are added unchanged at the end
   */
  static List<String> buildRuntimeArgs(File gameRoot, String[] userArgs) {
    List<String> args = new ArrayList<>();
    args.add("--assets");
    args.add(gameRoot.getAbsolutePath());

    if (!containsOption(userArgs, "--script") && !containsOption(userArgs, "--jes")) {
      Properties manifest = loadManifest(gameRoot);
      String type = manifest.getProperty("type", "vn").trim().toLowerCase(Locale.ROOT);
      if ("jes".equals(type)) {
        String entry = cleanPath(manifest.getProperty("entry", "scripts/main.jes"));
        if (entry != null) {
          args.add("--jes");
          args.add(entry);
        }
      } else {
        String script = VnEntryScriptResolver.resolveFromManifest(gameRoot);
        if (script != null) {
          args.add("--script");
          args.add(script);
        }
      }
    }

    if (userArgs != null) {
      for (String arg : userArgs) args.add(arg);
    }
    return args;
  }

  /**
   * Finds the first game folder near the given folders. For each of them and its parent folders, it looks in
   * the folder itself and in the usual places inside a package, such as {@code app/game} and
   * {@code Contents/app/game}.
   *
   * @return a folder with a {@code jvn.project}, or {@code null} if there is none
   */
  static File findPackagedGameRoot(List<File> roots) {
    LinkedHashSet<File> searchRoots = new LinkedHashSet<>();
    if (roots != null) {
      for (File root : roots) addRootAndAncestors(searchRoots, root);
    }

    for (File root : searchRoots) {
      File direct = requireManifest(root);
      if (direct != null) return direct;

      for (String relative : List.of(
          "game",
          "app/game",
          "content/game",
          "Contents/app/game",
          "Contents/content/game",
          "lib/app/game",
          "resources/game")) {
        File candidate = requireManifest(new File(root, relative));
        if (candidate != null) return candidate;
      }
    }
    return null;
  }

  /**
   * Finds the game folder of this package. The system property {@code jvn.packaged.gameRoot} wins if it names a
   * game folder. Otherwise the search starts at the folder of the program and then at the working directory.
   *
   * @return the game folder, or {@code null} if none was found
   */
  static File resolvePackagedGameRoot() {
    String override = System.getProperty("jvn.packaged.gameRoot", "").trim();
    if (!override.isBlank()) {
      File explicit = requireManifest(new File(override));
      if (explicit != null) return explicit;
    }

    List<File> roots = new ArrayList<>();
    File codeSource = codeSourceRoot();
    if (codeSource != null) roots.add(codeSource);
    String userDir = System.getProperty("user.dir", "").trim();
    if (!userDir.isBlank()) roots.add(new File(userDir));
    return findPackagedGameRoot(roots);
  }

  /**
   * Returns the folder that this class was loaded from, or that contains its jar file. It is {@code null} if
   * that is unknown.
   */
  private static File codeSourceRoot() {
    try {
      CodeSource codeSource = GamePackageLauncher.class.getProtectionDomain().getCodeSource();
      if (codeSource == null) return null;
      URL location = codeSource.getLocation();
      if (location == null) return null;
      File file = new File(location.toURI());
      return file.isFile() ? file.getParentFile() : file;
    } catch (URISyntaxException ex) {
      return null;
    }
  }

  /** Adds a folder and its parents to the folders to search, at most {@value #SEARCH_DEPTH} in total. */
  private static void addRootAndAncestors(LinkedHashSet<File> out, File root) {
    File current = root;
    int depth = 0;
    while (current != null && depth++ < SEARCH_DEPTH) {
      out.add(current);
      current = current.getParentFile();
    }
  }

  /** Returns the folder if it contains a {@code jvn.project} file, otherwise {@code null}. */
  private static File requireManifest(File candidate) {
    if (candidate == null || !candidate.isDirectory()) return null;
    return new File(candidate, "jvn.project").isFile() ? candidate : null;
  }

  /**
   * Reads the {@code jvn.project} of a game. If that fails, a warning is logged and the defaults are used for
   * whatever wasn't read.
   */
  private static Properties loadManifest(File root) {
    Properties props = new Properties();
    File manifest = new File(root, "jvn.project");
    if (!manifest.isFile()) return props;
    try (FileInputStream in = new FileInputStream(manifest)) {
      props.load(in);
    } catch (Exception e) {
      log.warn("Could not read {}; using default launch settings: {}", manifest, e.toString());
    }
    return props;
  }

  /** Returns whether an option was given, as {@code --option} or as {@code --option=value}. */
  private static boolean containsOption(String[] args, String option) {
    if (args == null || option == null || option.isBlank()) return false;
    for (String arg : args) {
      if (option.equals(arg)) return true;
      if (arg != null && arg.startsWith(option + "=")) return true;
    }
    return false;
  }

  /**
   * Turns a path from the manifest into one relative to the game folder: with forward slashes, and without
   * {@code ./} or slashes at the start.
   *
   * @return the path, or {@code null} if nothing is left
   */
  private static String cleanPath(String raw) {
    if (raw == null) return null;
    String value = raw.trim().replace('\\', '/');
    if (value.isBlank()) return null;
    while (value.startsWith("./")) value = value.substring(2);
    while (value.startsWith("/")) value = value.substring(1);
    return value.isBlank() ? null : value;
  }
}
