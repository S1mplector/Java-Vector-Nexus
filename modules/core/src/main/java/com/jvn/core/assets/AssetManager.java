package com.jvn.core.assets;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.List;

/**
 * Finds and reads the files of a game, wherever they are stored. A file is addressed by its {@link AssetType},
 * which decides the folder according to {@link AssetPaths}, and its path within that folder.
 * <ul>
 * <li>{@link ClasspathAssetManager}: resources packed with the program
 * <li>{@link FilesystemAssetManager}: a project folder
 * <li>{@link PackFileAssetManager}: a ZIP file
 * <li>{@link HttpAssetManager}: a web server
 * <li>{@link OverlayAssetManager}: two of these, the first one having priority
 * </ul>
 *
 * @see AssetCatalog
 */
public interface AssetManager {

  /**
   * Check whether an asset exists in this store.
   *
   * @param type the asset type
   * @param name relative asset name
   * @return {@code true} if the asset can be resolved
   */
  boolean exists(AssetType type, String name);

  /** Returns the address of a file, or {@code null} if it isn't found or this kind of store has no addresses. */
  URL url(AssetType type, String name);

  /**
   * Open an input stream for reading the asset.
   *
   * @param type the asset type
   * @param name relative asset name
   * @return an open input stream (caller must close)
   * @throws IOException if the asset is not found or cannot be read
   */
  InputStream open(AssetType type, String name) throws IOException;

  /**
   * Lists the files and folders directly inside a folder.
   *
   * @param directory path from the root of the store, such as {@code game/images/}
   * @return names without their folder; empty if the folder doesn't exist or can't be listed
   */
  List<String> list(String directory);
}
