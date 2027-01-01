package com.jvn.licensing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shared agreement page for the Swing Hub and the JavaFX Editor and Launcher. */
public record AgreementPage(AcceptanceStore store, LicenseTerms terms, String appVersion, String surface) {
  public static final String TITLE = "JVN License & Terms";
  public static final String NOTICE = "JVN uses MPL 2.0. Saving a receipt is optional for development and game exports.";
  public static final String AGREEMENT = "I agree to the License and Terms of Use";
  public static final String SAVE = "Accept and save receipt";

  public AcceptanceStore.Status status() {
    return store.status(terms);
  }

  public static boolean canSave(String name, boolean selected) {
    return selected && name != null && !name.isBlank();
  }

  /** Saves only the documents that the user reviewed on this page. */
  public void save(String name, String organization, boolean selected) throws IOException {
    if (!canSave(name, selected)) throw new IllegalArgumentException("A name and explicit agreement are required");
    store.accept(terms, terms.bundleHash(), name, organization, appVersion, surface, selected);
  }

  public Path saveDocuments(Path directory) throws IOException {
    Path folder = Files.createTempDirectory(directory, "jvn-terms-");
    Files.writeString(folder.resolve("LICENSE.md"), terms.license());
    Files.writeString(folder.resolve("TERMS.md"), terms.terms());
    return folder;
  }

  public String details() {
    return "Storage: " + store.root() + "\n\nBundle SHA-256:\n" + terms.bundleHash()
        + "\n\nReceipts contain your supplied name, optional organization, local time, document copies and a local signature."
        + "\nNothing is uploaded. Local signatures do not verify identity or provide a trusted timestamp."
        + "\nYou can export receipts or delete local records at the storage location."
        + "\nExports include your supplied name. The private signing key is never exported.";
  }
}
