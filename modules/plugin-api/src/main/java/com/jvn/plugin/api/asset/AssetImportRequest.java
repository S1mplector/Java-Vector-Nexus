package com.jvn.plugin.api.asset;

import java.nio.file.Path;
import java.util.Map;

/**
 * Tells an {@link AssetImporter} what to import and where to put the result.
 *
 * <p>The importer should only write below the destination. The record doesn't check the paths itself.
 *
 * @param source existing input file or folder
 * @param destinationDirectory folder for everything that the importer creates
 * @param options settings that only this importer understands, by name; never {@code null}
 */
public record AssetImportRequest(Path source, Path destinationDirectory, Map<String, String> options) {
  /** Normalizes options to an immutable map. */
  public AssetImportRequest {
    options = options == null ? Map.of() : Map.copyOf(options);
  }
}
