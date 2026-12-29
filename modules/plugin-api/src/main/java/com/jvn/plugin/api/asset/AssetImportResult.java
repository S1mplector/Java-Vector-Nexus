package com.jvn.plugin.api.asset;

import java.nio.file.Path;
import java.util.List;

/**
 * What an {@link AssetImporter} reports after an import.
 *
 * <p>An import can succeed and still have messages, for example about a layer that was left out. If it fails,
 * the messages should tell the user why, and the outputs should list files that were created nevertheless.
 *
 * @param success whether all required files were created
 * @param outputs created files, preferably relative to the project
 * @param diagnostics warnings and errors for the user, in the order they came up
 */
public record AssetImportResult(boolean success, List<Path> outputs, List<String> diagnostics) {
  /** Normalizes outputs and diagnostics to immutable lists. */
  public AssetImportResult {
    outputs = outputs == null ? List.of() : List.copyOf(outputs);
    diagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
  }
}
