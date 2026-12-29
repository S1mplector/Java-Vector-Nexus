package com.jvn.core.vn;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Properties;

/**
 * Tells where the files that belong to a player are kept: saves, settings and values shared by all saves.
 *
 * <p>A game started by the runtime has its own folder {@code ~/.jvn/games/<game-id>}, so games don't mix up
 * their saves. Without a game, for example in tools, the files are directly in {@code ~/.jvn}. The system
 * property {@value #STORAGE_ROOT_PROPERTY} replaces both with another folder.
 *
 * <p>The paths depend on system properties and are determined on each call. {@link #configureGame} must
 * therefore run before anything is loaded.
 */
public final class VnStoragePaths {
  /** System property with the id of the running game. */
  public static final String GAME_ID_PROPERTY = "jvn.game.id";
  /** System property with a folder to use in place of the usual ones. */
  public static final String STORAGE_ROOT_PROPERTY = "jvn.storage.root";

  /** Longest id, so that paths don't become too long for the file system. */
  private static final int MAX_GAME_ID_LENGTH = 96;

  private VnStoragePaths() {
  }

  /**
   * Sets which game's files are used from now on, in this whole process.
   *
   * @param gameId id of the game, which is made usable as a folder name; blank means none
   */
  public static void configureGame(String gameId) {
    String normalized = normalizeId(gameId);
    if (normalized.isEmpty()) {
      System.clearProperty(GAME_ID_PROPERTY);
    } else {
      System.setProperty(GAME_ID_PROPERTY, normalized);
    }
  }

  /**
   * Returns the id for a game's files: the one in the manifest or, if it is missing, one made from author and
   * name, or else from the folder. Never blank.
   *
   * @param manifest the project's properties, or {@code null}
   * @param projectRoot the project folder, or {@code null}
   */
  public static String resolveGameId(Properties manifest, Path projectRoot) {
    String explicitId = manifest == null ? "" : normalizeId(manifest.getProperty("id"));
    if (!explicitId.isEmpty()) return explicitId;

    String name = manifest == null ? "" : value(manifest.getProperty("name"));
    String author = manifest == null ? "" : value(manifest.getProperty("author"));
    String derived = normalizeId(author.isEmpty() ? name : author + "-" + name);
    if (!derived.isEmpty()) return derived;

    if (projectRoot != null && projectRoot.getFileName() != null) {
      derived = normalizeId(projectRoot.getFileName().toString());
      if (!derived.isEmpty()) return derived;
    }
    return "game";
  }

  /**
   * Converts a text to an id that can be used as a folder name: lower case letters without accents, digits and
   * single hyphens, at most 96 characters.
   *
   * @param gameId the text; may be {@code null}
   * @return the id, or {@code game} if nothing usable is left
   */
  public static String sanitizeGameId(String gameId) {
    String normalized = normalizeId(gameId);
    return normalized.isEmpty() ? "game" : normalized;
  }

  /**
   * Returns the folder for the current game's files. It isn't created. If the folder in
   * {@link #STORAGE_ROOT_PROPERTY} isn't a valid path, the usual one is used.
   */
  public static Path root() {
    String configuredRoot = System.getProperty(STORAGE_ROOT_PROPERTY, "").trim();
    if (!configuredRoot.isEmpty()) {
      try {
        return Paths.get(configuredRoot).toAbsolutePath().normalize();
      } catch (InvalidPathException ignored) {
        // Fall through to the safe default when an external override is malformed.
      }
    }

    Path base = Paths.get(System.getProperty("user.home"), ".jvn");
    String gameId = normalizeId(System.getProperty(GAME_ID_PROPERTY));
    return gameId.isEmpty() ? base : base.resolve("games").resolve(gameId);
  }

  /**
   * Returns whether a folder is the current game's own save folder in the user's home. All saves in it belong
   * to this game, so any of them can be loaded, whichever script they come from. Always {@code false} without a
   * game id.
   *
   * @param directory folder to check
   */
  public static boolean isGameSaveDirectory(Path directory) {
    String gameId = normalizeId(System.getProperty(GAME_ID_PROPERTY));
    if (gameId.isEmpty()) return false;
    Path expected = Paths.get(System.getProperty("user.home"), ".jvn", "games", gameId, "saves");
    return expected.toAbsolutePath().normalize().equals(directory.toAbsolutePath().normalize());
  }

  /** Returns the folder for the current game's saves. It isn't created. */
  public static Path saves() {
    return root().resolve("saves");
  }

  /** Returns the file for values shared by all saves. */
  public static Path persistentData() {
    return root().resolve("persistent.json");
  }

  /** Returns the file for the player's settings. */
  public static Path settings() {
    return root().resolve("settings.properties");
  }

  /**
   * Converts a text to an id as described at {@link #sanitizeGameId}; empty if nothing usable is left. Letters
   * that have no form in a to z are dropped.
   */
  private static String normalizeId(String raw) {
    if (raw == null || raw.isBlank()) return "";
    String ascii = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKD)
        .replaceAll("\\p{M}+", "")
        .toLowerCase(Locale.ROOT);
    String normalized = ascii
        .replaceAll("[^a-z0-9]+", "-")
        .replaceAll("^-+", "")
        .replaceAll("-+$", "");
    if (normalized.length() > MAX_GAME_ID_LENGTH) {
      normalized = normalized.substring(0, MAX_GAME_ID_LENGTH).replaceAll("-+$", "");
    }
    return normalized;
  }

  /** Trims a text; {@code null} becomes empty. */
  private static String value(String raw) {
    return raw == null ? "" : raw.trim();
  }
}
