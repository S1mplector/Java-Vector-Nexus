package com.jvn.licensing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * The license and terms exactly as they are shown to the user.
 *
 * <p>Line breaks are always stored as a line feed, so the same texts have the same fingerprints on every
 * system. Both texts must contain a line such as {@code Version 1.0} or
 * {@code Mozilla Public License Version 2.0}, because receipts record it. {@link AcceptanceStore} uses the
 * fingerprints to tell whether the current texts were accepted.
 *
 * @param license text of the license
 * @param terms text of the terms of use
 */
public record LicenseTerms(String license, String terms) {
  /** The statement that the user agrees to. Receipts contain it, and one with another statement is invalid. */
  public static final String CONSENT = "I have read and agree to the JVN License and Terms of Use, "
      + "and intend to record my electronic acceptance. If acting for an organization, I am authorized to do so.";

  /**
   * Unifies the line breaks and checks both texts.
   *
   * @throws IllegalArgumentException if a text is empty or has no version line
   */
  public LicenseTerms {
    license = normalize(license);
    terms = normalize(terms);
    version(license);
    version(terms);
  }

  /** Returns the license and terms that are included in this build. */
  public static LicenseTerms bundled() throws IOException {
    return new LicenseTerms(resource("LICENSE.md"), resource("TERMS.md"));
  }

  /** Returns the version of this build. */
  public static String applicationVersion() throws IOException {
    var properties = new java.util.Properties();
    try (var input = LicenseTerms.class.getResourceAsStream("build.properties")) {
      if (input == null) throw new IOException("Missing licensing build version");
      properties.load(input);
    }
    String version = properties.getProperty("version", "").strip();
    if (version.isEmpty()) throw new IOException("Empty licensing build version");
    return version;
  }

  /**
   * Reads one of the texts from the files next to this class.
   *
   * @throws IOException if it is missing or can't be read
   */
  private static String resource(String name) throws IOException {
    try (var input = LicenseTerms.class.getResourceAsStream(name)) {
      if (input == null) throw new IOException("Missing bundled legal document: " + name);
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  /**
   * Turns all line breaks into line feeds.
   *
   * @throws IllegalArgumentException if the text is missing or blank
   */
  private static String normalize(String value) {
    if (value == null || value.isBlank()) throw new IllegalArgumentException("Legal document is empty");
    return value.replace("\r\n", "\n").replace('\r', '\n');
  }

  /**
   * Returns the number from the first version line of a text.
   *
   * @throws IllegalArgumentException if there is none
   */
  private static String version(String value) {
    var match = Pattern.compile("(?m)^(?:Mozilla Public License )?Version ([0-9]+(?:\\.[0-9]+)*)\\b").matcher(value);
    if (!match.find()) throw new IllegalArgumentException("Legal document has no Version header");
    return match.group(1);
  }

  /** Returns the number in the license's version line. */
  public String licenseVersion() { return version(license); }
  /** Returns the number in the terms' version line. */
  public String termsVersion() { return version(terms); }
  /** Returns the SHA-256 of the license text. */
  public String licenseHash() { return sha256(license.getBytes(StandardCharsets.UTF_8)); }
  /** Returns the SHA-256 of the terms. */
  public String termsHash() { return sha256(terms.getBytes(StandardCharsets.UTF_8)); }
  /** Returns a SHA-256 that identifies license and terms together. Receipts are compared by it. */
  public String bundleHash() {
    return sha256(("JVN-LEGAL-1\n" + licenseHash() + "\n" + termsHash()).getBytes(StandardCharsets.UTF_8));
  }

  /** Returns a SHA-256 in lowercase hexadecimal. */
  public static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
