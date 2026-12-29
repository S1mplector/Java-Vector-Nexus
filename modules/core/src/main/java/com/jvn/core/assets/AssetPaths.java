package com.jvn.core.assets;

/**
 * Conventional directory constants and path-building utilities for the
 * engine's asset tree.
 *
 * <p>The standard layout is:</p>
 * <pre>
 * game/
 *   images/       ← backgrounds, sprites, UI textures
 *   audio/        ← music, SFX, voice
 *   scripts/      ← VNS / JES scripts
 *   fonts/        ← TTF / OTF typefaces
 *   ui/           ← nine-patch, icons, button skins
 *   video/        ← cutscenes
 *   config/       ← settings, profiles
 * </pre>
 *
 * @see AssetType
 * @see AssetManager
 */
public final class AssetPaths {

  /** Non-instantiable utility class. */
  private AssetPaths() {}

  /** Root of the asset tree inside the classpath / project. */
  public static final String BASE = "game/";

  /** Image assets directory. */
  public static final String IMAGES = BASE + "images/";

  /** Audio assets directory. */
  public static final String AUDIO = BASE + "audio/";

  /** Script assets directory. */
  public static final String SCRIPTS = BASE + "scripts/";

  /** Font assets directory. */
  public static final String FONTS = BASE + "fonts/";

  /** UI assets directory. */
  public static final String UI = BASE + "ui/";

  /** Video assets directory. */
  public static final String VIDEO = BASE + "video/";

  /** Configuration assets directory. */
  public static final String CONFIG = BASE + "config/";

  /**
   * Map an {@link AssetType} to its conventional directory path.
   *
   * @param type the asset type
   * @return the directory path string (always ends with {@code /})
   */
  public static String forType(AssetType type) {
    return switch (type) {
      case IMAGE -> IMAGES;
      case AUDIO -> AUDIO;
      case SCRIPT -> SCRIPTS;
      case FONT -> FONTS;
      case UI -> UI;
      case VIDEO -> VIDEO;
      case CONFIG -> CONFIG;
      case OTHER -> BASE;
    };
  }

  /**
   * Puts the folder of an asset type in front of a name. One slash at the start of the name is removed.
   *
   * @param type the asset type
   * @param name path within the folder, such as {@code characters/hero.png}
   */
  public static String build(AssetType type, String name) {
    String dir = forType(type);
    if (name.startsWith("/")) name = name.substring(1);
    return dir + name;
  }

  /**
   * Returns a path in lower case, or unchanged, depending on how Java compares file names on this system. Where
   * {@code a} and {@code A} are the same file name, as on Windows, the path stays unchanged; where they differ,
   * as on Linux, it is put in lower case.
   *
   * @param path the path; may be {@code null}
   */
  public static String normalize(String path) {
    // On case-insensitive filesystems, use lowercase
    boolean caseInsensitive = !new java.io.File("a").equals(new java.io.File("A"));
    return caseInsensitive && path != null ? path.toLowerCase(java.util.Locale.ROOT) : path;
  }
}
