package com.jvn.plugin.api.asset;

import java.nio.file.Path;

/**
 * Imports or converts files of other programs into a JVN project.
 *
 * <p>{@link #supports(Path)} should be quick and change nothing, because it may be asked for many files. An
 * import must stay within the destination of the request and report every file that it creates. Plugins can
 * register importers with the {@code asset.importer} capability, but neither the editor nor the runtime offers
 * them to the user yet.
 */
public interface AssetImporter {
  /** Supplies the display name.
   * @return human-readable importer name
   */
  String label();
  /** Checks support without modifying the source.
   * @param source input path
   * @return whether it is supported
   */
  boolean supports(Path source);
  /** Imports content.
   * @param request approved operation
   * @return outcome
   * @throws Exception if it cannot complete
   */
  AssetImportResult importAsset(AssetImportRequest request) throws Exception;
}
