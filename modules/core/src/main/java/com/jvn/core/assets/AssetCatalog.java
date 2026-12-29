package com.jvn.core.assets;

/**
 * Looks up and opens the files of a game. It passes everything on to an {@link AssetManager} and adds a list
 * method for each kind of file.
 *
 * <p>A catalog created without a manager uses the default one at that time, which reads from the class path
 * until {@link #setDefaultManager} replaces it.
 * <pre>{@code
 * AssetCatalog catalog = new AssetCatalog();
 * InputStream in = catalog.open(AssetType.AUDIO, "bgm/title.ogg");
 * }</pre>
 */
public class AssetCatalog {

  /** The underlying asset manager this catalogue delegates to. */
  private final AssetManager manager;

  /** The manager for catalogs created without one. */
  private static AssetManager defaultManager = new ClasspathAssetManager();

  /** Construct a catalogue backed by the global default manager. */
  public AssetCatalog() {
    this(defaultManager);
  }

  /**
   * Construct a catalogue backed by a specific manager.
   *
   * @param manager the asset manager to delegate to
   */
  public AssetCatalog(AssetManager manager) {
    this.manager = manager;
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Core operations (delegate to manager)
  // ──────────────────────────────────────────────────────────────────────────

  /** @see AssetManager#exists(AssetType, String) */
  public boolean exists(AssetType type, String name) {
    return manager.exists(type, name);
  }

  /** @see AssetManager#url(AssetType, String) */
  public java.net.URL url(AssetType type, String name) {
    return manager.url(type, name);
  }

  /** @see AssetManager#open(AssetType, String) */
  public java.io.InputStream open(AssetType type, String name) throws java.io.IOException {
    return manager.open(type, name);
  }

  /** @see AssetManager#list(String) */
  public java.util.List<String> list(String directory) {
    return manager.list(directory);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Type-specific listing shortcuts
  // ──────────────────────────────────────────────────────────────────────────

  /** @return immediate children of the images directory */
  public java.util.List<String> listImages() { return list(AssetPaths.IMAGES); }

  /** @return immediate children of the audio directory */
  public java.util.List<String> listAudio() { return list(AssetPaths.AUDIO); }

  /** @return immediate children of the scripts directory */
  public java.util.List<String> listScripts() { return list(AssetPaths.SCRIPTS); }

  /** @return immediate children of the fonts directory */
  public java.util.List<String> listFonts() { return list(AssetPaths.FONTS); }

  /** @return immediate children of the UI directory */
  public java.util.List<String> listUI() { return list(AssetPaths.UI); }

  /** @return immediate children of the video directory */
  public java.util.List<String> listVideo() { return list(AssetPaths.VIDEO); }

  /** @return immediate children of the config directory */
  public java.util.List<String> listConfig() { return list(AssetPaths.CONFIG); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Global default manager
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Sets the manager for catalogs created without one from now on. Existing catalogs keep theirs.
   *
   * @param m the manager; {@code null} is ignored
   */
  public static void setDefaultManager(AssetManager m) {
    if (m != null) defaultManager = m;
  }
}
